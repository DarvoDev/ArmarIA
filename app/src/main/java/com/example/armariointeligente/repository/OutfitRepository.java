package com.example.armariointeligente.repository;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.armariointeligente.database.CambioDao;
import com.example.armariointeligente.database.ClimaDao;
import com.example.armariointeligente.database.DBHelper;
import com.example.armariointeligente.database.EventoDao;
import com.example.armariointeligente.database.OutfitDao;
import com.example.armariointeligente.database.PreferenciaDao;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.logic.GeneradorOutfits;
import com.example.armariointeligente.logic.MotorAprendizaje;
import com.example.armariointeligente.logic.ReglasClima;
import com.example.armariointeligente.models.CambioOutfit;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Repositorio del módulo Motor de Outfits. Dueño: Integrante 4.
 *
 * <p>Coordina {@link GeneradorOutfits} con SQLite (DAOs propios y contratos de los módulos 1, 2 y 3).
 * Todas las lecturas/escrituras se ejecutan en {@link DbExecutor} y responden en el hilo principal
 * mediante {@link Callback}.
 */
public class OutfitRepository {

    /** Fotografía completa del contexto y los outfits del día para pintar Inicio. */
    public static class EstadoInicio {
        public Usuario usuario;
        public Clima clima;
        public List<Evento> eventosHoy = new ArrayList<>();
        public Evento eventoPrincipal;
        public List<Prenda> prendasDisponibles = new ArrayList<>();
        public List<Preferencia> preferencias = new ArrayList<>();
        public List<Outfit> outfits = new ArrayList<>();
        public boolean hayOutfitsDesactualizados;
        public boolean sinConexion;
    }

    private final DBHelper dbHelper;
    private final OutfitDao outfitDao;
    private final PrendaDao prendaDao;
    private final UsuarioDao usuarioDao;
    private final PreferenciaDao preferenciaDao;
    private final CambioDao cambioDao;
    private final ClimaDao climaDao;
    private final EventoDao eventoDao;
    private final GeneradorOutfits generador;
    private final MotorAprendizaje motorAprendizaje;

    public OutfitRepository(Context context) {
        Context app = context.getApplicationContext();
        dbHelper = DBHelper.getInstance(app);
        outfitDao = new OutfitDao(app);
        prendaDao = new PrendaDao(app);
        usuarioDao = new UsuarioDao(app);
        preferenciaDao = new PreferenciaDao(app);
        cambioDao = new CambioDao(app);
        climaDao = new ClimaDao(app);
        eventoDao = new EventoDao(app);
        generador = new GeneradorOutfits();
        motorAprendizaje = new MotorAprendizaje(app);
    }

    // =====================================================================
    // a) Cargar estado inicial del día
    // =====================================================================

    public void cargarEstadoInicial(long usuarioId, Callback<EstadoInicio> cb) {
        cargarEstadoInicial(usuarioId, -1, -1, cb);
    }

