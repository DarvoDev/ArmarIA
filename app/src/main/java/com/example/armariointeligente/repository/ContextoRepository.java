package com.example.armariointeligente.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.armariointeligente.database.ClimaDao;
import com.example.armariointeligente.database.EventoDao;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.logic.ReglasClima;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.network.CalendarioApi;
import com.example.armariointeligente.network.ClimaApi;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.NetworkUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Contexto externo del usuario: clima y agenda. Dueño: Integrante 3.
 *
 * <p>Es la ÚNICA puerta de este módulo hacia los demás. Une la red (ClimaApi, CalendarioApi)
 * con SQLite (ClimaDao, EventoDao) siguiendo cache-first:
 * <pre>
 *   Volley → SQLite → pantalla      (la pantalla siempre recibe lo que quedó en SQLite)
 * </pre>
 *
 * <p>Hilos: SQLite se usa SOLO dentro de {@code DbExecutor.ejecutar}. Volley responde en el hilo
 * principal, así que cada respuesta "brinca" al hilo de BD para guardar y regresa con
 * {@code DbExecutor.enUi} para entregar. Todos los Callback se llaman en el hilo principal.
 */
public class ContextoRepository {

    private static final String TAG = "ContextoRepository";

    /** Un clima guardado más nuevo que esto se entrega sin ir a la red. */
    static final long VIGENCIA_CLIMA_MS = 30 * 60 * 1000L; // 30 minutos

    private final Context appContext;
    private final UsuarioDao usuarioDao;
    private final ClimaDao climaDao;
    private final EventoDao eventoDao;
    private final ClimaApi climaApi;
    private final CalendarioApi calendarioApi;

    public ContextoRepository(Context context) {
        appContext = context.getApplicationContext();
        usuarioDao = new UsuarioDao(appContext);
        climaDao = new ClimaDao(appContext);
        eventoDao = new EventoDao(appContext);
        climaApi = new ClimaApi(appContext);
        calendarioApi = new CalendarioApi(appContext);
    }

    // =====================================================================
    // Contrato: clima (lo usa 4)
    // =====================================================================

    /**
     * Clima actual de la ciudad del usuario, con su id de clima_cache (para outfit.clima_id).
     *
     * <ol>
     *   <li>Guardado hace menos de 30 min → se entrega sin ir a la red.</li>
     *   <li>Sin internet → se entrega el guardado (aunque sea viejo).</li>
     *   <li>Con internet → se pide, se GUARDA y se entrega el nuevo.</li>
     *   <li>Si la petición falla → se entrega el guardado.</li>
     * </ol>
     * Solo llega a onError si no hay NADA guardado. La antigüedad se ve en
     * {@code clima.getFechaConsulta()} ("actualizado hace X min").
     */
    public void obtenerClima(long usuarioId, Callback<Clima> cb) {
        DbExecutor.ejecutar(() -> {
            String ciudad;
            Clima guardado;
            try {
                ciudad = ciudadDe(usuarioId);
                guardado = ciudad != null ? climaDao.ultimo(ciudad) : null;
            } catch (RuntimeException e) { // SQLiteException y similares: nunca cerrar la app
                Log.e(TAG, "No se pudo leer el clima guardado", e);
                DbExecutor.enUi(() -> cb.onError("No se pudo leer el clima guardado"));
                return;
            }

            if (ciudad == null) {
                DbExecutor.enUi(() -> cb.onError("Agrega tu ciudad en el perfil para ver el clima"));
                return;
            }
            if (guardado != null && esReciente(guardado)) {
                DbExecutor.enUi(() -> cb.onExito(guardado)); // 1) caché fresca: sin red
                return;
            }
            if (!NetworkUtils.hayConexion(appContext)) {
                anotarSinConexion(SERVICIO_CLIMA);
                entregarGuardado(guardado, "Sin conexión a internet", cb); // 2) sin red
                return;
            }
            pedirClima(ciudad, guardado, cb); // 3) y 4)
        });
    }

