package com.example.armariointeligente.repository;

import android.content.Context;

import com.example.armariointeligente.database.CambioDao;
import com.example.armariointeligente.database.ClimaDao;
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
        public boolean outfitsActualizados;
    }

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
                estado.eventoPrincipal = GeneradorOutfits.seleccionarEventoPrincipal(estado.eventosHoy, ahora);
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
                    } else if (!delDia.isEmpty()) {
                        rellenarPrendas(delDia, mapaPrendas);
                        if (recalcularPorCambioAgenda(usuarioId, estado, delDia, ahora)) {
                            delDia = outfitDao.listarDelDia(usuarioId, ahora);
                            rellenarPrendas(delDia, mapaPrendas);
                            estado.outfitsActualizados = true;
                        }
                        if (recalcularPorPrendaNueva(usuarioId, estado, delDia, ahora)) {
                            delDia = outfitDao.listarDelDia(usuarioId, ahora);
                            estado.outfitsActualizados = true;
                        }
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
     * {@link ReglasClima} y el evento principal actual.
     *
     * <p>Las propuestas automáticas ({@code PROPUESTO}, {@code IA}, sin favorito) se regeneran
     * automáticamente con el nuevo contexto si hay combinaciones válidas; los outfits elegidos,
     * favoritos o modificados que dejen de cumplir se marcan {@code DESACTUALIZADO} y se registra
     * {@code CLIMA_CAMBIO} o {@code AGENDA_CAMBIO} en {@link CambioDao}.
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
                Evento eventoPrincipal = GeneradorOutfits.seleccionarEventoPrincipal(eventosHoy, ahora);

                List<Prenda> prendas = cargarPrendasDisponibles(usuarioId);
                List<Preferencia> preferencias = preferenciaDao.listar(usuarioId);
                Map<Long, Prenda> mapaPrendas = indexarPrendas(prendas);
                List<Outfit> delDia = outfitDao.listarDelDia(usuarioId, ahora);

                boolean algunoDesactualizado = false;
                List<Outfit> propuestasAReemplazar = new ArrayList<>();

                for (Outfit outfit : delDia) {
                    String est = outfit.getEstado();
                    if (!Constantes.OUTFIT_PROPUESTO.equals(est)
                            && !Constantes.OUTFIT_ELEGIDO.equals(est)) {
                        continue;
                    }
                    rellenarPrendasOutfit(outfit, mapaPrendas);

                    boolean fallaClima = climaCambio && usarClima && clima != null
                            && !cumpleClima(outfit, clima, sensibilidad);
                    boolean fallaAgenda = agendaCambio && usarAgenda
                            && requiereActualizarPorAgenda(outfit, eventoPrincipal, clima);

                    if (esPropuestaReemplazable(outfit)) {
                        if (fallaClima || fallaAgenda || (agendaCambio && usarAgenda) || (climaCambio && usarClima)) {
                            propuestasAReemplazar.add(outfit);
                        }
                    } else if (fallaClima || fallaAgenda) {
                        marcarDesactualizadoPorContexto(
                                outfit.getId(), fallaClima, clima, sensibilidad, eventoPrincipal);
                        algunoDesactualizado = true;
                    }
                }

                boolean debeRegenerar = (!propuestasAReemplazar.isEmpty() || algunoDesactualizado)
                        && !prendas.isEmpty();
                if (debeRegenerar) {
                    List<Outfit> candidatosNuevos = generador.generar(
                            prendas, clima, eventosHoy, preferencias, usuario, null);
                    if (!candidatosNuevos.isEmpty()) {
                        long fechaNueva = calcularFechaPostEvento(ahora, eventoPrincipal);
                        for (Outfit o : candidatosNuevos) {
                            o.setFecha(fechaNueva);
                        }
                        boolean prioridadClima = climaCambio && usarClima && (!agendaCambio || !usarAgenda);
                        String tipoCambio = prioridadClima ? Constantes.CAMBIO_CLIMA : Constantes.CAMBIO_AGENDA;
                        String nota = construirNotaCambioContexto(
                                prioridadClima, clima, sensibilidad, eventoPrincipal);
                        for (Outfit o : propuestasAReemplazar) {
                            outfitDao.actualizarEstado(o.getId(), Constantes.OUTFIT_DESCARTADO);
                            cambioDao.insertar(new CambioOutfit(o.getId(), tipoCambio, nota));
                        }
                        guardarOutfitsGenerados(usuarioId, candidatosNuevos, nota);
                    } else {
                        for (Outfit o : propuestasAReemplazar) {
                            boolean fallaClima = climaCambio && usarClima && clima != null
                                    && !cumpleClima(o, clima, sensibilidad);
                            boolean fallaAgenda = agendaCambio && usarAgenda
                                    && requiereActualizarPorAgenda(o, eventoPrincipal, clima);
                            if (fallaClima || fallaAgenda) {
                                marcarDesactualizadoPorContexto(
                                        o.getId(), fallaClima, clima, sensibilidad, eventoPrincipal);
                                algunoDesactualizado = true;
                            }
                        }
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
    // Carga de prendas (contrato PrendaDao)
    // =====================================================================

    private List<Prenda> cargarPrendasDisponibles(long usuarioId) {
        List<Prenda> prendas = prendaDao.listarDisponibles(usuarioId);
        return prendas != null ? prendas : new ArrayList<>();
    }

    private Prenda obtenerPrenda(long prendaId, Map<Long, Prenda> cache) {
        if (cache != null && cache.containsKey(prendaId)) {
            return cache.get(prendaId);
        }
        Prenda p = prendaDao.obtener(prendaId);
        if (p != null && cache != null) {
            cache.put(prendaId, p);
        }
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

    /**
     * Si se agregó ropa después de generar los outfits de hoy, genera propuestas nuevas que la
     * toman en cuenta (destacando la prenda recién agregada si cumple los filtros duros del día).
     * Funciona incluso si hoy solo había outfits elegidos, favoritos o modificados, sin tocarlos
     * ni contar como descarte para el aprendizaje.
     *
     * @return true si se guardaron propuestas nuevas
     */
    private boolean recalcularPorPrendaNueva(long usuarioId, EstadoInicio estado,
                                             List<Outfit> delDia, long ahora) {
        if (delDia.isEmpty() || estado.prendasDisponibles.isEmpty()) {
            return false;
        }
        List<Outfit> anteriores = new ArrayList<>();
        long ultimaFechaOutfit = 0;
        for (Outfit o : delDia) {
            if (o == null) continue;
            ultimaFechaOutfit = Math.max(ultimaFechaOutfit, o.getFecha());
            if (esPropuestaReemplazable(o)) {
                anteriores.add(o);
            }
        }

        Prenda prendaMasReciente = null;
        for (Prenda p : estado.prendasDisponibles) {
            if (p != null && p.getFechaRegistro() > ultimaFechaOutfit) {
                if (prendaMasReciente == null
                        || p.getFechaRegistro() > prendaMasReciente.getFechaRegistro()
                        || (p.getFechaRegistro() == prendaMasReciente.getFechaRegistro()
                        && p.getId() > prendaMasReciente.getId())) {
                    prendaMasReciente = p;
                }
            }
        }
        if (prendaMasReciente == null) {
            return false;
        }

        List<Outfit> candidatos = generarIncluyendoPrendaNuevaSiCompatible(
                estado.prendasDisponibles, estado.clima, estado.eventosHoy,
                estado.preferencias, estado.usuario, prendaMasReciente);
        if (candidatos.isEmpty()) {
            return false; // se conservan las anteriores
        }

        long fechaNueva = Math.max(ahora, prendaMasReciente.getFechaRegistro() + 1);
        for (Outfit o : candidatos) {
            o.setFecha(fechaNueva);
        }
        List<Outfit> nuevos = guardarOutfitsGenerados(
                usuarioId, candidatos, "Generado por IA con tu ropa nueva");
        if (nuevos.isEmpty()) {
            return false;
        }

        for (Outfit o : anteriores) {
            outfitDao.actualizarEstado(o.getId(), Constantes.OUTFIT_DESCARTADO);
            cambioDao.insertar(new CambioOutfit(o.getId(), Constantes.CAMBIO_DESCARTADO,
                    "Agregaste ropa y se recalcularon las propuestas"));
        }
        return true;
    }

    /**
     * Red de seguridad al abrir o volver a Inicio: si el evento principal del día ya no coincide
     * con los outfits activos (porque se agregó, editó o eliminó un evento en Agenda o se cambió
     * la configuración de agenda), actualiza las propuestas automáticas y marca los outfits
     * elegidos incompatibles como {@code DESACTUALIZADO}.
     */
    private boolean recalcularPorCambioAgenda(long usuarioId, EstadoInicio estado,
                                              List<Outfit> delDia, long ahora) {
        if (delDia.isEmpty() || estado.prendasDisponibles.isEmpty()) {
            return false;
        }
        boolean usarClima = estado.usuario == null || estado.usuario.isUsarClima();
        boolean usarAgenda = estado.usuario == null || estado.usuario.isUsarAgenda();
        Clima climaEfectivo = usarClima ? estado.clima : null;
        Evento eventoEfectivo = usarAgenda ? estado.eventoPrincipal : null;

        List<Outfit> propuestasDesfasadas = new ArrayList<>();
        List<Outfit> otrosDesfasados = new ArrayList<>();
        boolean hayPropuestaValida = false;

        for (Outfit o : delDia) {
            if (o == null) continue;
            String est = o.getEstado();
            if (!Constantes.OUTFIT_PROPUESTO.equals(est)
                    && !Constantes.OUTFIT_ELEGIDO.equals(est)) {
                continue;
            }
            boolean desfasado = requiereActualizarPorAgenda(o, eventoEfectivo, climaEfectivo);
            boolean editadoDespues = esPropuestaReemplazable(o)
                    && eventoEfectivo != null
                    && eventoEfectivo.getActualizado() > o.getFecha()
                    && eventoEfectivo.getActualizado() <= ahora;

            if (desfasado || editadoDespues) {
                if (esPropuestaReemplazable(o)) {
                    propuestasDesfasadas.add(o);
                } else if (desfasado) {
                    otrosDesfasados.add(o);
                }
            } else if (Constantes.OUTFIT_PROPUESTO.equals(est)) {
                hayPropuestaValida = true;
            }
        }

        if (propuestasDesfasadas.isEmpty() && (otrosDesfasados.isEmpty() || hayPropuestaValida)) {
            return false;
        }

        String sensibilidad = (estado.usuario != null && estado.usuario.getSensibilidad() != null)
                ? estado.usuario.getSensibilidad()
                : Constantes.SENS_NORMAL;
        for (Outfit o : otrosDesfasados) {
            marcarDesactualizadoPorContexto(
                    o.getId(), false, climaEfectivo, sensibilidad, eventoEfectivo);
        }

        List<Outfit> candidatos = generador.generar(
                estado.prendasDisponibles, estado.clima, estado.eventosHoy,
                estado.preferencias, estado.usuario, null);
        if (candidatos.isEmpty()) {
            for (Outfit o : propuestasDesfasadas) {
                marcarDesactualizadoPorContexto(
                        o.getId(), false, climaEfectivo, sensibilidad, eventoEfectivo);
            }
            return !otrosDesfasados.isEmpty() || !propuestasDesfasadas.isEmpty();
        }

        long fechaNueva = calcularFechaPostEvento(ahora, eventoEfectivo);
        for (Outfit o : candidatos) {
            o.setFecha(fechaNueva);
        }
        String nota = construirNotaCambioContexto(
                false, climaEfectivo, sensibilidad, eventoEfectivo);
        for (Outfit o : propuestasDesfasadas) {
            outfitDao.actualizarEstado(o.getId(), Constantes.OUTFIT_DESCARTADO);
            cambioDao.insertar(new CambioOutfit(o.getId(), Constantes.CAMBIO_AGENDA, nota));
        }
        List<Outfit> nuevos = guardarOutfitsGenerados(usuarioId, candidatos, nota);
        return !nuevos.isEmpty() || !otrosDesfasados.isEmpty();
    }

    private List<Outfit> generarIncluyendoPrendaNuevaSiCompatible(
            List<Prenda> prendas, Clima clima, List<Evento> eventosHoy,
            List<Preferencia> preferencias, Usuario usuario, Prenda prendaNueva) {
        List<Outfit> base = generador.generar(prendas, clima, eventosHoy, preferencias, usuario, null);
        if (prendaNueva == null || contienePrendaEnLista(base, prendaNueva.getId())) {
            return base;
        }
        if (!generador.esCompatibleConContexto(prendaNueva, clima, eventosHoy, preferencias, usuario)) {
            return base;
        }
        List<Outfit> conNueva = generador.generar(
                prendas, clima, eventosHoy, preferencias, usuario, prendaNueva);
        if (conNueva.isEmpty()) {
            return base;
        }

        List<Outfit> combinados = new ArrayList<>();
        Outfit destacado = conNueva.get(0);
        combinados.add(destacado);

        PiezaOutfit supDestacado = destacado.getPieza(Constantes.ROL_SUPERIOR);
        long supDestacadoId = supDestacado != null ? supDestacado.getPrendaId() : -1;

        for (Outfit o : base) {
            if (combinados.size() >= 3) break;
            PiezaOutfit sup = o.getPieza(Constantes.ROL_SUPERIOR);
            long supId = sup != null ? sup.getPrendaId() : -1;
            if (supDestacadoId > 0 && supId == supDestacadoId) {
                continue;
            }
            combinados.add(o);
        }
        renumerarNombres(combinados);
        return combinados;
    }

    private boolean requiereActualizarPorAgenda(Outfit outfit, Evento eventoPrincipal, Clima clima) {
        long eventoActualId = eventoPrincipal != null ? eventoPrincipal.getId() : 0;
        long eventoOutfitId = outfit.getEventoId();

        if (eventoPrincipal == null) {
            return eventoOutfitId > 0 || razonDeEvento(outfit);
        }
        if (eventoOutfitId != eventoActualId) {
            return true;
        }
        if (!cumpleEvento(outfit, eventoPrincipal)) {
            return true;
        }
        if (!codigoCoincideConOutfit(outfit, eventoPrincipal.getCodigo())) {
            return true;
        }
        if (eventoPrincipal.isAireLibre() && clima != null
                && ReglasClima.hayLluvia(clima.getProbLluvia())) {
            for (PiezaOutfit pieza : outfit.getPiezas()) {
                Prenda p = pieza.getPrenda();
                String rol = pieza.getRol();
                if (p != null
                        && (Constantes.ROL_CAPA.equals(rol) || Constantes.ROL_CALZADO.equals(rol))
                        && !p.isAptaLluvia()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void marcarDesactualizadoPorContexto(long outfitId, boolean fallaClima, Clima clima,
                                                 String sensibilidad, Evento eventoPrincipal) {
        outfitDao.actualizarEstado(outfitId, Constantes.OUTFIT_DESACTUALIZADO);
        String tipoCambio = fallaClima ? Constantes.CAMBIO_CLIMA : Constantes.CAMBIO_AGENDA;
        String desc = construirNotaCambioContexto(fallaClima, clima, sensibilidad, eventoPrincipal);
        cambioDao.insertar(new CambioOutfit(outfitId, tipoCambio, desc));
    }

    private static String construirNotaCambioContexto(boolean esClima, Clima clima,
                                                      String sensibilidad, Evento eventoPrincipal) {
        if (esClima && clima != null) {
            return "El clima cambió (" + ReglasClima.explicar(
                    clima.getTemperatura(), clima.getProbLluvia(), sensibilidad) + ")";
        }
        if (eventoPrincipal != null && eventoPrincipal.getTitulo() != null
                && !eventoPrincipal.getTitulo().trim().isEmpty()) {
            return "Tu agenda cambió (" + eventoPrincipal.getTitulo().trim() + ")";
        }
        return "Tu agenda cambió (sin eventos programados hoy)";
    }

    private static long calcularFechaPostEvento(long ahora, Evento eventoPrincipal) {
        if (eventoPrincipal != null && eventoPrincipal.getActualizado() > 0
                && eventoPrincipal.getActualizado() <= ahora) {
            return Math.max(ahora, eventoPrincipal.getActualizado() + 1);
        }
        return ahora;
    }

    private static boolean esPropuestaReemplazable(Outfit o) {
        return o != null
                && Constantes.OUTFIT_PROPUESTO.equals(o.getEstado())
                && Constantes.ORIGEN_IA.equals(o.getOrigen())
                && !o.isFavorito();
    }

    private static boolean razonDeEvento(Outfit outfit) {
        if (outfit == null || outfit.getRazon() == null) return false;
        return outfit.getRazon().trim().toLowerCase(Locale.ROOT).startsWith("evento ");
    }

    private static boolean codigoCoincideConOutfit(Outfit outfit, String codigoEvento) {
        if (outfit == null || codigoEvento == null || codigoEvento.trim().isEmpty()) {
            return true;
        }
        if (outfit.getRazon() == null) {
            return true;
        }
        String razon = outfit.getRazon().trim().toLowerCase(Locale.ROOT);
        if (!razon.startsWith("evento ")) {
            return false;
        }
        String prefijo = "evento " + codigoEvento.trim().toLowerCase(Locale.ROOT);
        return razon.startsWith(prefijo);
    }

    private static boolean contienePrendaEnLista(List<Outfit> outfits, long prendaId) {
        if (outfits == null || prendaId <= 0) return false;
        for (Outfit o : outfits) {
            if (o == null || o.getPiezas() == null) continue;
            for (PiezaOutfit p : o.getPiezas()) {
                if (p != null && p.getPrendaId() == prendaId) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void renumerarNombres(List<Outfit> outfits) {
        for (int i = 0; i < outfits.size(); i++) {
            Outfit o = outfits.get(i);
            if (o == null || o.getNombre() == null) continue;
            String limpio = o.getNombre().replaceAll("\\s*#\\d+$", "").trim();
            if (!limpio.isEmpty()) {
                o.setNombre(limpio + " #" + (i + 1));
            }
        }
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