    /**
     * Carga usuario, clima en caché, eventos del día, prendas disponibles, preferencias
     * y outfits activos de hoy. Si no hay outfits hoy, o si llega {@code outfitRepetirId}
     * o {@code prendaFijaId}, prepara y persiste los outfits correspondientes.
     */
    public void cargarEstadoInicial(long usuarioId, long outfitRepetirId,
                                    long prendaFijaId, Callback<EstadoInicio> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                long ahora = System.currentTimeMillis();
                EstadoInicio estado = new EstadoInicio();

                estado.usuario = usuarioDao.obtener(usuarioId);
                estado.clima = cargarClimaActual(estado.usuario);
                estado.eventosHoy = eventoDao.listarDelDia(usuarioId, ahora);
                estado.eventoPrincipal = seleccionarEventoPrincipal(estado.eventosHoy);
                estado.prendasDisponibles = cargarPrendasDisponibles(usuarioId);
                estado.preferencias = preferenciaDao.listar(usuarioId);

                Map<Long, Prenda> mapaPrendas = indexarPrendas(estado.prendasDisponibles);

                if (outfitRepetirId > 0) {
                    Outfit repetido = clonarOutfitParaHoy(
                            usuarioId, outfitRepetirId, estado.clima, estado.eventoPrincipal, ahora);
                    List<Outfit> delDia = outfitDao.listarDelDia(usuarioId, ahora);
                    List<Outfit> ordenados = new ArrayList<>();
                    if (repetido != null) {
                        ordenados.add(repetido);
                    }
                    for (Outfit o : delDia) {
                        if (repetido == null || o.getId() != repetido.getId()) {
                            ordenados.add(o);
                        }
                    }
                    estado.outfits = ordenados;
                } else if (prendaFijaId > 0) {
                    Prenda fija = obtenerPrenda(prendaFijaId, mapaPrendas);
                    if (fija != null && fija.isDisponible()) {
                        List<Outfit> generados = generarYGuardar(
                                usuarioId, estado.prendasDisponibles, estado.clima,
                                estado.eventosHoy, estado.preferencias, estado.usuario, fija,
                                "Generado con prenda fija (" + fija.getNombre() + ")");
                        estado.outfits = generados;
                    } else {
                        estado.outfits = outfitDao.listarDelDia(usuarioId, ahora);
                    }
                } else {
                    List<Outfit> delDia = outfitDao.listarDelDia(usuarioId, ahora);
                    if (delDia.isEmpty() && !estado.prendasDisponibles.isEmpty()) {
                        delDia = generarYGuardar(
                                usuarioId, estado.prendasDisponibles, estado.clima,
                                estado.eventosHoy, estado.preferencias, estado.usuario, null,
                                "Generado por IA con el clima y la agenda de hoy");
                    }
                    estado.outfits = delDia;
                }

                rellenarPrendas(estado.outfits, mapaPrendas);
                estado.hayOutfitsDesactualizados = contieneDesactualizado(estado.outfits);

                notificarExito(cb, estado);
            } catch (Exception e) {
                notificarError(cb, "No se pudo cargar el inicio: " + e.getMessage());
            }
        });
    }

    // =====================================================================
    // b) Regenerar outfits del día
    // =====================================================================

    public void regenerarOutfits(long usuarioId, Callback<List<Outfit>> cb) {
        regenerarOutfits(usuarioId, -1, cb);
    }

    /**
     * Descarta las propuestas del día que no estén elegidas (registrando el descarte en
     * {@link CambioDao} y {@link MotorAprendizaje}), genera hasta 3 nuevas combinaciones
     * con {@link GeneradorOutfits} y las persiste en SQLite.
     */
    public void regenerarOutfits(long usuarioId, long prendaFijaId, Callback<List<Outfit>> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                long ahora = System.currentTimeMillis();
                Usuario usuario = usuarioDao.obtener(usuarioId);
                Clima clima = cargarClimaActual(usuario);
                List<Evento> eventosHoy = eventoDao.listarDelDia(usuarioId, ahora);
                List<Prenda> prendas = cargarPrendasDisponibles(usuarioId);
                List<Preferencia> preferencias = preferenciaDao.listar(usuarioId);
                Map<Long, Prenda> mapaPrendas = indexarPrendas(prendas);

                List<Outfit> actuales = outfitDao.listarDelDia(usuarioId, ahora);
                List<Outfit> aDescartar = new ArrayList<>();
                List<Outfit> conservados = new ArrayList<>();
                for (Outfit o : actuales) {
                    if (Constantes.OUTFIT_ELEGIDO.equals(o.getEstado())
                            || Constantes.OUTFIT_USADO.equals(o.getEstado())) {
                        conservados.add(o);
                    } else {
                        aDescartar.add(o);
                    }
                }

                Prenda fija = prendaFijaId > 0 ? obtenerPrenda(prendaFijaId, mapaPrendas) : null;

                // Generar primero en memoria antes de descartar los outfits anteriores
                List<Outfit> candidatosNuevos = generador.generar(
                        prendas, clima, eventosHoy, preferencias, usuario, fija);
                if (candidatosNuevos.isEmpty()) {
                    notificarError(cb,
                            "No hay suficientes prendas compatibles para generar nuevas combinaciones; conservamos tus propuestas vigentes.");
                    return;
                }

                // Solo si hay propuestas nuevas, descartar las anteriores no elegidas
                for (Outfit o : aDescartar) {
                    rellenarPrendasOutfit(o, mapaPrendas);
                    outfitDao.actualizarEstado(o.getId(), Constantes.OUTFIT_DESCARTADO);
                    cambioDao.insertar(new CambioOutfit(
                            o.getId(), Constantes.CAMBIO_DESCARTADO, "Regeneraste las propuestas del día"));
                    motorAprendizaje.registrarDescarte(usuarioId, o);
                }

                List<Outfit> nuevosGuardados = guardarOutfitsGenerados(
                        usuarioId, candidatosNuevos, "Propuesta regenerada por IA");

                List<Outfit> resultado = new ArrayList<>(nuevosGuardados);
                resultado.addAll(conservados);
                rellenarPrendas(resultado, mapaPrendas);

                notificarExito(cb, resultado);
            } catch (Exception e) {
                notificarError(cb, "No se pudieron regenerar los outfits: " + e.getMessage());
            }
        });
    }

    // =====================================================================
    // c) Elegir outfit para hoy
    // =====================================================================

    /**
     * Marca el outfit como {@code ELEGIDO}, registra el cambio en {@link CambioDao},
     * incrementa el uso de cada prenda en {@link PrendaDao#registrarUso(long)} y
     * notifica a {@link MotorAprendizaje#registrarEleccion(long, Outfit)}.
     */
    public void elegirOutfit(long usuarioId, long outfitId, Callback<Outfit> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                outfitDao.actualizarEstado(outfitId, Constantes.OUTFIT_ELEGIDO);
                cambioDao.insertar(new CambioOutfit(
                        outfitId, Constantes.CAMBIO_ELEGIDO, "Elegiste este outfit para hoy"));

                Outfit elegido = outfitDao.obtenerConPiezas(outfitId);
                if (elegido == null) {
                    notificarError(cb, "El outfit seleccionado ya no existe.");
                    return;
                }

                Map<Long, Prenda> mapaPrendas = indexarPrendas(cargarPrendasDisponibles(usuarioId));
                rellenarPrendasOutfit(elegido, mapaPrendas);

                for (PiezaOutfit pieza : elegido.getPiezas()) {
                    if (pieza != null && pieza.getPrendaId() > 0) {
                        prendaDao.registrarUso(pieza.getPrendaId());
                    }
                }
                motorAprendizaje.registrarEleccion(usuarioId, elegido);

                notificarExito(cb, elegido);
            } catch (Exception e) {
                notificarError(cb, "No se pudo elegir el outfit: " + e.getMessage());
            }
        });
    }

    // =====================================================================
    // d) Alternar favorito
    // =====================================================================

    /**
     * Actualiza el favorito en {@link OutfitDao#marcarFavorito(long, boolean)} y
     * notifica a {@link MotorAprendizaje} cuando pasa a favorito.
     */
    public void alternarFavorito(long usuarioId, long outfitId, boolean favorito, Callback<Boolean> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                outfitDao.marcarFavorito(outfitId, favorito);
                if (favorito) {
                    Outfit outfit = outfitDao.obtenerConPiezas(outfitId);
                    if (outfit != null) {
                        Map<Long, Prenda> mapaPrendas = indexarPrendas(cargarPrendasDisponibles(usuarioId));
                        rellenarPrendasOutfit(outfit, mapaPrendas);
                        motorAprendizaje.registrarEleccion(usuarioId, outfit);
                    }
                }
                notificarExito(cb, favorito);
            } catch (Exception e) {
                notificarError(cb, "No se pudo actualizar el favorito: " + e.getMessage());
            }
        });
    }

    // =====================================================================
    // e) Sustituir una pieza del outfit
    // =====================================================================

    /**
     * Sustituye la prenda de {@code rol} en {@link OutfitDao#actualizarPieza(long, String, long)}
     * (marca {@code MODIFICADO} e incrementa {@code version}), registra el cambio {@code SUSTITUCION}
     * en {@link CambioDao}, actualiza {@link MotorAprendizaje#registrarSustitucion(long, Prenda, String)}
     * y devuelve el {@link Outfit} actualizado con sus prendas rellenas.
     */
    public void sustituirPieza(long usuarioId, long outfitId, String rol,
                               Prenda nuevaPrenda, String criterio, Callback<Outfit> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                if (nuevaPrenda == null || nuevaPrenda.getId() <= 0 || rol == null) {
                    notificarError(cb, "Datos inválidos para sustituir la prenda.");
                    return;
                }

                Map<Long, Prenda> mapaPrendas = indexarPrendas(cargarPrendasDisponibles(usuarioId));
                Outfit antes = outfitDao.obtenerConPiezas(outfitId);
                if (antes == null) {
                    notificarError(cb, "El outfit ya no existe.");
                    return;
                }

                PiezaOutfit piezaAntes = antes.getPieza(rol);
                long prendaAntesId = piezaAntes != null ? piezaAntes.getPrendaId() : 0;
                Prenda prendaAntes = prendaAntesId > 0 ? obtenerPrenda(prendaAntesId, mapaPrendas) : null;

                boolean actualizadoOk = outfitDao.actualizarPieza(outfitId, rol, nuevaPrenda.getId());
                if (!actualizadoOk) {
                    notificarError(cb, "No se pudo actualizar la pieza del outfit.");
                    return;
                }

                CambioOutfit cambio = new CambioOutfit();
                cambio.setOutfitId(outfitId);
                cambio.setFecha(System.currentTimeMillis());
                cambio.setTipo(Constantes.CAMBIO_SUSTITUCION);
                cambio.setRol(rol);
                cambio.setPrendaAntesId(prendaAntesId);
                cambio.setPrendaDespuesId(nuevaPrenda.getId());
                cambio.setCriterio(criterio);
                cambio.setDescripcion(construirDescripcionSustitucion(prendaAntes, nuevaPrenda, rol));
                cambioDao.insertar(cambio);

                if (prendaAntes != null) {
                    motorAprendizaje.registrarSustitucion(usuarioId, prendaAntes, criterio);
                }

                Outfit actualizado = outfitDao.obtenerConPiezas(outfitId);
                if (actualizado != null) {
                    mapaPrendas.put(nuevaPrenda.getId(), nuevaPrenda);
                    rellenarPrendasOutfit(actualizado, mapaPrendas);
                }

                notificarExito(cb, actualizado);
            } catch (Exception e) {
                notificarError(cb, "Error al sustituir la prenda: " + e.getMessage());
            }
        });
    }

    // =====================================================================
    // f) Reevaluar outfits del día ante cambios de clima o agenda
    // =====================================================================

    /**
     * Revisa los outfits {@code PROPUESTO} y {@code ELEGIDO} de hoy contra las reglas de
     * {@link ReglasClima} y el evento principal actual. Si alguno deja de cumplir, lo marca
     * {@code DESACTUALIZADO}, registra {@code CLIMA_CAMBIO} o {@code AGENDA_CAMBIO} en
     * {@link CambioDao} y devuelve {@code true} para mostrar el banner de cambio.
     */
    public void reevaluarOutfitsDelDia(long usuarioId, boolean climaCambio,
                                       boolean agendaCambio, Callback<Boolean> cb) {
        DbExecutor.ejecutar(() -> {
            try {
                if (!climaCambio && !agendaCambio) {
                    notificarExito(cb, false);
                    return;
                }

                long ahora = System.currentTimeMillis();
                Usuario usuario = usuarioDao.obtener(usuarioId);
                String sensibilidad = (usuario != null && usuario.getSensibilidad() != null)
                        ? usuario.getSensibilidad()
                        : Constantes.SENS_NORMAL;
                boolean usarClima = usuario == null || usuario.isUsarClima();
                boolean usarAgenda = usuario == null || usuario.isUsarAgenda();

                Clima clima = usarClima ? cargarClimaActual(usuario) : null;
                List<Evento> eventosHoy = usarAgenda ? eventoDao.listarDelDia(usuarioId, ahora) : new ArrayList<>();
                Evento eventoPrincipal = seleccionarEventoPrincipal(eventosHoy);

                Map<Long, Prenda> mapaPrendas = indexarPrendas(cargarPrendasDisponibles(usuarioId));
                List<Outfit> delDia = outfitDao.listarDelDia(usuarioId, ahora);

                boolean algunoDesactualizado = false;
                for (Outfit outfit : delDia) {
                    String est = outfit.getEstado();
                    if (!Constantes.OUTFIT_PROPUESTO.equals(est)
                            && !Constantes.OUTFIT_ELEGIDO.equals(est)) {
                        continue;
                    }
                    rellenarPrendasOutfit(outfit, mapaPrendas);

                    boolean fallaClima = climaCambio && clima != null
                            && !cumpleClima(outfit, clima, sensibilidad);
                    boolean fallaAgenda = agendaCambio && eventoPrincipal != null
                            && !cumpleEvento(outfit, eventoPrincipal);

                    if (fallaClima || fallaAgenda) {
                        outfitDao.actualizarEstado(outfit.getId(), Constantes.OUTFIT_DESACTUALIZADO);
                        String tipoCambio = fallaClima ? Constantes.CAMBIO_CLIMA : Constantes.CAMBIO_AGENDA;
                        String desc = fallaClima
                                ? "El clima cambió (" + ReglasClima.explicar(
                                clima.getTemperatura(), clima.getProbLluvia(), sensibilidad) + ")"
                                : "Tu agenda cambió (" + eventoPrincipal.getTitulo() + ")";
                        cambioDao.insertar(new CambioOutfit(outfit.getId(), tipoCambio, desc));
                        algunoDesactualizado = true;
                    }
                }

                notificarExito(cb, algunoDesactualizado);
            } catch (Exception e) {
                notificarError(cb, "Error al reevaluar outfits: " + e.getMessage());
            }
        });
    }

    // =====================================================================
    // Helpers de generación, clonación y evaluación
    // =====================================================================

    private List<Outfit> generarYGuardar(long usuarioId, List<Prenda> prendas, Clima clima,
                                         List<Evento> eventosHoy, List<Preferencia> preferencias,
                                         Usuario usuario, Prenda prendaFija, String notaCambio) {
        List<Outfit> generados = generador.generar(
                prendas, clima, eventosHoy, preferencias, usuario, prendaFija);
        return guardarOutfitsGenerados(usuarioId, generados, notaCambio);
    }

    private List<Outfit> guardarOutfitsGenerados(long usuarioId, List<Outfit> generados, String notaCambio) {
        List<Outfit> guardados = new ArrayList<>();
        for (Outfit o : generados) {
            o.setUsuarioId(usuarioId);
            long id = outfitDao.insertar(o);
            if (id > 0) {
                cambioDao.insertar(new CambioOutfit(id, Constantes.CAMBIO_GENERADO, notaCambio));
                guardados.add(o);
            }
        }
        return guardados;
    }

    private Outfit clonarOutfitParaHoy(long usuarioId, long outfitOriginalId,
                                       Clima clima, Evento eventoPrincipal, long ahora) {
        Outfit original = outfitDao.obtenerConPiezas(outfitOriginalId);
        if (original == null) {
            return null;
        }
        Outfit copia = new Outfit();
        copia.setUsuarioId(usuarioId);
        copia.setNombre(original.getNombre());
        copia.setFecha(ahora);
        copia.setEstado(Constantes.OUTFIT_PROPUESTO);
        copia.setOrigen(original.getOrigen() != null ? original.getOrigen() : Constantes.ORIGEN_IA);
        copia.setPuntuacion(original.getPuntuacion());
        copia.setRazon(original.getRazon());
        copia.setFavorito(false);
        copia.setVersion(1);
        copia.setClimaId(clima != null ? clima.getId() : original.getClimaId());
        copia.setEventoId(eventoPrincipal != null ? eventoPrincipal.getId() : original.getEventoId());

        List<PiezaOutfit> piezasCopia = new ArrayList<>();
        for (PiezaOutfit p : original.getPiezas()) {
            piezasCopia.add(new PiezaOutfit(p.getPrendaId(), p.getRol()));
        }
        copia.setPiezas(piezasCopia);

        long nuevoId = outfitDao.insertar(copia);
        if (nuevoId <= 0) {
            return null;
        }
        cambioDao.insertar(new CambioOutfit(
                nuevoId, Constantes.CAMBIO_GENERADO, "Repetiste este look desde tu historial"));
        return copia;
    }

    private boolean cumpleClima(Outfit outfit, Clima clima, String sensibilidad) {
        String rango = ReglasClima.rango(clima.getTemperatura(), sensibilidad);
        boolean llueve = ReglasClima.hayLluvia(clima.getProbLluvia());
        boolean capaObligatoria = ReglasClima.capaObligatoria(
                clima.getTemperatura(), sensibilidad, clima.getProbLluvia());
        int abrigoMin = ReglasClima.abrigoMinimo(clima.getTemperatura(), sensibilidad);
        int abrigoMax = ReglasClima.abrigoMaximo(clima.getTemperatura(), sensibilidad);

        PiezaOutfit capa = outfit.getPieza(Constantes.ROL_CAPA);
        if (capaObligatoria && capa == null) {
            return false;
        }
        if (ReglasClima.RANGO_CALOR.equals(rango) && !llueve && capa != null) {
            return false;
        }

        for (PiezaOutfit pieza : outfit.getPiezas()) {
            Prenda p = pieza.getPrenda();
            if (p == null || !p.isDisponible()) {
                return false;
            }
            String rol = pieza.getRol();
            if (llueve && (Constantes.ROL_CAPA.equals(rol) || Constantes.ROL_CALZADO.equals(rol))
                    && !p.isAptaLluvia()) {
                return false;
            }
            boolean esImpermeableCalor = ReglasClima.RANGO_CALOR.equals(rango)
                    && llueve && Constantes.ROL_CAPA.equals(rol) && p.isAptaLluvia();
            boolean aplicaMin = !Constantes.ROL_ACCESORIO.equals(rol);
            if (!esImpermeableCalor) {
                if ((aplicaMin && p.getNivelAbrigo() < abrigoMin) || p.getNivelAbrigo() > abrigoMax) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean cumpleEvento(Outfit outfit, Evento evento) {
        String codigo = evento.getCodigo() != null
                ? evento.getCodigo().trim().toUpperCase(Locale.ROOT)
                : "";
        if (codigo.isEmpty()) return true;

        for (PiezaOutfit pieza : outfit.getPiezas()) {
            Prenda p = pieza.getPrenda();
            if (p == null) continue;
            List<String> ocasiones = p.getOcasionesLista();
            if (ocasiones.isEmpty()) continue;

            boolean encaja = false;
            for (String oc : ocasiones) {
                String o = oc.trim().toUpperCase(Locale.ROOT);
                if (Constantes.CODIGO_FORMAL.equals(codigo)) {
                    encaja = Constantes.CODIGO_FORMAL.equals(o) || Constantes.CODIGO_FIESTA.equals(o);
                } else if (Constantes.CODIGO_FIESTA.equals(codigo)) {
                    encaja = Constantes.CODIGO_FIESTA.equals(o)
                            || Constantes.CODIGO_FORMAL.equals(o)
                            || Constantes.CODIGO_SMART.equals(o);
                } else if (Constantes.CODIGO_SMART.equals(codigo)) {
                    encaja = Constantes.CODIGO_SMART.equals(o)
                            || "TRABAJO".equals(o)
                            || Constantes.CODIGO_FORMAL.equals(o);
                } else if (Constantes.CODIGO_CASUAL.equals(codigo)) {
                    encaja = Constantes.CODIGO_CASUAL.equals(o)
                            || Constantes.CODIGO_SMART.equals(o)
                            || "TRABAJO".equals(o);
                } else if (Constantes.CODIGO_DEPORTE.equals(codigo)) {
                    encaja = Constantes.CODIGO_DEPORTE.equals(o) || Constantes.CODIGO_CASUAL.equals(o);
                } else {
                    encaja = codigo.equals(o);
                }
                if (encaja) break;
            }
            if (!encaja) {
                return false;
            }
        }
        return true;
    }

    private Clima cargarClimaActual(Usuario usuario) {
        if (usuario == null || usuario.getCiudad() == null || usuario.getCiudad().trim().isEmpty()) {
            return null;
        }
        String ciudadUsuario = usuario.getCiudad().trim();
        Clima ultimo = climaDao.ultimo(ciudadUsuario);
        if (ultimo != null && ultimo.getCiudad() != null
                && ultimo.getCiudad().trim().equalsIgnoreCase(ciudadUsuario)) {
            return ultimo;
        }
        return null;
    }

    // =====================================================================
    // Carga de prendas (contrato PrendaDao + fallback temporal para DatosDemo)
    // =====================================================================

    private List<Prenda> cargarPrendasDisponibles(long usuarioId) {
        List<Prenda> prendas = prendaDao.listarDisponibles(usuarioId);
        if (prendas != null && !prendas.isEmpty()) {
            return prendas;
        }
        // TODO integración: quitar fallback cuando PrendaDao esté implementado
        List<Prenda> fallback = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT * FROM prenda WHERE usuario_id = ? AND estado = ? ORDER BY fecha_registro DESC, id DESC",
                new String[]{String.valueOf(usuarioId), Constantes.PRENDA_DISPONIBLE})) {
            while (c.moveToNext()) {
                fallback.add(leerPrendaCursor(c));
            }
        }
        return fallback;
    }

    private Prenda obtenerPrenda(long prendaId, Map<Long, Prenda> cache) {
        if (cache != null && cache.containsKey(prendaId)) {
            return cache.get(prendaId);
        }
        Prenda p = prendaDao.obtener(prendaId);
        if (p != null) {
            if (cache != null) cache.put(prendaId, p);
            return p;
        }
        // TODO integración: quitar fallback cuando PrendaDao esté implementado
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT * FROM prenda WHERE id = ?",
                new String[]{String.valueOf(prendaId)})) {
            if (c.moveToFirst()) {
                Prenda leida = leerPrendaCursor(c);
                if (cache != null) cache.put(prendaId, leida);
                return leida;
            }
        }
        return null;
    }

    private Prenda leerPrendaCursor(Cursor c) {
        Prenda p = new Prenda();
        p.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        p.setUsuarioId(c.getLong(c.getColumnIndexOrThrow("usuario_id")));
        p.setNombre(c.getString(c.getColumnIndexOrThrow("nombre")));
        p.setCategoria(c.getString(c.getColumnIndexOrThrow("categoria")));
        p.setTipo(c.getString(c.getColumnIndexOrThrow("tipo")));
        p.setColor(c.getString(c.getColumnIndexOrThrow("color")));
        p.setColorHex(c.getString(c.getColumnIndexOrThrow("color_hex")));
        p.setTemporadas(c.getString(c.getColumnIndexOrThrow("temporadas")));
        p.setNivelAbrigo(c.getInt(c.getColumnIndexOrThrow("nivel_abrigo")));
        p.setAptaLluvia(c.getInt(c.getColumnIndexOrThrow("apta_lluvia")) == 1);
        p.setOcasiones(c.getString(c.getColumnIndexOrThrow("ocasiones")));
        p.setMarca(c.getString(c.getColumnIndexOrThrow("marca")));
        p.setMaterial(c.getString(c.getColumnIndexOrThrow("material")));
        p.setEtiquetas(c.getString(c.getColumnIndexOrThrow("etiquetas")));
        p.setRutaOriginal(c.getString(c.getColumnIndexOrThrow("ruta_original")));
        p.setRutaSinFondo(c.getString(c.getColumnIndexOrThrow("ruta_sin_fondo")));
        p.setEstado(c.getString(c.getColumnIndexOrThrow("estado")));
        p.setFavorita(c.getInt(c.getColumnIndexOrThrow("favorita")) == 1);
        p.setVecesUsada(c.getInt(c.getColumnIndexOrThrow("veces_usada")));
        int idxUltimoUso = c.getColumnIndexOrThrow("ultimo_uso");
        p.setUltimoUso(c.isNull(idxUltimoUso) ? 0 : c.getLong(idxUltimoUso));
        p.setFechaRegistro(c.getLong(c.getColumnIndexOrThrow("fecha_registro")));
        return p;
    }

    private void rellenarPrendas(List<Outfit> outfits, Map<Long, Prenda> mapaPrendas) {
        if (outfits == null) return;
        for (Outfit o : outfits) {
            rellenarPrendasOutfit(o, mapaPrendas);
        }
    }

    private void rellenarPrendasOutfit(Outfit outfit, Map<Long, Prenda> mapaPrendas) {
        if (outfit == null || outfit.getPiezas() == null) return;
        for (PiezaOutfit pieza : outfit.getPiezas()) {
            if (pieza != null && pieza.getPrenda() == null && pieza.getPrendaId() > 0) {
                pieza.setPrenda(obtenerPrenda(pieza.getPrendaId(), mapaPrendas));
            }
        }
    }

    private static Map<Long, Prenda> indexarPrendas(List<Prenda> prendas) {
        Map<Long, Prenda> mapa = new HashMap<>();
        if (prendas != null) {
            for (Prenda p : prendas) {
                if (p != null && p.getId() > 0) {
                    mapa.put(p.getId(), p);
                }
            }
        }
        return mapa;
    }

    private static boolean contieneDesactualizado(List<Outfit> outfits) {
        if (outfits == null) return false;
        for (Outfit o : outfits) {
            if (o != null && Constantes.OUTFIT_DESACTUALIZADO.equals(o.getEstado())) {
                return true;
            }
        }
        return false;
    }

    private static Evento seleccionarEventoPrincipal(List<Evento> eventos) {
        if (eventos == null || eventos.isEmpty()) return null;
        Evento mejor = null;
        int mejorPrio = -1;
        for (Evento e : eventos) {
            if (e == null || Constantes.EVENTO_CANCELADO.equalsIgnoreCase(e.getEstado())) continue;
            int prio = prioridadCodigo(e.getCodigo());
            if (mejor == null || prio > mejorPrio
                    || (prio == mejorPrio && e.getInicio() < mejor.getInicio())) {
                mejor = e;
                mejorPrio = prio;
            }
        }
        return mejor;
    }

    private static int prioridadCodigo(String codigo) {
        if (codigo == null) return 0;
        String c = codigo.trim().toUpperCase(Locale.ROOT);
        if (Constantes.CODIGO_FORMAL.equals(c)) return 5;
        if (Constantes.CODIGO_FIESTA.equals(c)) return 4;
        if (Constantes.CODIGO_SMART.equals(c)) return 3;
        if (Constantes.CODIGO_CASUAL.equals(c)) return 2;
        if (Constantes.CODIGO_DEPORTE.equals(c)) return 1;
        return 0;
    }

    private static String construirDescripcionSustitucion(Prenda antes, Prenda nueva, String rol) {
        String nombreNueva = nueva.getNombre() != null ? nueva.getNombre().trim() : "nueva prenda";
        if (antes != null && antes.getNombre() != null && !antes.getNombre().trim().isEmpty()) {
            return "Cambiaste " + antes.getNombre().trim() + " por " + nombreNueva;
        }
        return "Cambiaste la pieza " + rol.toLowerCase(Locale.ROOT) + " por " + nombreNueva;
    }

    private static <T> void notificarExito(Callback<T> cb, T resultado) {
        if (cb != null) {
            DbExecutor.enUi(() -> cb.onExito(resultado));
        }
    }

    private static void notificarError(Callback<?> cb, String mensaje) {
        if (cb != null) {
            DbExecutor.enUi(() -> cb.onError(mensaje));
        }
    }
}