    /** Va a la red; si sale bien guarda y entrega el nuevo, si no, entrega el guardado. */
    private void pedirClima(String ciudad, Clima guardado, Callback<Clima> cb) {
        climaApi.obtener(ciudad, new Callback<Clima>() {
            @Override
            public void onExito(Clima nuevo) {
                // Estamos en el hilo principal (Volley): para guardar, al hilo de BD.
                DbExecutor.ejecutar(() -> {
                    try {
                        guardarClima(nuevo, ciudad);
                    } catch (RuntimeException e) {
                        Log.e(TAG, "No se pudo guardar el clima", e); // se entrega igual, sin id
                    }
                    anotarExito(SERVICIO_CLIMA);
                    DbExecutor.enUi(() -> cb.onExito(nuevo));
                });
            }

            @Override
            public void onError(String mensaje) {
                anotarError(SERVICIO_CLIMA, mensaje);
                entregarGuardado(guardado, mensaje, cb);
            }
        });
    }

    // =====================================================================
    // Contrato: agenda (lo usa 4)
    // =====================================================================

    /**
     * Eventos ACTIVOS o MODIFICADOS de un día, ordenados por hora. Nunca va a la red:
     * lee lo que dejó la última sincronización (por eso funciona en modo avión).
     * Los CANCELADOS no se incluyen: no hay que vestirse para ellos.
     *
     * @param fecha cualquier instante del día, en milisegundos.
     */
    public void eventosDelDia(long usuarioId, long fecha, Callback<List<Evento>> cb) {
        DbExecutor.ejecutar(() -> {
            List<Evento> vigentes = new ArrayList<>();
            try {
                for (Evento e : eventoDao.listarDelDia(usuarioId, fecha)) {
                    if (!Constantes.EVENTO_CANCELADO.equals(e.getEstado())) {
                        vigentes.add(e);
                    }
                }
            } catch (RuntimeException e) {
                Log.e(TAG, "No se pudieron leer los eventos", e);
                DbExecutor.enUi(() -> cb.onError("No se pudieron leer los eventos"));
                return;
            }
            DbExecutor.enUi(() -> cb.onExito(vigentes));
        });
    }

    // =====================================================================
    // Contrato: sincronizar (lo usan 1 y 4)
    // =====================================================================

    /**
     * Trae clima y calendario de la red, los guarda en SQLite y DICE QUÉ CAMBIÓ.
     * No toca los outfits: quien recibe el ResultadoSync decide si reevalúa.
     *
     * <p>Nunca llama a onError: todo (errores incluidos) va dentro del ResultadoSync,
     * porque un servicio puede fallar y el otro no.
     *
     * <p>Orden: clima → calendario → entregar. Cada paso recibe "qué hacer después" (un Runnable),
     * así se encadenan aunque cada uno termine en un momento distinto.
     */
    public void sincronizar(long usuarioId, Callback<ResultadoSync> cb) {
        if (!NetworkUtils.hayConexion(appContext)) {
            anotarSinConexion(SERVICIO_CLIMA);
            anotarSinConexion(SERVICIO_CALENDARIO);
            Log.i(TAG, "Sincronización: sin conexión, se conservan los datos guardados");
            DbExecutor.enUi(() -> cb.onExito(ResultadoSync.sinConexion()));
            return;
        }

        ResultadoSync resultado = new ResultadoSync();
        sincronizarClima(usuarioId, resultado, () ->
                sincronizarCalendario(usuarioId, resultado, () -> {
                    Log.i(TAG, "Sincronización terminada: " + resultado);
                    DbExecutor.enUi(() -> cb.onExito(resultado));
                }));
    }

    /**
     * Pide el clima SIEMPRE (sin la vigencia de 30 min: "sincronizar" es pedir datos nuevos),
     * lo compara con el último guardado, lo guarda y anota en {@code resultado} si cambió.
     *
     * @param despues se ejecuta al terminar, salga bien o mal. Puede correr en cualquier hilo:
     *                lo que siga debe empezar con DbExecutor.ejecutar o DbExecutor.enUi.
     */
    private void sincronizarClima(long usuarioId, ResultadoSync resultado, Runnable despues) {
        DbExecutor.ejecutar(() -> {
            Usuario usuario;
            String ciudad;
            Clima anterior;
            try {
                usuario = usuarioDao.obtener(usuarioId);
                ciudad = ciudadDe(usuario);
                anterior = ciudad != null ? climaDao.ultimo(ciudad) : null;
            } catch (RuntimeException e) {
                Log.e(TAG, "No se pudo leer el clima guardado", e);
                resultado.setErrorClima("No se pudo leer el clima guardado");
                despues.run();
                return;
            }
            if (ciudad == null) {
                resultado.setErrorClima("Agrega tu ciudad en el perfil para ver el clima");
                despues.run();
                return;
            }
            String sensibilidad = usuario.getSensibilidad();

            climaApi.obtener(ciudad, new Callback<Clima>() {
                @Override
                public void onExito(Clima nuevo) {
                    DbExecutor.ejecutar(() -> {
                        // Comparar ANTES de guardar: después, "el último" ya sería el nuevo.
                        boolean cambio = cambioRelevante(anterior, nuevo, sensibilidad);
                        try {
                            guardarClima(nuevo, ciudad);
                        } catch (RuntimeException e) {
                            Log.e(TAG, "No se pudo guardar el clima", e);
                        }
                        resultado.setClimaCambio(cambio);
                        anotarExito(SERVICIO_CLIMA);
                        despues.run();
                    });
                }

                @Override
                public void onError(String mensaje) {
                    resultado.setErrorClima(mensaje); // el clima guardado sigue intacto
                    anotarError(SERVICIO_CLIMA, mensaje);
                    despues.run();
                }
            });
        });
    }

    /**
     * ¿El clima cambió de forma que AFECTE A LA ROPA? Usa las mismas reglas que el generador
     * (ReglasClima con la temperatura actual y la sensibilidad), así "cambió" significa
     * exactamente "el generador ahora elegiría distinto".
     * <ul>
     *   <li>Cambia el rango: FRIO ↔ TEMPLADO ↔ CALOR (18 → 19 °C no cuenta; 16 → 13 °C sí).</li>
     *   <li>La lluvia cruza el 50 % en cualquier dirección.</li>
     *   <li>Antes no había clima: lo generado "solo con la temporada" debe revisarse.</li>
     * </ul>
     * Función pura (sin SQLite ni red).
     */
    static boolean cambioRelevante(Clima antes, Clima despues, String sensibilidad) {
        if (antes == null) return true;
        String rangoAntes = ReglasClima.rango(antes.getTemperatura(), sensibilidad);
        String rangoDespues = ReglasClima.rango(despues.getTemperatura(), sensibilidad);
        boolean lluviaAntes = ReglasClima.hayLluvia(antes.getProbLluvia());
        boolean lluviaDespues = ReglasClima.hayLluvia(despues.getProbLluvia());
        return !rangoAntes.equals(rangoDespues) || lluviaAntes != lluviaDespues;
    }

    /**
     * Trae la lista del calendario remoto y la reconcilia con SQLite.
     * Si la petición falla NO se toca nada: sin la lista completa no se puede saber qué se
     * canceló (de lo contrario, una caída de red "cancelaría" todos los eventos).
     *
     * @param despues se ejecuta al terminar, salga bien o mal.
     */
    private void sincronizarCalendario(long usuarioId, ResultadoSync resultado, Runnable despues) {
        calendarioApi.listar(new Callback<List<Evento>>() {
            @Override
            public void onExito(List<Evento> remotos) {
                DbExecutor.ejecutar(() -> {
                    // Una lambda no puede reasignar una variable local; un arreglo de 1 sí se puede llenar.
                    boolean[] cambioHoy = new boolean[1];
                    try {
                        eventoDao.enTransaccion(() -> cambioHoy[0] = reconciliar(usuarioId, remotos));
                        resultado.setAgendaCambio(cambioHoy[0]);
                        anotarExito(SERVICIO_CALENDARIO);
                    } catch (RuntimeException e) {
                        // La transacción ya se deshizo: SQLite queda como antes de sincronizar.
                        Log.e(TAG, "No se pudieron guardar los eventos", e);
                        resultado.setErrorCalendario("No se pudieron guardar los eventos");
                        anotarError(SERVICIO_CALENDARIO, "No se pudieron guardar los eventos");
                    }
                    despues.run();
                });
            }

            @Override
            public void onError(String mensaje) {
                resultado.setErrorCalendario(mensaje); // los eventos guardados siguen intactos
                anotarError(SERVICIO_CALENDARIO, mensaje);
                despues.run();
            }
        });
    }

    /**
     * Compara la lista del servidor con SQLite, evento por evento, y la deja igual. [hilo de BD]
     *
     * <pre>
     * Remoto  | Local                                   | Acción
     * --------+-----------------------------------------+-----------------------------------
     * existe  | no existe                               | insertar (nuevo)
     * existe  | existe, mismo updatedAt                 | nada
     * existe  | updatedAt distinto, cambió hora/código/ | actualizar → MODIFICADO
     *         |   aire libre                            |
     * existe  | updatedAt distinto, solo título/lugar   | actualizar sin cambiar el estado
     * no está | existe (vino del calendario)            | CANCELADO
     * </pre>
     * Los eventos manuales que nunca se subieron (id_remoto = null) no se tocan.
     *
     * @return true si algún cambio QUE AFECTA A LA ROPA toca un evento de hoy.
     */
    private boolean reconciliar(long usuarioId, List<Evento> remotos) {
        boolean cambioHoy = false;
        Set<String> idsEnServidor = new HashSet<>();

        // 1) Recorrer lo que hay en el servidor: nuevos y modificados.
        for (Evento remoto : remotos) {
            idsEnServidor.add(remoto.getIdRemoto());
            Evento local = eventoDao.obtenerPorIdRemoto(usuarioId, remoto.getIdRemoto());

            if (local == null) {
                remoto.setUsuarioId(usuarioId);
                eventoDao.insertar(remoto); // llega ACTIVO y con origen CALENDARIO
                cambioHoy |= esDeHoy(remoto);
                continue;
            }
            if (remoto.getActualizado() == local.getActualizado()) {
                continue; // nadie lo tocó desde la última vez
            }

            boolean afectaRopa = cambioQueAfectaRopa(local, remoto);
            // Se copian los datos del servidor sobre el registro local (mismo id, mismo dueño).
            remoto.setId(local.getId());
            remoto.setUsuarioId(usuarioId);
            remoto.setOrigen(local.getOrigen());
            remoto.setEstado(afectaRopa ? Constantes.EVENTO_MODIFICADO : local.getEstado());
            eventoDao.actualizar(remoto);
            if (afectaRopa) {
                // Se revisa el día de antes Y el de ahora: si la junta pasó de hoy a mañana,
                // a hoy le "quitaron" un evento aunque el nuevo horario ya no sea de hoy.
                cambioHoy |= esDeHoy(local) || esDeHoy(remoto);
            }
        }

        // 2) Lo que teníamos del servidor y ya no vino: lo borraron allá → CANCELADO.
        for (Evento local : eventoDao.listarRemotos(usuarioId)) {
            if (!idsEnServidor.contains(local.getIdRemoto())
                    && !Constantes.EVENTO_CANCELADO.equals(local.getEstado())) {
                local.setEstado(Constantes.EVENTO_CANCELADO);
                eventoDao.actualizar(local); // se conserva: la Agenda lo muestra como "Cancelado"
                cambioHoy |= esDeHoy(local);
            }
        }
        return cambioHoy;
    }

    /** ¿Cambió algo que el generador usa para elegir ropa? (hora, código de vestimenta, aire libre) */
    static boolean cambioQueAfectaRopa(Evento antes, Evento despues) {
        return antes.getInicio() != despues.getInicio()
                || antes.getFin() != despues.getFin()
                || !Objects.equals(antes.getCodigo(), despues.getCodigo())
                || antes.isAireLibre() != despues.isAireLibre();
    }

    /** ¿El evento empieza hoy? */
    private static boolean esDeHoy(Evento e) {
        long hoy = EventoDao.inicioDelDia(System.currentTimeMillis());
        return EventoDao.inicioDelDia(e.getInicio()) == hoy;
    }

    // =====================================================================
    // Agenda: CRUD de eventos (lo usa AgendaActivity)
    // =====================================================================

    /** Todos los eventos de un día, INCLUIDOS los cancelados (la Agenda los muestra tachados). */
    public void eventosDeAgenda(long usuarioId, long fecha, Callback<List<Evento>> cb) {
        DbExecutor.ejecutar(() -> {
            List<Evento> eventos;
            try {
                eventos = eventoDao.listarDelDia(usuarioId, fecha);
            } catch (RuntimeException e) {
                Log.e(TAG, "No se pudieron leer los eventos", e);
                DbExecutor.enUi(() -> cb.onError("No se pudieron leer los eventos"));
                return;
            }
            DbExecutor.enUi(() -> cb.onExito(eventos));
        });
    }

    /**
     * Crea un evento: PRIMERO en SQLite (se ve al instante, aun sin internet) y luego lo sube
     * con POST. Si sube, se guardan el id_remoto y el updatedAt que asignó el servidor.
     * Si no sube (sin red o error), queda solo en este teléfono y aun así es ÉXITO:
     * el evento existe. En la Agenda se distingue porque su idRemoto es null.
     *
     * @param cb onExito(el evento con su id local y, si subió, su idRemoto) u onError(mensaje).
     */
    public void crearEvento(long usuarioId, Evento evento, Callback<Evento> cb) {
        if (evento.getTitulo() == null || evento.getTitulo().trim().isEmpty()) {
            DbExecutor.enUi(() -> cb.onError("El evento necesita un título"));
            return;
        }
        DbExecutor.ejecutar(() -> {
            evento.setUsuarioId(usuarioId);
            evento.setIdRemoto(null);
            evento.setOrigen("MANUAL");              // lo creó el usuario (aunque luego se suba)
            evento.setEstado(Constantes.EVENTO_ACTIVO);
            try {
                long id = eventoDao.insertar(evento);
                if (id <= 0) throw new IllegalStateException("insert devolvió " + id);
                evento.setId(id);
            } catch (RuntimeException e) {
                Log.e(TAG, "No se pudo guardar el evento", e);
                DbExecutor.enUi(() -> cb.onError("No se pudo guardar el evento"));
                return;
            }

            if (!NetworkUtils.hayConexion(appContext)) {
                anotarSinConexion(SERVICIO_CALENDARIO);
                DbExecutor.enUi(() -> cb.onExito(evento)); // queda solo local
                return;
            }
            calendarioApi.crear(evento, new Callback<Evento>() {
                @Override
                public void onExito(Evento remoto) {
                    DbExecutor.ejecutar(() -> {
                        // Guardar el updatedAt DEL SERVIDOR: si no, la próxima sincronización
                        // vería un updatedAt distinto y lo marcaría MODIFICADO sin razón.
                        evento.setIdRemoto(remoto.getIdRemoto());
                        evento.setActualizado(remoto.getActualizado());
                        guardarSinFallar(evento);
                        anotarExito(SERVICIO_CALENDARIO);
                        DbExecutor.enUi(() -> cb.onExito(evento));
                    });
                }

                @Override
                public void onError(String mensaje) {
                    Log.w(TAG, "El evento quedó solo en el teléfono: " + mensaje);
                    anotarError(SERVICIO_CALENDARIO, mensaje);
                    cb.onExito(evento); // ya está guardado localmente
                }
            });
        });
    }

    /**
     * Modifica un evento.
     * <ul>
     *   <li>Solo local (idRemoto null): se guarda en SQLite y listo.</li>
     *   <li>Del calendario: PRIMERO el servidor (PUT) y, si acepta, SQLite. Sin conexión se
     *       rechaza: si se cambiara solo aquí, la próxima sincronización lo regresaría a como
     *       está en el servidor y el cambio se perdería sin avisar.</li>
     * </ul>
     */
    public void actualizarEvento(Evento evento, Callback<Evento> cb) {
        if (evento.getTitulo() == null || evento.getTitulo().trim().isEmpty()) {
            DbExecutor.enUi(() -> cb.onError("El evento necesita un título"));
            return;
        }
        if (evento.getIdRemoto() == null) {
            DbExecutor.ejecutar(() -> {
                evento.setActualizado(System.currentTimeMillis());
                boolean ok = guardarSinFallar(evento);
                DbExecutor.enUi(() -> {
                    if (ok) cb.onExito(evento);
                    else cb.onError("No se pudo guardar el evento");
                });
            });
            return;
        }
        if (!NetworkUtils.hayConexion(appContext)) {
            anotarSinConexion(SERVICIO_CALENDARIO);
            DbExecutor.enUi(() -> cb.onError("Necesitas conexión para modificar un evento del calendario"));
            return;
        }
        calendarioApi.actualizar(evento, new Callback<Evento>() {
            @Override
            public void onExito(Evento remoto) {
                DbExecutor.ejecutar(() -> {
                    evento.setActualizado(remoto.getActualizado()); // mismo motivo que en crearEvento
                    boolean ok = guardarSinFallar(evento);
                    anotarExito(SERVICIO_CALENDARIO);
                    DbExecutor.enUi(() -> {
                        if (ok) cb.onExito(evento);
                        else cb.onError("Se cambió en el calendario, pero no en el teléfono. Sincroniza");
                    });
                });
            }

            @Override
            public void onError(String mensaje) {
                anotarError(SERVICIO_CALENDARIO, mensaje);
                cb.onError(mensaje); // SQLite no se tocó: sigue igual que el servidor
            }
        });
    }

    /**
     * Elimina un evento. Mismo criterio que actualizar: los del calendario se borran PRIMERO en
     * el servidor; sin conexión se rechaza (si se borrara solo aquí, la próxima sincronización
     * lo volvería a traer: el evento "resucitaría").
     */
    public void eliminarEvento(Evento evento, Callback<Void> cb) {
        if (evento.getIdRemoto() == null) {
            borrarLocal(evento, cb);
            return;
        }
        if (!NetworkUtils.hayConexion(appContext)) {
            anotarSinConexion(SERVICIO_CALENDARIO);
            DbExecutor.enUi(() -> cb.onError("Necesitas conexión para eliminar un evento del calendario"));
            return;
        }
        calendarioApi.eliminar(evento.getIdRemoto(), new Callback<Void>() {
            @Override
            public void onExito(Void nada) {
                anotarExito(SERVICIO_CALENDARIO);
                borrarLocal(evento, cb);
            }

            @Override
            public void onError(String mensaje) {
                anotarError(SERVICIO_CALENDARIO, mensaje);
                cb.onError(mensaje);
            }
        });
    }

    private void borrarLocal(Evento evento, Callback<Void> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                eventoDao.eliminar(evento.getId());
            } catch (RuntimeException e) {
                Log.e(TAG, "No se pudo eliminar el evento", e);
                DbExecutor.enUi(() -> cb.onError("No se pudo eliminar el evento"));
                return;
            }
            DbExecutor.enUi(() -> cb.onExito(null));
        });
    }

    /** UPDATE del evento sin dejar escapar excepciones. [hilo de BD] @return true si se guardó. */
    private boolean guardarSinFallar(Evento evento) {
        try {
            return eventoDao.actualizar(evento) > 0;
        } catch (RuntimeException e) {
            Log.e(TAG, "No se pudo actualizar el evento " + evento.getId(), e);
            return false;
        }
    }

    // =====================================================================
    // Contrato: estado de los servicios (lo usa 1, en Perfil)
    // =====================================================================

    /*
     * Cada vez que termina una petición se anota aquí cómo le fue a ese servicio.
     * Se usa SharedPreferences (no SQLite) porque estadoServicios() es SÍNCRONO:
     * Perfil lo llama en el hilo principal y SharedPreferences se lee al instante desde memoria.
     *
     * Claves: "clima_estado", "clima_ultima", "clima_mensaje" (y lo mismo con "calendario_").
     */
    private static final String PREFS = "contexto_servicios";
    private static final String SERVICIO_CLIMA = "clima";
    private static final String SERVICIO_CALENDARIO = "calendario";

    /** Foto del estado actual de clima y calendario. Síncrono: se puede llamar en el hilo principal. */
    public EstadoServicios estadoServicios() {
        return new EstadoServicios(leerServicio(SERVICIO_CLIMA), leerServicio(SERVICIO_CALENDARIO));
    }

    private EstadoServicios.Servicio leerServicio(String servicio) {
        SharedPreferences p = prefs();
        return new EstadoServicios.Servicio(
                p.getString(servicio + "_estado", EstadoServicios.SIN_DATOS),
                p.getLong(servicio + "_ultima", 0),
                p.getString(servicio + "_mensaje", null));
    }

    /** Salió bien: estado CONECTADO, se actualiza la hora y se borra el último error. */
    private void anotarExito(String servicio) {
        prefs().edit()
                .putString(servicio + "_estado", EstadoServicios.CONECTADO)
                .putLong(servicio + "_ultima", System.currentTimeMillis())
                .remove(servicio + "_mensaje")
                .apply();
    }

    /** Falló: se guarda el mensaje. La hora NO se toca: sigue siendo la del último éxito. */
    private void anotarError(String servicio, String mensaje) {
        prefs().edit()
                .putString(servicio + "_estado", EstadoServicios.ERROR)
                .putString(servicio + "_mensaje", mensaje)
                .apply();
    }

    /** Sin internet. La hora tampoco se toca: así se puede decir "datos de hace 2 h". */
    private void anotarSinConexion(String servicio) {
        prefs().edit()
                .putString(servicio + "_estado", EstadoServicios.SIN_CONEXION)
                .remove(servicio + "_mensaje")
                .apply();
    }

    private SharedPreferences prefs() {
        return appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // =====================================================================
    // Auxiliares (los que tocan SQLite se llaman SOLO desde DbExecutor)
    // =====================================================================

    /** Ciudad del perfil, o null si el usuario no existe o no la tiene. [hilo de BD] */
    private String ciudadDe(long usuarioId) {
        return ciudadDe(usuarioDao.obtener(usuarioId));
    }

    /** Ciudad del usuario ya leído, o null. */
    private static String ciudadDe(Usuario u) {
        if (u == null || u.getCiudad() == null || u.getCiudad().trim().isEmpty()) return null;
        return u.getCiudad().trim();
    }

    /**
     * Guarda el clima con la ciudad TAL COMO la escribió el usuario (no la que devuelve la API,
     * que puede venir distinta: "Puebla de Zaragoza", "Heroica Puebla"…). Así la próxima
     * búsqueda {@code climaDao.ultimo(ciudad)} lo encuentra. Le pone el id generado. [hilo de BD]
     */
    private void guardarClima(Clima clima, String ciudad) {
        clima.setCiudad(ciudad);
        long id = climaDao.insertar(clima);
        if (id > 0) clima.setId(id);
    }

    /** ¿El clima guardado tiene menos de 30 minutos? */
    private static boolean esReciente(Clima c) {
        return System.currentTimeMillis() - c.getFechaConsulta() < VIGENCIA_CLIMA_MS;
    }

    /** Entrega el clima guardado; si no hay ninguno, entonces sí el error. Siempre en el hilo principal. */
    private static void entregarGuardado(Clima guardado, String mensajeError, Callback<Clima> cb) {
        if (guardado != null) {
            Log.w(TAG, "Se usa el clima guardado (" + mensajeError + ")");
            DbExecutor.enUi(() -> cb.onExito(guardado));
        } else {
            DbExecutor.enUi(() -> cb.onError(mensajeError));
        }
    }
}
