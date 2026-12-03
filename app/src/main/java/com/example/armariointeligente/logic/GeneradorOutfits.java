package com.example.armariointeligente.logic;

import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Constantes;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Motor de generación y combinación de outfits. Dueño: Integrante 4.
 *
 * <p>Clase pura (sin {@code Context}, SQLite ni Volley) para poder probarla con
 * pruebas unitarias usando listas en memoria.
 */
public class GeneradorOutfits {

    /** Criterio adicional del bottom sheet (chip "Tonos neutros"). */
    public static final String CRITERIO_NEUTROS = "NEUTROS";

    private static final int MAX_OUTFITS_CARRUSEL = 3;
    private static final int LIMITE_CANDIDATAS_ROL = 15;
    private static final double TEMP_CAPA_SUGERIDA = 18.0;

    // Pesos de afinidad para combinablesCon
    private static final double PESO_AFINIDAD_COLOR = 0.45;
    private static final double PESO_AFINIDAD_TEMPORADA = 0.30;
    private static final double PESO_AFINIDAD_OCASION = 0.25;

    // Pesos de puntuación global de outfits (sección 10)
    private static final double PESO_OUTFIT_COLOR = 0.30;
    private static final double PESO_OUTFIT_CLIMA = 0.25;
    private static final double PESO_OUTFIT_EVENTO = 0.20;
    private static final double PESO_OUTFIT_PREFERENCIAS = 0.15;
    private static final double PESO_OUTFIT_ROTACION = 0.10;

    private static final String TEMPORADA_PRIMAVERA = "PRIMAVERA";
    private static final String TEMPORADA_VERANO = "VERANO";
    private static final String TEMPORADA_OTONO = "OTONO";
    private static final String TEMPORADA_INVIERNO = "INVIERNO";
    private static final String TEMPORADA_TODO_EL_ANO = "TODO_EL_ANO";

    /** Colores neutros: combinan armónicamente con cualquier otro color (sección 10). */
    private static final Set<String> COLORES_NEUTROS = new HashSet<>(Arrays.asList(
            "blanco", "marfil", "crema", "beige", "arena",
            "gris", "negro", "marino", "azul marino",
            "cafe", "marron", "camel", "taupe", "caqui", "khaki"
    ));

    /** Pares de colores no neutros que mantienen buena armonía (análogos o paleta tierra/editorial). */
    private static final Set<String> PARES_ARMONICOS = new HashSet<>(Arrays.asList(
            parOrdenado("salvia", "terracota"),
            parOrdenado("salvia", "verde"),
            parOrdenado("salvia", "oliva"),
            parOrdenado("salvia", "celeste"),
            parOrdenado("salvia", "rosa"),
            parOrdenado("terracota", "oliva"),
            parOrdenado("terracota", "mostaza"),
            parOrdenado("terracota", "verde"),
            parOrdenado("celeste", "azul"),
            parOrdenado("celeste", "rosa"),
            parOrdenado("vino", "rosa"),
            parOrdenado("burdeos", "rosa"),
            parOrdenado("morado", "lila"),
            parOrdenado("morado", "lavanda"),
            parOrdenado("verde", "oliva")
    ));

    /** Escala de formalidad para evaluar cercanía entre ocasiones. */
    private static final Map<String, Integer> NIVEL_FORMALIDAD = crearMapaFormalidad();

    /** Prioridad de códigos de vestimenta de eventos (FORMAL > FIESTA > SMART > CASUAL > DEPORTE). */
    private static final Map<String, Integer> PRIORIDAD_EVENTO = crearMapaPrioridadEvento();

    public GeneradorOutfits() {
    }

    // =====================================================================
    // 1. Generación principal de outfits (sección 10)
    // =====================================================================

    /**
     * Genera hasta los 3 mejores outfits para el contexto actual (sin prenda fija).
     * Nunca devuelve {@code null}.
     */
    public List<Outfit> generar(List<Prenda> prendas, Clima clima, List<Evento> eventos,
                                List<Preferencia> preferencias, Usuario usuario) {
        return generar(prendas, clima, eventos, preferencias, usuario, null, System.currentTimeMillis());
    }

    /**
     * Genera hasta los 3 mejores outfits para el contexto actual, incluyendo opcionalmente
     * {@code prendaFija} en su rol correspondiente. Nunca devuelve {@code null}.
     */
    public List<Outfit> generar(List<Prenda> prendas, Clima clima, List<Evento> eventos,
                                List<Preferencia> preferencias, Usuario usuario, Prenda prendaFija) {
        return generar(prendas, clima, eventos, preferencias, usuario, prendaFija, System.currentTimeMillis());
    }

    /**
     * Sobrecarga con fecha de referencia explícita (epoch ms) para determinar la temporada actual
     * de forma determinista en pruebas o reevaluaciones.
     */
    public List<Outfit> generar(List<Prenda> prendas, Clima clima, List<Evento> eventos,
                                List<Preferencia> preferencias, Usuario usuario,
                                Prenda prendaFija, long fechaReferenciaMillis) {
        if (prendas == null || prendas.isEmpty()) {
            return new ArrayList<>();
        }
        if (prendaFija != null && !prendaFija.isDisponible()) {
            return new ArrayList<>();
        }

        boolean usarClima = usuario == null || usuario.isUsarClima();
        boolean usarAgenda = usuario == null || usuario.isUsarAgenda();
        boolean usarAprendizaje = usuario == null || usuario.isAprender();
        String sensibilidad = (usuario != null && usuario.getSensibilidad() != null)
                ? usuario.getSensibilidad()
                : Constantes.SENS_NORMAL;

        Clima climaEfectivo = usarClima ? clima : null;
        Evento eventoPrincipal = usarAgenda ? seleccionarEventoPrincipal(eventos, fechaReferenciaMillis) : null;
        String temporadaActual = temporadaDe(fechaReferenciaMillis);
        PreferenciasContexto prefCtx = PreferenciasContexto.desde(preferencias, usarAprendizaje);

        RegistroDescartes descartes = new RegistroDescartes();

        // Determinar política de capa (abrigo) según ReglasClima y prendaFija
        String rolFijo = null;
        boolean fijaEsVestido = false;
        if (prendaFija != null) {
            String catFija = normalizarClave(prendaFija.getCategoria());
            rolFijo = rolDeCategoria(catFija);
            if (rolFijo == null) {
                return new ArrayList<>();
            }
            fijaEsVestido = Constantes.CAT_VESTIDO.equals(catFija);
        }

        boolean capaObligatoria = false;
        boolean sinCapa = false;
        if (Constantes.ROL_CAPA.equals(rolFijo)) {
            capaObligatoria = true;
        } else if (climaEfectivo != null) {
            capaObligatoria = ReglasClima.capaObligatoria(
                    climaEfectivo.getTemperatura(), sensibilidad, climaEfectivo.getProbLluvia());
            String rango = ReglasClima.rango(climaEfectivo.getTemperatura(), sensibilidad);
            sinCapa = ReglasClima.RANGO_CALOR.equals(rango) && !capaObligatoria;
        }

        // 1) Filtros duros por rol (con respaldo progresivo si algún rol obligatorio queda vacío)
        List<Prenda> superiores = new ArrayList<>();
        List<Prenda> inferiores = new ArrayList<>();
        List<Prenda> vestidos = new ArrayList<>();
        List<Prenda> abrigos = new ArrayList<>();
        List<Prenda> calzados = new ArrayList<>();
        List<Prenda> accesorios = new ArrayList<>();

        filtrarYClasificar(prendas, climaEfectivo, sensibilidad, temporadaActual,
                eventoPrincipal, prefCtx, descartes, false, false,
                superiores, inferiores, vestidos, abrigos, calzados, accesorios);
        aplicarPrendaFija(prendaFija, superiores, inferiores, vestidos, abrigos, calzados, accesorios);

        boolean filtrosFlexibilizados = false;
        if (!tieneEstructuraValida(superiores, inferiores, vestidos, abrigos, calzados, capaObligatoria)) {
            superiores = new ArrayList<>();
            inferiores = new ArrayList<>();
            vestidos = new ArrayList<>();
            abrigos = new ArrayList<>();
            calzados = new ArrayList<>();
            accesorios = new ArrayList<>();
            filtrarYClasificar(prendas, climaEfectivo, sensibilidad, temporadaActual,
                    eventoPrincipal, prefCtx, new RegistroDescartes(), true, false,
                    superiores, inferiores, vestidos, abrigos, calzados, accesorios);
            aplicarPrendaFija(prendaFija, superiores, inferiores, vestidos, abrigos, calzados, accesorios);
            filtrosFlexibilizados = true;
        }

        if (!tieneEstructuraValida(superiores, inferiores, vestidos, abrigos, calzados, capaObligatoria)) {
            superiores = new ArrayList<>();
            inferiores = new ArrayList<>();
            vestidos = new ArrayList<>();
            abrigos = new ArrayList<>();
            calzados = new ArrayList<>();
            accesorios = new ArrayList<>();
            filtrarYClasificar(prendas, climaEfectivo, sensibilidad, temporadaActual,
                    eventoPrincipal, prefCtx, new RegistroDescartes(), true, true,
                    superiores, inferiores, vestidos, abrigos, calzados, accesorios);
            aplicarPrendaFija(prendaFija, superiores, inferiores, vestidos, abrigos, calzados, accesorios);
            if (capaObligatoria && abrigos.isEmpty() && !Constantes.ROL_CAPA.equals(rolFijo)) {
                capaObligatoria = false;
            }
            filtrosFlexibilizados = true;
        }

        if (calzados.isEmpty() || (capaObligatoria && abrigos.isEmpty())) {
            return new ArrayList<>();
        }

        // Acotar listas grandes manteniendo variedad y preferencia de menor uso
        superiores = limitarCandidatas(superiores, LIMITE_CANDIDATAS_ROL);
        inferiores = limitarCandidatas(inferiores, LIMITE_CANDIDATAS_ROL);
        vestidos = limitarCandidatas(vestidos, LIMITE_CANDIDATAS_ROL);
        abrigos = limitarCandidatas(abrigos, 8);
        calzados = limitarCandidatas(calzados, 10);
        accesorios = limitarCandidatas(accesorios, 5);

        List<Prenda> opcionesCapa = construirOpcionesCapa(abrigos, capaObligatoria, sinCapa);
        List<Prenda> opcionesAccesorio = construirOpcionesAccesorio(accesorios, Constantes.ROL_ACCESORIO.equals(rolFijo));

        // 2) Armar combinaciones válidas y evaluarlas con la fórmula de la sección 10
        List<OutfitPuntuado> candidatos = new ArrayList<>();

        // Estructura A: SUPERIOR + INFERIOR + CALZADO (+ CAPA + ACCESORIO)
        if (!superiores.isEmpty() && !inferiores.isEmpty()) {
            for (Prenda sup : superiores) {
                for (Prenda inf : inferiores) {
                    for (Prenda cal : calzados) {
                        for (Prenda capa : opcionesCapa) {
                            Prenda acc = elegirMejorAccesorio(opcionesAccesorio,
                                    Arrays.asList(sup, inf, cal, capa), prefCtx);
                            List<PiezaOutfit> piezas = armarPiezas(sup, capa, inf, cal, acc);
                            double score = puntuarOutfit(piezas, climaEfectivo, sensibilidad,
                                    temporadaActual, eventoPrincipal, prefCtx);
                            candidatos.add(new OutfitPuntuado(piezas, score, sup.getId()));
                        }
                    }
                }
            }
        }

        // Estructura B: VESTIDO + CALZADO (+ CAPA + ACCESORIO)
        if (!vestidos.isEmpty()) {
            for (Prenda vest : vestidos) {
                for (Prenda cal : calzados) {
                    for (Prenda capa : opcionesCapa) {
                        Prenda acc = elegirMejorAccesorio(opcionesAccesorio,
                                Arrays.asList(vest, cal, capa), prefCtx);
                        List<PiezaOutfit> piezas = armarPiezas(vest, capa, null, cal, acc);
                        double score = puntuarOutfit(piezas, climaEfectivo, sensibilidad,
                                temporadaActual, eventoPrincipal, prefCtx);
                        candidatos.add(new OutfitPuntuado(piezas, score, vest.getId()));
                    }
                }
            }
        }

        if (candidatos.isEmpty()) {
            return new ArrayList<>();
        }

        candidatos.sort((a, b) -> {
            int cmp = Double.compare(b.puntuacion, a.puntuacion);
            if (cmp != 0) return cmp;
            int cmpFecha = Long.compare(b.maxFechaRegistro, a.maxFechaRegistro);
            if (cmpFecha != 0) return cmpFecha;
            int cmpId = Long.compare(b.maxPrendaId, a.maxPrendaId);
            if (cmpId != 0) return cmpId;
            return Long.compare(b.superiorId, a.superiorId);
        });

        // 3) Seleccionar los 3 mejores sin repetir la misma prenda superior
        //    (salvo que la prenda fija sea precisamente el rol SUPERIOR/VESTIDO)
        boolean permitirRepetirSuperior = Constantes.ROL_SUPERIOR.equals(rolFijo) || fijaEsVestido;
        List<Outfit> resultado = new ArrayList<>();
        Set<Long> superioresUsadas = new HashSet<>();
        Set<String> firmasUsadas = new HashSet<>();

        for (OutfitPuntuado cand : candidatos) {
            if (resultado.size() >= MAX_OUTFITS_CARRUSEL) {
                break;
            }
            if (!permitirRepetirSuperior && cand.superiorId > 0
                    && !superioresUsadas.add(cand.superiorId)) {
                continue;
            }
            String firma = firmaDePiezas(cand.piezas);
            if (!firmasUsadas.add(firma)) {
                continue;
            }

            Outfit outfit = construirOutfit(
                    cand,
                    usuario,
                    climaEfectivo,
                    sensibilidad,
                    temporadaActual,
                    eventoPrincipal,
                    descartes,
                    filtrosFlexibilizados,
                    fechaReferenciaMillis,
                    resultado.size() + 1);
            resultado.add(outfit);
        }

        return resultado;
    }

    /**
     * Indica si una prenda individual cumple todos los filtros duros del contexto actual
     * (disponibilidad, clima/lluvia, temporada, evento principal y reglas EVITAR).
     */
    public boolean esCompatibleConContexto(Prenda prenda, Clima clima, List<Evento> eventos,
                                           List<Preferencia> preferencias, Usuario usuario) {
        return esCompatibleConContexto(prenda, clima, eventos, preferencias, usuario,
                System.currentTimeMillis());
    }

    /** Sobrecarga con fecha de referencia explícita para pruebas deterministas de temporada. */
    public boolean esCompatibleConContexto(Prenda prenda, Clima clima, List<Evento> eventos,
                                           List<Preferencia> preferencias, Usuario usuario,
                                           long fechaReferenciaMillis) {
        if (prenda == null) {
            return false;
        }
        boolean usarClima = usuario == null || usuario.isUsarClima();
        boolean usarAgenda = usuario == null || usuario.isUsarAgenda();
        boolean usarAprendizaje = usuario == null || usuario.isAprender();
        String sensibilidad = (usuario != null && usuario.getSensibilidad() != null)
                ? usuario.getSensibilidad()
                : Constantes.SENS_NORMAL;

        Clima climaEfectivo = usarClima ? clima : null;
        Evento eventoPrincipal = usarAgenda ? seleccionarEventoPrincipal(eventos, fechaReferenciaMillis) : null;
        String temporadaActual = temporadaDe(fechaReferenciaMillis);
        PreferenciasContexto prefCtx = PreferenciasContexto.desde(preferencias, usarAprendizaje);

        return pasaFiltrosDuros(prenda, climaEfectivo, sensibilidad, temporadaActual,
                eventoPrincipal, prefCtx, new RegistroDescartes());
    }

    // =====================================================================
    // 2. Sustitución de una pieza (alternativas)
    // =====================================================================

    /**
     * Reaplica los filtros duros únicamente para {@code rol} manteniendo fijas las demás
     * piezas del {@code outfit}, excluye la prenda actual de ese rol y filtra/ordena
     * según {@code criterio} ({@code MISMO_ESTILO}, {@code MAS_FRESCO}, {@code MAS_ABRIGADO},
     * {@code NEUTROS}, {@code MAS_FORMAL}, {@code MAS_CASUAL}, {@code OTRO_COLOR}).
     * Nunca devuelve {@code null}.
     */
    public List<Prenda> alternativas(Outfit outfit, String rol, String criterio,
                                     List<Prenda> prendas, Clima clima, Evento evento) {
        return alternativas(outfit, rol, criterio, prendas, clima, evento, null, null,
                System.currentTimeMillis());
    }

    /**
     * Sobrecarga de {@link #alternativas(Outfit, String, String, List, Clima, Evento)} que
     * también considera las preferencias del usuario (p. ej. reglas EVITAR) y su sensibilidad térmica.
     */
    public List<Prenda> alternativas(Outfit outfit, String rol, String criterio,
                                     List<Prenda> prendas, Clima clima, Evento evento,
                                     List<Preferencia> preferencias, Usuario usuario) {
        return alternativas(outfit, rol, criterio, prendas, clima, evento, preferencias, usuario,
                System.currentTimeMillis());
    }

    /**
     * Sobrecarga con fecha de referencia explícita para pruebas deterministas de temporada.
     */
    public List<Prenda> alternativas(Outfit outfit, String rol, String criterio,
                                     List<Prenda> prendas, Clima clima, Evento evento,
                                     List<Preferencia> preferencias, Usuario usuario,
                                     long fechaReferenciaMillis) {
        if (outfit == null || rol == null || rol.trim().isEmpty()
                || prendas == null || prendas.isEmpty()) {
            return new ArrayList<>();
        }

        String rolNorm = normalizarClave(rol);
        String criterioNorm = normalizarClave(criterio);
        String sensibilidad = (usuario != null && usuario.getSensibilidad() != null)
                ? usuario.getSensibilidad()
                : Constantes.SENS_NORMAL;
        boolean usarClima = usuario == null || usuario.isUsarClima();
        Clima climaEfectivo = usarClima ? clima : null;
        Evento eventoActivo = esEventoVigente(evento, fechaReferenciaMillis) ? evento : null;
        String temporadaActual = temporadaDe(fechaReferenciaMillis);
        PreferenciasContexto prefCtx = PreferenciasContexto.desde(
                preferencias, usuario == null || usuario.isAprender());

        Map<Long, Prenda> mapaPrendas = new HashMap<>();
        for (Prenda p : prendas) {
            if (p != null && p.getId() > 0) {
                mapaPrendas.put(p.getId(), p);
            }
        }

        PiezaOutfit piezaActual = outfit.getPieza(rolNorm);
        Prenda prendaActual = resolverPrenda(piezaActual, mapaPrendas);
        long idActual = (piezaActual != null) ? piezaActual.getPrendaId()
                : (prendaActual != null ? prendaActual.getId() : -1);

        List<Prenda> piezasFijas = new ArrayList<>();
        Set<Long> idsFijos = new HashSet<>();
        if (outfit.getPiezas() != null) {
            for (PiezaOutfit pieza : outfit.getPiezas()) {
                if (pieza == null) continue;
                if (rolNorm.equals(normalizarClave(pieza.getRol()))) continue;
                if (pieza.getPrendaId() > 0) {
                    idsFijos.add(pieza.getPrendaId());
                }
                Prenda fija = resolverPrenda(pieza, mapaPrendas);
                if (fija != null) {
                    piezasFijas.add(fija);
                }
            }
        }

        boolean tieneInferior = outfit.getPieza(Constantes.ROL_INFERIOR) != null;
        boolean actualEsVestido = prendaActual != null
                && Constantes.CAT_VESTIDO.equals(normalizarClave(prendaActual.getCategoria()));

        List<CandidataPuntuada> filtradas = new ArrayList<>();
        RegistroDescartes sinUso = new RegistroDescartes();

        for (Prenda cand : prendas) {
            if (cand == null) continue;
            if (prendaActual != null && esMismaPrenda(prendaActual, cand)) continue;
            if (idActual > 0 && cand.getId() == idActual) continue;
            if (cand.getId() > 0 && idsFijos.contains(cand.getId())) continue;

            if (!categoriaEncajaEnRol(cand.getCategoria(), rolNorm, tieneInferior, actualEsVestido)) {
                continue;
            }
            if (!pasaFiltrosDuros(cand, climaEfectivo, sensibilidad, temporadaActual,
                    eventoActivo, prefCtx, sinUso)) {
                continue;
            }
            if (!cumpleCriterio(cand, prendaActual, criterioNorm)) {
                continue;
            }

            double afinidad = calcularAfinidadConFijas(cand, piezasFijas);
            double bonoCriterio = puntajeCriterio(cand, prendaActual, criterioNorm);
            double puntajeTotal = 0.65 * afinidad + 0.35 * bonoCriterio;
            filtradas.add(new CandidataPuntuada(cand, puntajeTotal));
        }

        filtradas.sort((a, b) -> {
            int cmp = Double.compare(b.afinidad, a.afinidad);
            if (cmp != 0) return cmp;
            int cmpFav = Boolean.compare(b.prenda.isFavorita(), a.prenda.isFavorita());
            if (cmpFav != 0) return cmpFav;
            int cmpUso = Integer.compare(a.prenda.getVecesUsada(), b.prenda.getVecesUsada());
            if (cmpUso != 0) return cmpUso;
            return Long.compare(a.prenda.getId(), b.prenda.getId());
        });

        List<Prenda> resultado = new ArrayList<>(filtradas.size());
        for (CandidataPuntuada item : filtradas) {
            resultado.add(item.prenda);
        }
        return resultado;
    }

    // =====================================================================
    // 3. Contrato con Módulo 2: combinablesCon (intacto)
    // =====================================================================

    /**
     * Contrato (lo usa 2). Devuelve las prendas disponibles de {@code prendas} con
     * categoría complementaria a {@code base}, ordenadas de mayor a menor afinidad
     * (armonía de color, compatibilidad de temporada y ocasión).
     * Nunca devuelve {@code null}; devuelve lista vacía si no hay coincidencias.
     */
    public List<Prenda> combinablesCon(Prenda base, List<Prenda> prendas) {
        if (base == null || prendas == null || prendas.isEmpty()) {
            return new ArrayList<>();
        }
        String categoriaBase = normalizarClave(base.getCategoria());
        if (categoriaBase.isEmpty()) {
            return new ArrayList<>();
        }

        List<CandidataPuntuada> puntuadas = new ArrayList<>();
        for (Prenda candidata : prendas) {
            if (candidata == null) {
                continue;
            }
            if (esMismaPrenda(base, candidata)) {
                continue;
            }
            if (!candidata.isDisponible()) {
                continue;
            }
            if (!sonCategoriasComplementarias(categoriaBase, candidata.getCategoria())) {
                continue;
            }
            double afinidad = calcularAfinidad(base, candidata);
            puntuadas.add(new CandidataPuntuada(candidata, afinidad));
        }

        puntuadas.sort((a, b) -> {
            int cmpAfinidad = Double.compare(b.afinidad, a.afinidad);
            if (cmpAfinidad != 0) {
                return cmpAfinidad;
            }
            int cmpFavorita = Boolean.compare(b.prenda.isFavorita(), a.prenda.isFavorita());
            if (cmpFavorita != 0) {
                return cmpFavorita;
            }
            int cmpUso = Integer.compare(a.prenda.getVecesUsada(), b.prenda.getVecesUsada());
            if (cmpUso != 0) {
                return cmpUso;
            }
            return Long.compare(a.prenda.getId(), b.prenda.getId());
        });

        List<Prenda> resultado = new ArrayList<>(puntuadas.size());
        for (CandidataPuntuada item : puntuadas) {
            resultado.add(item.prenda);
        }
        return resultado;
    }

    /**
     * Calcula la afinidad global entre dos prendas en el rango {@code [0.0, 1.0]},
     * combinando armonía de color, compatibilidad de temporada y compatibilidad de ocasión.
     */
    public double calcularAfinidad(Prenda base, Prenda candidata) {
        if (base == null || candidata == null) {
            return 0.0;
        }
        double color = armoniaColor(base.getColor(), candidata.getColor());
        double temporada = compatibilidadTemporada(base, candidata);
        double ocasion = compatibilidadOcasion(base, candidata);
        return PESO_AFINIDAD_COLOR * color
                + PESO_AFINIDAD_TEMPORADA * temporada
                + PESO_AFINIDAD_OCASION * ocasion;
    }

    /**
     * Indica si dos categorías pueden formar parte del mismo outfit
     * ({@code SUPERIOR + INFERIOR + CALZADO} o {@code VESTIDO + CALZADO},
     * más {@code ABRIGO} y {@code ACCESORIO} opcionales).
     */
    public boolean sonCategoriasComplementarias(String catBase, String catCandidata) {
        String a = normalizarClave(catBase);
        String b = normalizarClave(catCandidata);
        if (a.isEmpty() || b.isEmpty() || a.equals(b)) {
            return false;
        }
        if (Constantes.CAT_VESTIDO.equals(a)) {
            return Constantes.CAT_ABRIGO.equals(b)
                    || Constantes.CAT_CALZADO.equals(b)
                    || Constantes.CAT_ACCESORIO.equals(b);
        }
        if (Constantes.CAT_VESTIDO.equals(b)) {
            return Constantes.CAT_ABRIGO.equals(a)
                    || Constantes.CAT_CALZADO.equals(a)
                    || Constantes.CAT_ACCESORIO.equals(a);
        }
        return esCategoriaValida(a) && esCategoriaValida(b);
    }

    /**
     * Evalúa la armonía de color entre dos prendas en {@code [0.0, 1.0]}.
     * Neutros combinan con cualquier color; dos colores fuertes distintos reciben menor puntuación.
     */
    public double armoniaColor(String colorA, String colorB) {
        String a = normalizarTexto(colorA);
        String b = normalizarTexto(colorB);
        if (a.isEmpty() || b.isEmpty()) {
            return 0.5;
        }
        boolean neutroA = esColorNeutro(a);
        boolean neutroB = esColorNeutro(b);

        if (neutroA && neutroB) {
            return a.equals(b) ? 0.95 : 1.0;
        }
        if (neutroA || neutroB) {
            return 0.92;
        }
        if (a.equals(b)) {
            return 0.75;
        }
        if (PARES_ARMONICOS.contains(parOrdenado(a, b))) {
            return 0.75;
        }
        return 0.25;
    }

    /** Evalúa la compatibilidad de temporadas entre dos prendas en {@code [0.0, 1.0]}. */
    public double compatibilidadTemporada(Prenda a, Prenda b) {
        Set<String> tempA = normalizarConjunto(a.getTemporadasLista());
        Set<String> tempB = normalizarConjunto(b.getTemporadasLista());
        if (tempA.isEmpty() || tempB.isEmpty()) {
            return 0.6;
        }
        if (tempA.contains(TEMPORADA_TODO_EL_ANO) || tempB.contains(TEMPORADA_TODO_EL_ANO)) {
            return 1.0;
        }
        int comunes = contarInterseccion(tempA, tempB);
        if (comunes == 0) {
            return 0.0;
        }
        int minTam = Math.min(tempA.size(), tempB.size());
        return 0.75 + 0.25 * ((double) comunes / minTam);
    }

    /** Evalúa la compatibilidad de ocasiones entre dos prendas en {@code [0.0, 1.0]}. */
    public double compatibilidadOcasion(Prenda a, Prenda b) {
        Set<String> ocA = normalizarConjunto(a.getOcasionesLista());
        Set<String> ocB = normalizarConjunto(b.getOcasionesLista());
        if (ocA.isEmpty() || ocB.isEmpty()) {
            return 0.6;
        }
        int comunes = contarInterseccion(ocA, ocB);
        if (comunes > 0) {
            int minTam = Math.min(ocA.size(), ocB.size());
            return 0.75 + 0.25 * ((double) comunes / minTam);
        }

        int minDistancia = Integer.MAX_VALUE;
        for (String oa : ocA) {
            Integer na = NIVEL_FORMALIDAD.get(oa);
            if (na == null) continue;
            for (String ob : ocB) {
                Integer nb = NIVEL_FORMALIDAD.get(ob);
                if (nb == null) continue;
                int dist = Math.abs(na - nb);
                if (dist < minDistancia) {
                    minDistancia = dist;
                }
            }
        }
        if (minDistancia == 0) {
            return 0.85;
        }
        if (minDistancia == 1) {
            return 0.45;
        }
        return 0.10;
    }

    // =====================================================================
    // Filtros duros (sección 10.1)
    // =====================================================================

    private boolean pasaFiltrosDuros(Prenda p, Clima clima, String sensibilidad,
                                     String temporadaActual, Evento eventoPrincipal,
                                     PreferenciasContexto prefCtx, RegistroDescartes descartes) {
        return pasaFiltrosDuros(p, clima, sensibilidad, temporadaActual,
                eventoPrincipal, prefCtx, descartes, false, false);
    }

    private boolean pasaFiltrosDuros(Prenda p, Clima clima, String sensibilidad,
                                     String temporadaActual, Evento eventoPrincipal,
                                     PreferenciasContexto prefCtx, RegistroDescartes descartes,
                                     boolean relajarAbrigoYTemporada, boolean relajarOcasion) {
        // 1. Disponibilidad (nunca se relaja)
        if (!p.isDisponible()) {
            descartes.registrarNoDisponible(p);
            return false;
        }

        String cat = normalizarClave(p.getCategoria());
        if (!esCategoriaValida(cat)) {
            return false;
        }

        // 2 y 3. Temperatura y lluvia (solo si hay clima)
        if (clima != null) {
            String rango = ReglasClima.rango(clima.getTemperatura(), sensibilidad);
            boolean llueve = ReglasClima.hayLluvia(clima.getProbLluvia());
            int abrigoMin = ReglasClima.abrigoMinimo(clima.getTemperatura(), sensibilidad);
            int abrigoMax = ReglasClima.abrigoMaximo(clima.getTemperatura(), sensibilidad);
            if (relajarAbrigoYTemporada) {
                abrigoMin = Math.max(1, abrigoMin - 1);
                abrigoMax = Math.min(3, abrigoMax + 1);
            }

            // Lluvia >= 50%: calzado y capa deben ser apta_lluvia
            if (!relajarOcasion && llueve
                    && (Constantes.CAT_CALZADO.equals(cat) || Constantes.CAT_ABRIGO.equals(cat))
                    && !p.isAptaLluvia()) {
                descartes.registrarLluvia(p);
                return false;
            }

            // En calor (>22 °C) sin lluvia no se usan abrigos
            if (ReglasClima.RANGO_CALOR.equals(rango) && !llueve && Constantes.CAT_ABRIGO.equals(cat)) {
                descartes.registrarTemperatura(p);
                return false;
            }

            // Nivel de abrigo según rango térmico (accesorios opcionales no se bloquean por abrigoMin;
            // impermeable bajo calor+lluvia tampoco se bloquea por abrigoMax)
            boolean esImpermeableEnCalor = ReglasClima.RANGO_CALOR.equals(rango)
                    && llueve && Constantes.CAT_ABRIGO.equals(cat) && p.isAptaLluvia();
            boolean aplicaAbrigoMin = !Constantes.CAT_ACCESORIO.equals(cat);

            if (!esImpermeableEnCalor) {
                if ((aplicaAbrigoMin && p.getNivelAbrigo() < abrigoMin)
                        || p.getNivelAbrigo() > abrigoMax) {
                    descartes.registrarTemperatura(p);
                    return false;
                }
            }
        }

        // 4. Temporada compatible con la fecha actual, el clima real o TODO_EL_AÑO
        if (!relajarAbrigoYTemporada && !esCompatibleConTemporada(p, temporadaActual, clima, sensibilidad)) {
            descartes.registrarTemporada(p);
            return false;
        }

        // 5. Ocasión compatible con el evento principal del día
        if (!relajarOcasion && eventoPrincipal != null
                && !esCompatibleConEvento(p, eventoPrincipal.getCodigo())) {
            descartes.registrarOcasion(p);
            return false;
        }

        // 6. Reglas de descarte (EVITAR — nunca se relajan)
        String reglaViolada = prefCtx.reglaEvitarViolada(p);
        if (reglaViolada != null) {
            descartes.registrarEvitar(p, reglaViolada);
            return false;
        }

        return true;
    }

    private void filtrarYClasificar(List<Prenda> prendas, Clima clima, String sensibilidad,
                                    String temporadaActual, Evento eventoPrincipal,
                                    PreferenciasContexto prefCtx, RegistroDescartes descartes,
                                    boolean relajarAbrigoYTemporada, boolean relajarOcasion,
                                    List<Prenda> superiores, List<Prenda> inferiores,
                                    List<Prenda> vestidos, List<Prenda> abrigos,
                                    List<Prenda> calzados, List<Prenda> accesorios) {
        for (Prenda p : prendas) {
            if (p == null) continue;
            if (!pasaFiltrosDuros(p, clima, sensibilidad, temporadaActual, eventoPrincipal,
                    prefCtx, descartes, relajarAbrigoYTemporada, relajarOcasion)) {
                continue;
            }
            clasificarPorCategoria(p, superiores, inferiores, vestidos, abrigos, calzados, accesorios);
        }
    }

    private static void aplicarPrendaFija(Prenda prendaFija,
                                          List<Prenda> superiores, List<Prenda> inferiores,
                                          List<Prenda> vestidos, List<Prenda> abrigos,
                                          List<Prenda> calzados, List<Prenda> accesorios) {
        if (prendaFija == null) return;
        String catFija = normalizarClave(prendaFija.getCategoria());
        if (Constantes.CAT_VESTIDO.equals(catFija)) {
            vestidos.clear();
            vestidos.add(prendaFija);
            superiores.clear();
            inferiores.clear();
        } else if (Constantes.CAT_SUPERIOR.equals(catFija)) {
            superiores.clear();
            superiores.add(prendaFija);
            vestidos.clear();
        } else if (Constantes.CAT_INFERIOR.equals(catFija)) {
            inferiores.clear();
            inferiores.add(prendaFija);
            vestidos.clear();
        } else if (Constantes.CAT_ABRIGO.equals(catFija)) {
            abrigos.clear();
            abrigos.add(prendaFija);
        } else if (Constantes.CAT_CALZADO.equals(catFija)) {
            calzados.clear();
            calzados.add(prendaFija);
        } else if (Constantes.CAT_ACCESORIO.equals(catFija)) {
            accesorios.clear();
            accesorios.add(prendaFija);
        }
    }

    private static boolean tieneEstructuraValida(List<Prenda> superiores, List<Prenda> inferiores,
                                                 List<Prenda> vestidos, List<Prenda> abrigos,
                                                 List<Prenda> calzados, boolean capaObligatoria) {
        if (calzados.isEmpty()) {
            return false;
        }
        if (capaObligatoria && abrigos.isEmpty()) {
            return false;
        }
        return (!superiores.isEmpty() && !inferiores.isEmpty()) || !vestidos.isEmpty();
    }

    private boolean esCompatibleConTemporada(Prenda p, String temporadaActual,
                                             Clima clima, String sensibilidad) {
        Set<String> temps = normalizarConjunto(p.getTemporadasLista());
        if (temps.isEmpty() || temps.contains(TEMPORADA_TODO_EL_ANO)
                || temps.contains(temporadaActual)) {
            return true;
        }
        if (clima == null) {
            return false;
        }
        String rango = ReglasClima.rango(clima.getTemperatura(), sensibilidad);
        if (ReglasClima.RANGO_CALOR.equals(rango)) {
            return temps.contains(TEMPORADA_PRIMAVERA) || temps.contains(TEMPORADA_VERANO);
        }
        if (ReglasClima.RANGO_FRIO.equals(rango)) {
            return temps.contains(TEMPORADA_OTONO) || temps.contains(TEMPORADA_INVIERNO);
        }
        return temps.contains(TEMPORADA_PRIMAVERA) || temps.contains(TEMPORADA_OTONO);
    }

    private boolean esCompatibleConEvento(Prenda p, String codigoEvento) {
        String codigo = normalizarClave(codigoEvento);
        if (codigo.isEmpty()) {
            return true;
        }
        Set<String> ocasiones = normalizarConjunto(p.getOcasionesLista());
        if (ocasiones.isEmpty()) {
            return true;
        }
        if (Constantes.CODIGO_FORMAL.equals(codigo)) {
            return ocasiones.contains(Constantes.CODIGO_FORMAL)
                    || ocasiones.contains(Constantes.CODIGO_FIESTA);
        }
        if (Constantes.CODIGO_FIESTA.equals(codigo)) {
            return ocasiones.contains(Constantes.CODIGO_FIESTA)
                    || ocasiones.contains(Constantes.CODIGO_FORMAL)
                    || ocasiones.contains(Constantes.CODIGO_SMART);
        }
        if (Constantes.CODIGO_SMART.equals(codigo)) {
            return ocasiones.contains(Constantes.CODIGO_SMART)
                    || ocasiones.contains("TRABAJO")
                    || ocasiones.contains(Constantes.CODIGO_FORMAL);
        }
        if (Constantes.CODIGO_CASUAL.equals(codigo)) {
            return ocasiones.contains(Constantes.CODIGO_CASUAL)
                    || ocasiones.contains(Constantes.CODIGO_SMART)
                    || ocasiones.contains("TRABAJO");
        }
        if (Constantes.CODIGO_DEPORTE.equals(codigo)) {
            return ocasiones.contains(Constantes.CODIGO_DEPORTE)
                    || ocasiones.contains(Constantes.CODIGO_CASUAL);
        }
        return ocasiones.contains(codigo);
    }

    // =====================================================================
    // Puntuación del outfit (sección 10.2)
    // =====================================================================

    private double puntuarOutfit(List<PiezaOutfit> piezas, Clima clima, String sensibilidad,
                                 String temporadaActual, Evento eventoPrincipal,
                                 PreferenciasContexto prefCtx) {
        List<Prenda> prendas = extraerPrendas(piezas);
        double color = evaluarArmoniaOutfit(prendas);
        double ajusteClima = evaluarAjusteClima(piezas, prendas, clima, sensibilidad,
                temporadaActual, eventoPrincipal);
        double ajusteEvento = evaluarAjusteEvento(prendas, eventoPrincipal, clima);
        double prefs = evaluarPreferencias(prendas, prefCtx);
        double rotacion = evaluarRotacion(prendas);

        double total = PESO_OUTFIT_COLOR * color
                + PESO_OUTFIT_CLIMA * ajusteClima
                + PESO_OUTFIT_EVENTO * ajusteEvento
                + PESO_OUTFIT_PREFERENCIAS * prefs
                + PESO_OUTFIT_ROTACION * rotacion;

        return Math.round(limitar01(total) * 1000.0) / 10.0; // porcentaje 0.0..100.0
    }

    private double evaluarArmoniaOutfit(List<Prenda> prendas) {
        if (prendas.size() < 2) {
            return 1.0;
        }
        double suma = 0.0;
        int pares = 0;
        Set<String> coloresFuertes = new HashSet<>();

        for (int i = 0; i < prendas.size(); i++) {
            String ci = normalizarTexto(prendas.get(i).getColor());
            if (!ci.isEmpty() && !esColorNeutro(ci)) {
                coloresFuertes.add(ci);
            }
            for (int j = i + 1; j < prendas.size(); j++) {
                suma += armoniaColor(prendas.get(i).getColor(), prendas.get(j).getColor());
                pares++;
            }
        }

        double promedio = pares > 0 ? suma / pares : 1.0;
        // Máximo un color fuerte por outfit (sección 10.2)
        if (coloresFuertes.size() > 1) {
            promedio -= 0.15 * (coloresFuertes.size() - 1);
        }
        return limitar01(promedio);
    }

    private double evaluarAjusteClima(List<PiezaOutfit> piezas, List<Prenda> prendas,
                                      Clima clima, String sensibilidad,
                                      String temporadaActual, Evento eventoPrincipal) {
        if (clima == null) {
            // Sin clima: valorar qué tan bien encajan con la temporada actual
            double suma = 0.0;
            for (Prenda p : prendas) {
                Set<String> temps = normalizarConjunto(p.getTemporadasLista());
                if (temps.contains(temporadaActual)) {
                    suma += 1.0;
                } else if (temps.contains(TEMPORADA_TODO_EL_ANO) || temps.isEmpty()) {
                    suma += 0.8;
                } else {
                    suma += 0.4;
                }
            }
            return prendas.isEmpty() ? 0.5 : limitar01(suma / prendas.size());
        }

        double tempPercibida = ReglasClima.temperaturaPercibida(clima.getTemperatura(), sensibilidad);
        String rango = ReglasClima.rango(clima.getTemperatura(), sensibilidad);
        boolean llueve = ReglasClima.hayLluvia(clima.getProbLluvia());
        boolean tieneCapa = tieneRol(piezas, Constantes.ROL_CAPA);

        double promedioAbrigo = 0.0;
        int cont = 0;
        int aptasLluvia = 0;
        for (Prenda p : prendas) {
            if (!Constantes.CAT_ACCESORIO.equals(normalizarClave(p.getCategoria()))) {
                promedioAbrigo += p.getNivelAbrigo();
                cont++;
            }
            if (p.isAptaLluvia()) {
                aptasLluvia++;
            }
        }
        if (cont > 0) {
            promedioAbrigo /= cont;
        }

        double score;
        if (ReglasClima.RANGO_FRIO.equals(rango)) {
            score = tieneCapa ? 0.80 : 0.30;
            score += Math.min(0.20, Math.max(0.0, (promedioAbrigo - 1.5) * 0.15));
        } else if (ReglasClima.RANGO_CALOR.equals(rango)) {
            score = (!tieneCapa || llueve) ? 0.85 : 0.50;
            if (promedioAbrigo <= 1.2) {
                score += 0.15;
            }
        } else {
            // TEMPLADO (15..22 °C)
            if (tempPercibida < TEMP_CAPA_SUGERIDA) {
                score = tieneCapa ? 0.95 : 0.72;
            } else {
                score = (promedioAbrigo <= 2.0) ? 0.92 : 0.75;
                if (tieneCapa) {
                    // Capa ligera en templado sigue siendo cómoda
                    PiezaOutfit capa = buscarRol(piezas, Constantes.ROL_CAPA);
                    if (capa != null && capa.getPrenda() != null && capa.getPrenda().getNivelAbrigo() <= 2) {
                        score = Math.min(1.0, score + 0.05);
                    }
                }
            }
        }

        if (llueve) {
            boolean aireLibre = eventoPrincipal != null && eventoPrincipal.isAireLibre();
            double proporcionLluvia = prendas.isEmpty() ? 0.0 : (double) aptasLluvia / prendas.size();
            score = Math.min(1.0, score + (aireLibre ? 0.15 : 0.08) * proporcionLluvia);
        }

        return limitar01(score);
    }

    private double evaluarAjusteEvento(List<Prenda> prendas, Evento eventoPrincipal, Clima clima) {
        if (prendas.isEmpty()) {
            return 0.5;
        }
        if (eventoPrincipal == null) {
            // Sin evento: valorar cohesión de ocasiones entre las prendas del outfit
            if (prendas.size() < 2) return 0.8;
            double suma = 0.0;
            int pares = 0;
            for (int i = 0; i < prendas.size(); i++) {
                for (int j = i + 1; j < prendas.size(); j++) {
                    suma += compatibilidadOcasion(prendas.get(i), prendas.get(j));
                    pares++;
                }
            }
            return limitar01(0.5 + 0.5 * (pares > 0 ? suma / pares : 0.6));
        }

        String codigo = normalizarClave(eventoPrincipal.getCodigo());
        double suma = 0.0;
        for (Prenda p : prendas) {
            Set<String> ocasiones = normalizarConjunto(p.getOcasionesLista());
            if (ocasiones.isEmpty()) {
                suma += 0.65;
            } else if (ocasiones.contains(codigo)) {
                suma += 1.0;
            } else if (Constantes.CODIGO_SMART.equals(codigo) && ocasiones.contains("TRABAJO")) {
                suma += 0.95;
            } else {
                suma += 0.75;
            }
        }
        double score = suma / prendas.size();

        if (eventoPrincipal.isAireLibre() && clima != null
                && ReglasClima.hayLluvia(clima.getProbLluvia())) {
            int aptas = 0;
            for (Prenda p : prendas) {
                if (p.isAptaLluvia()) aptas++;
            }
            score = Math.min(1.0, score + 0.10 * ((double) aptas / prendas.size()));
        }
        return limitar01(score);
    }

    private double evaluarPreferencias(List<Prenda> prendas, PreferenciasContexto prefCtx) {
        if (prendas.isEmpty()) {
            return 0.5;
        }
        double score = 0.5;

        // Colores favoritos
        int hitsColor = 0;
        for (Prenda p : prendas) {
            String color = normalizarTexto(p.getColor());
            if (!color.isEmpty() && prefCtx.coloresFavoritos.contains(color)) {
                hitsColor++;
            }
        }
        score += Math.min(0.25, hitsColor * 0.10);

        // Estilos preferidos
        if (!prefCtx.estilos.isEmpty()) {
            int hitsEstilo = 0;
            for (Prenda p : prendas) {
                if (coincideAlgunEstilo(p, prefCtx.estilos)) {
                    hitsEstilo++;
                }
            }
            score += Math.min(0.15, hitsEstilo * 0.06);
        }

        // Preferencias aprendidas (MotorAprendizaje: "categoria:X", "color:X", "combo:idA-idB")
        if (prefCtx.usarAprendizaje && !prefCtx.pesosAprendidos.isEmpty()) {
            double ajusteAprendido = 0.0;
            for (Prenda p : prendas) {
                String kCat = "categoria:" + normalizarClave(p.getCategoria());
                Double wCat = prefCtx.pesosAprendidos.get(kCat);
                if (wCat != null) ajusteAprendido += wCat;

                String kCol = "color:" + normalizarTexto(p.getColor());
                Double wCol = prefCtx.pesosAprendidos.get(kCol);
                if (wCol != null) ajusteAprendido += wCol;
            }
            for (int i = 0; i < prendas.size(); i++) {
                long idA = prendas.get(i).getId();
                if (idA <= 0) continue;
                for (int j = i + 1; j < prendas.size(); j++) {
                    long idB = prendas.get(j).getId();
                    if (idB <= 0) continue;
                    String kCombo = "combo:" + Math.min(idA, idB) + "-" + Math.max(idA, idB);
                    Double wCombo = prefCtx.pesosAprendidos.get(kCombo);
                    if (wCombo != null) ajusteAprendido += wCombo;
                }
            }
            score += Math.max(-0.35, Math.min(0.35, ajusteAprendido));
        }

        return limitar01(score);
    }

    private double evaluarRotacion(List<Prenda> prendas) {
        if (prendas.isEmpty()) {
            return 0.5;
        }
        double suma = 0.0;
        for (Prenda p : prendas) {
            int usos = Math.max(0, p.getVecesUsada());
            suma += 1.0 / (1.0 + usos * 0.25);
        }
        return limitar01(suma / prendas.size());
    }

    // =====================================================================
    // Construcción del Outfit y su explicación (sección 10.3)
    // =====================================================================

    private Outfit construirOutfit(OutfitPuntuado cand, Usuario usuario, Clima clima,
                                   String sensibilidad, String temporadaActual,
                                   Evento eventoPrincipal, RegistroDescartes descartes,
                                   boolean filtrosFlexibilizados,
                                   long fechaMillis, int indice) {
        Outfit o = new Outfit();
        o.setUsuarioId(usuario != null ? usuario.getId() : 0);
        o.setNombre(generarNombreOutfit(eventoPrincipal, clima, sensibilidad, indice));
        o.setFecha(fechaMillis);
        o.setEstado(Constantes.OUTFIT_PROPUESTO);
        o.setOrigen(Constantes.ORIGEN_IA);
        o.setPuntuacion(cand.puntuacion);
        o.setRazon(generarRazon(eventoPrincipal, clima, sensibilidad, temporadaActual,
                descartes, filtrosFlexibilizados));
        o.setFavorito(false);
        o.setVersion(1);
        o.setClimaId(clima != null ? clima.getId() : 0);
        o.setEventoId(eventoPrincipal != null ? eventoPrincipal.getId() : 0);
        o.setPiezas(cand.piezas);
        return o;
    }

    private String generarNombreOutfit(Evento evento, Clima clima, String sensibilidad, int indice) {
        String base;
        if (evento != null && evento.getCodigo() != null) {
            String cod = normalizarClave(evento.getCodigo());
            if (Constantes.CODIGO_FORMAL.equals(cod)) {
                base = "Look formal";
            } else if (Constantes.CODIGO_SMART.equals(cod)) {
                base = "Look smart casual";
            } else if (Constantes.CODIGO_DEPORTE.equals(cod)) {
                base = "Look deportivo";
            } else if (Constantes.CODIGO_FIESTA.equals(cod)) {
                base = "Look de evento";
            } else {
                base = "Look casual";
            }
        } else if (clima != null) {
            if (ReglasClima.hayLluvia(clima.getProbLluvia())) {
                base = "Look para lluvia";
            } else {
                String rango = ReglasClima.rango(clima.getTemperatura(), sensibilidad);
                if (ReglasClima.RANGO_FRIO.equals(rango)) {
                    base = "Look abrigado";
                } else if (ReglasClima.RANGO_CALOR.equals(rango)) {
                    base = "Look fresco";
                } else {
                    base = "Look templado";
                }
            }
        } else {
            base = "Look de temporada";
        }
        return base + " #" + indice;
    }

    private String generarRazon(Evento evento, Clima clima, String sensibilidad,
                                String temporadaActual, RegistroDescartes descartes,
                                boolean filtrosFlexibilizados) {
        StringBuilder sb = new StringBuilder();

        if (evento != null) {
            String cod = evento.getCodigo() != null
                    ? evento.getCodigo().toLowerCase(Locale.ROOT)
                    : "casual";
            sb.append("Evento ").append(cod);
            if (evento.getTitulo() != null && !evento.getTitulo().trim().isEmpty()) {
                sb.append(" (").append(evento.getTitulo().trim()).append(")");
            }
            sb.append(" → prendas acordes al código de vestimenta.");
        }

        if (clima != null) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(ReglasClima.explicar(clima.getTemperatura(), clima.getProbLluvia(), sensibilidad))
                    .append('.');
        } else {
            if (sb.length() > 0) sb.append(' ');
            sb.append("Sin datos de clima → generado solo con la temporada actual (")
                    .append(nombreVisibleTemporada(temporadaActual))
                    .append(").");
        }

        if (filtrosFlexibilizados) {
            sb.append(" Se flexibilizó el filtro por disponibilidad en tu armario.");
        } else {
            String notaDescarte = descartes.resumen();
            if (!notaDescarte.isEmpty()) {
                sb.append(' ').append(notaDescarte);
            }
        }
        return sb.toString();
    }

    // =====================================================================
    // Helpers de criterios para alternativas(...)
    // =====================================================================

    private boolean categoriaEncajaEnRol(String categoria, String rol,
                                         boolean tieneInferior, boolean actualEsVestido) {
        String cat = normalizarClave(categoria);
        if (Constantes.ROL_SUPERIOR.equals(rol)) {
            if (actualEsVestido) {
                return Constantes.CAT_VESTIDO.equals(cat);
            }
            if (tieneInferior) {
                return Constantes.CAT_SUPERIOR.equals(cat);
            }
            return Constantes.CAT_SUPERIOR.equals(cat) || Constantes.CAT_VESTIDO.equals(cat);
        }
        if (Constantes.ROL_INFERIOR.equals(rol)) {
            return Constantes.CAT_INFERIOR.equals(cat);
        }
        if (Constantes.ROL_CAPA.equals(rol)) {
            return Constantes.CAT_ABRIGO.equals(cat);
        }
        if (Constantes.ROL_CALZADO.equals(rol)) {
            return Constantes.CAT_CALZADO.equals(cat);
        }
        if (Constantes.ROL_ACCESORIO.equals(rol)) {
            return Constantes.CAT_ACCESORIO.equals(cat);
        }
        return false;
    }

    private boolean cumpleCriterio(Prenda cand, Prenda actual, String criterioNorm) {
        if (criterioNorm.isEmpty() || Constantes.CRITERIO_MISMO_ESTILO.equals(criterioNorm)) {
            return true;
        }
        if (CRITERIO_NEUTROS.equals(criterioNorm) || "TONOS_NEUTROS".equals(criterioNorm)) {
            return esColorNeutro(normalizarTexto(cand.getColor()));
        }
        if (Constantes.CRITERIO_OTRO_COLOR.equals(criterioNorm)) {
            if (actual == null) return true;
            String colorActual = normalizarTexto(actual.getColor());
            String colorCand = normalizarTexto(cand.getColor());
            return colorActual.isEmpty() || !colorActual.equals(colorCand);
        }
        if (Constantes.CRITERIO_MAS_FRESCO.equals(criterioNorm)) {
            if (actual == null) return cand.getNivelAbrigo() <= 1;
            int abrigoActual = actual.getNivelAbrigo();
            return abrigoActual > 1
                    ? cand.getNivelAbrigo() < abrigoActual
                    : cand.getNivelAbrigo() <= 1;
        }
        if (Constantes.CRITERIO_MAS_ABRIGADO.equals(criterioNorm)) {
            if (actual == null) return cand.getNivelAbrigo() >= 2;
            int abrigoActual = actual.getNivelAbrigo();
            return abrigoActual < 3
                    ? cand.getNivelAbrigo() > abrigoActual
                    : cand.getNivelAbrigo() >= 3;
        }
        if (Constantes.CRITERIO_MAS_FORMAL.equals(criterioNorm)) {
            int formCand = formalidadMaxima(cand);
            if (actual == null) return formCand >= 2;
            int formActual = formalidadMaxima(actual);
            return formActual < 3 ? formCand > formActual : formCand >= 3;
        }
        if (Constantes.CRITERIO_MAS_CASUAL.equals(criterioNorm)) {
            int formCand = formalidadMinima(cand);
            if (actual == null) return formCand <= 1;
            int formActual = formalidadMinima(actual);
            return formActual > 1 ? formCand < formActual : formCand <= 1;
        }
        return true;
    }

    private double puntajeCriterio(Prenda cand, Prenda actual, String criterioNorm) {
        if (Constantes.CRITERIO_MAS_FRESCO.equals(criterioNorm)) {
            return (4 - Math.max(1, Math.min(3, cand.getNivelAbrigo()))) / 3.0;
        }
        if (Constantes.CRITERIO_MAS_ABRIGADO.equals(criterioNorm)) {
            return Math.max(1, Math.min(3, cand.getNivelAbrigo())) / 3.0;
        }
        if (Constantes.CRITERIO_MAS_FORMAL.equals(criterioNorm)) {
            return formalidadMaxima(cand) / 3.0;
        }
        if (Constantes.CRITERIO_MAS_CASUAL.equals(criterioNorm)) {
            return (3 - formalidadMinima(cand)) / 3.0;
        }
        if (CRITERIO_NEUTROS.equals(criterioNorm) || "TONOS_NEUTROS".equals(criterioNorm)) {
            return esColorNeutro(normalizarTexto(cand.getColor())) ? 1.0 : 0.0;
        }
        // MISMO_ESTILO o default: priorizar coincidencia de ocasión y tipo con la prenda actual
        if (actual != null) {
            double oc = compatibilidadOcasion(actual, cand);
            boolean mismoTipo = actual.getTipo() != null && cand.getTipo() != null
                    && normalizarTexto(actual.getTipo()).equals(normalizarTexto(cand.getTipo()));
            return limitar01(mismoTipo ? oc * 0.8 + 0.2 : oc);
        }
        return 0.5;
    }

    private double calcularAfinidadConFijas(Prenda cand, List<Prenda> fijas) {
        if (fijas.isEmpty()) {
            return 0.7;
        }
        double suma = 0.0;
        for (Prenda fija : fijas) {
            suma += calcularAfinidad(fija, cand);
        }
        return suma / fijas.size();
    }

    // =====================================================================
    // Helpers internos generales
    // =====================================================================

    /**
     * Indica si el evento sigue vigente en {@code ahoraMillis}: no está cancelado y todavía no
     * termina (pasa su hora de fin, o su hora de inicio si no tiene fin).
     * Eventos sin horario ({@code inicio <= 0 && fin <= 0}) se consideran vigentes.
     */
    public static boolean esEventoVigente(Evento e, long ahoraMillis) {
        if (e == null || Constantes.EVENTO_CANCELADO.equalsIgnoreCase(e.getEstado())) {
            return false;
        }
        long termina = e.getFin() > 0 ? e.getFin() : e.getInicio();
        if (termina <= 0) {
            return true;
        }
        return termina > ahoraMillis;
    }

    /**
     * Selecciona el evento vigente más relevante en {@code ahoraMillis}: ignora cancelados y
     * eventos cuya hora ya pasó; prioriza el evento en curso (actual) o, si no hay ninguno en
     * curso, el más próximo por hora de inicio. En empate de hora, desempata por formalidad.
     */
    public static Evento seleccionarEventoPrincipal(List<Evento> eventos, long ahoraMillis) {
        if (eventos == null || eventos.isEmpty()) {
            return null;
        }
        Evento actual = null;
        Evento proximo = null;
        for (Evento e : eventos) {
            if (!esEventoVigente(e, ahoraMillis)) {
                continue;
            }
            boolean enCurso = e.getInicio() > 0 && e.getInicio() <= ahoraMillis
                    && e.getFin() > ahoraMillis;
            if (enCurso) {
                if (actual == null || esMejorCandidatoEvento(e, actual, true)) {
                    actual = e;
                }
            } else {
                if (proximo == null || esMejorCandidatoEvento(e, proximo, false)) {
                    proximo = e;
                }
            }
        }
        return actual != null ? actual : proximo;
    }

    private static boolean esMejorCandidatoEvento(Evento cand, Evento mejor, boolean enCurso) {
        if (!enCurso && cand.getInicio() != mejor.getInicio()) {
            return cand.getInicio() < mejor.getInicio();
        }
        int prioCand = PRIORIDAD_EVENTO.getOrDefault(normalizarClave(cand.getCodigo()), 0);
        int prioMejor = PRIORIDAD_EVENTO.getOrDefault(normalizarClave(mejor.getCodigo()), 0);
        if (prioCand != prioMejor) {
            return prioCand > prioMejor;
        }
        return cand.getInicio() < mejor.getInicio();
    }

    private static void clasificarPorCategoria(Prenda p, List<Prenda> superiores,
                                               List<Prenda> inferiores, List<Prenda> vestidos,
                                               List<Prenda> abrigos, List<Prenda> calzados,
                                               List<Prenda> accesorios) {
        String cat = normalizarClave(p.getCategoria());
        if (Constantes.CAT_SUPERIOR.equals(cat)) {
            superiores.add(p);
        } else if (Constantes.CAT_INFERIOR.equals(cat)) {
            inferiores.add(p);
        } else if (Constantes.CAT_VESTIDO.equals(cat)) {
            vestidos.add(p);
        } else if (Constantes.CAT_ABRIGO.equals(cat)) {
            abrigos.add(p);
        } else if (Constantes.CAT_CALZADO.equals(cat)) {
            calzados.add(p);
        } else if (Constantes.CAT_ACCESORIO.equals(cat)) {
            accesorios.add(p);
        }
    }

    private static List<Prenda> limitarCandidatas(List<Prenda> lista, int limite) {
        if (lista.size() <= limite) {
            return lista;
        }
        List<Prenda> copia = new ArrayList<>(lista);
        copia.sort((a, b) -> {
            int cmpFav = Boolean.compare(b.isFavorita(), a.isFavorita());
            if (cmpFav != 0) return cmpFav;
            int cmpUso = Integer.compare(a.getVecesUsada(), b.getVecesUsada());
            if (cmpUso != 0) return cmpUso;
            int cmpFecha = Long.compare(b.getFechaRegistro(), a.getFechaRegistro());
            if (cmpFecha != 0) return cmpFecha;
            return Long.compare(b.getId(), a.getId());
        });
        return copia.subList(0, limite);
    }

    private static List<Prenda> construirOpcionesCapa(List<Prenda> abrigos,
                                                      boolean capaObligatoria, boolean sinCapa) {
        List<Prenda> opciones = new ArrayList<>();
        if (sinCapa) {
            opciones.add(null);
            return opciones;
        }
        if (capaObligatoria) {
            opciones.addAll(abrigos);
            return opciones;
        }
        // Capa opcional: considerar sin capa y con cada abrigo disponible
        opciones.add(null);
        opciones.addAll(abrigos);
        return opciones;
    }

    private static List<Prenda> construirOpcionesAccesorio(List<Prenda> accesorios, boolean obligatorio) {
        if (accesorios.isEmpty()) {
            return Collections.singletonList(null);
        }
        if (obligatorio) {
            return accesorios;
        }
        List<Prenda> opciones = new ArrayList<>(accesorios.size() + 1);
        opciones.addAll(accesorios);
        return opciones;
    }

    private Prenda elegirMejorAccesorio(List<Prenda> accesorios, List<Prenda> basePiezas,
                                        PreferenciasContexto prefCtx) {
        if (accesorios.isEmpty() || (accesorios.size() == 1 && accesorios.get(0) == null)) {
            return null;
        }
        Prenda mejor = null;
        double mejorScore = -1.0;
        for (Prenda acc : accesorios) {
            if (acc == null) continue;
            double suma = 0.0;
            int cont = 0;
            for (Prenda p : basePiezas) {
                if (p == null) continue;
                suma += armoniaColor(p.getColor(), acc.getColor());
                cont++;
            }
            double score = cont > 0 ? suma / cont : 0.7;
            if (prefCtx.coloresFavoritos.contains(normalizarTexto(acc.getColor()))) {
                score += 0.1;
            }
            if (score > mejorScore) {
                mejorScore = score;
                mejor = acc;
            }
        }
        return mejor;
    }

    private static List<PiezaOutfit> armarPiezas(Prenda superiorOVestido, Prenda capa,
                                                 Prenda inferior, Prenda calzado, Prenda accesorio) {
        List<PiezaOutfit> piezas = new ArrayList<>();
        agregarPieza(piezas, superiorOVestido, Constantes.ROL_SUPERIOR);
        agregarPieza(piezas, capa, Constantes.ROL_CAPA);
        agregarPieza(piezas, inferior, Constantes.ROL_INFERIOR);
        agregarPieza(piezas, calzado, Constantes.ROL_CALZADO);
        agregarPieza(piezas, accesorio, Constantes.ROL_ACCESORIO);
        return piezas;
    }

    private static void agregarPieza(List<PiezaOutfit> lista, Prenda prenda, String rol) {
        if (prenda == null) return;
        PiezaOutfit pieza = new PiezaOutfit(prenda.getId(), rol);
        pieza.setPrenda(prenda);
        lista.add(pieza);
    }

    private static List<Prenda> extraerPrendas(List<PiezaOutfit> piezas) {
        List<Prenda> lista = new ArrayList<>(piezas.size());
        for (PiezaOutfit pieza : piezas) {
            if (pieza != null && pieza.getPrenda() != null) {
                lista.add(pieza.getPrenda());
            }
        }
        return lista;
    }

    private static boolean tieneRol(List<PiezaOutfit> piezas, String rol) {
        return buscarRol(piezas, rol) != null;
    }

    private static PiezaOutfit buscarRol(List<PiezaOutfit> piezas, String rol) {
        for (PiezaOutfit p : piezas) {
            if (p != null && rol.equals(p.getRol())) {
                return p;
            }
        }
        return null;
    }

    private static String firmaDePiezas(List<PiezaOutfit> piezas) {
        StringBuilder sb = new StringBuilder();
        for (PiezaOutfit p : piezas) {
            sb.append(p.getRol()).append(':').append(p.getPrendaId()).append(';');
        }
        return sb.toString();
    }

    private static Prenda resolverPrenda(PiezaOutfit pieza, Map<Long, Prenda> mapa) {
        if (pieza == null) return null;
        if (pieza.getPrenda() != null) return pieza.getPrenda();
        return mapa.get(pieza.getPrendaId());
    }

    private static String rolDeCategoria(String catNorm) {
        if (Constantes.CAT_SUPERIOR.equals(catNorm) || Constantes.CAT_VESTIDO.equals(catNorm)) {
            return Constantes.ROL_SUPERIOR;
        }
        if (Constantes.CAT_INFERIOR.equals(catNorm)) {
            return Constantes.ROL_INFERIOR;
        }
        if (Constantes.CAT_ABRIGO.equals(catNorm)) {
            return Constantes.ROL_CAPA;
        }
        if (Constantes.CAT_CALZADO.equals(catNorm)) {
            return Constantes.ROL_CALZADO;
        }
        if (Constantes.CAT_ACCESORIO.equals(catNorm)) {
            return Constantes.ROL_ACCESORIO;
        }
        return null;
    }

    private static String temporadaDe(long fechaMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(fechaMillis);
        int mes = cal.get(Calendar.MONTH); // 0..11
        if (mes >= Calendar.MARCH && mes <= Calendar.MAY) {
            return TEMPORADA_PRIMAVERA;
        }
        if (mes >= Calendar.JUNE && mes <= Calendar.AUGUST) {
            return TEMPORADA_VERANO;
        }
        if (mes >= Calendar.SEPTEMBER && mes <= Calendar.NOVEMBER) {
            return TEMPORADA_OTONO;
        }
        return TEMPORADA_INVIERNO;
    }

    private static String nombreVisibleTemporada(String temporadaNorm) {
        if (TEMPORADA_PRIMAVERA.equals(temporadaNorm)) return "primavera";
        if (TEMPORADA_VERANO.equals(temporadaNorm)) return "verano";
        if (TEMPORADA_OTONO.equals(temporadaNorm)) return "otoño";
        return "invierno";
    }

    private static boolean coincideAlgunEstilo(Prenda p, Set<String> estilos) {
        String corpus = construirCorpusPrenda(p);
        for (String estilo : estilos) {
            if (estilo.contains("minimal")) {
                if (esColorNeutro(normalizarTexto(p.getColor())) || corpus.contains("minimal")) {
                    return true;
                }
            } else if (estilo.contains("smart")) {
                if (corpus.contains("smart") || corpus.contains("trabajo") || corpus.contains("formal")) {
                    return true;
                }
            } else if (corpus.contains(estilo)) {
                return true;
            }
        }
        return false;
    }

    private static String construirCorpusPrenda(Prenda p) {
        StringBuilder sb = new StringBuilder();
        agregarTexto(sb, p.getNombre());
        agregarTexto(sb, p.getTipo());
        agregarTexto(sb, p.getColor());
        agregarTexto(sb, p.getMaterial());
        agregarTexto(sb, p.getMarca());
        agregarTexto(sb, p.getOcasiones());
        agregarTexto(sb, p.getEtiquetas());
        return sb.toString();
    }

    private static void agregarTexto(StringBuilder sb, String texto) {
        if (texto != null && !texto.trim().isEmpty()) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(normalizarTexto(texto));
        }
    }

    private static int formalidadMaxima(Prenda p) {
        Set<String> ocasiones = normalizarConjunto(p.getOcasionesLista());
        if (ocasiones.isEmpty()) return 1;
        int max = 0;
        for (String oc : ocasiones) {
            Integer nivel = NIVEL_FORMALIDAD.get(oc);
            if (nivel != null && nivel > max) {
                max = nivel;
            }
        }
        return max;
    }

    private static int formalidadMinima(Prenda p) {
        Set<String> ocasiones = normalizarConjunto(p.getOcasionesLista());
        if (ocasiones.isEmpty()) return 1;
        int min = Integer.MAX_VALUE;
        for (String oc : ocasiones) {
            Integer nivel = NIVEL_FORMALIDAD.get(oc);
            if (nivel != null && nivel < min) {
                min = nivel;
            }
        }
        return min == Integer.MAX_VALUE ? 1 : min;
    }

    private static double limitar01(double v) {
        if (v < 0.0) return 0.0;
        if (v > 1.0) return 1.0;
        return v;
    }

    private static boolean esMismaPrenda(Prenda a, Prenda b) {
        if (a == b) {
            return true;
        }
        return a.getId() > 0 && a.getId() == b.getId();
    }

    private static boolean esCategoriaValida(String cat) {
        return Constantes.CAT_SUPERIOR.equals(cat)
                || Constantes.CAT_INFERIOR.equals(cat)
                || Constantes.CAT_VESTIDO.equals(cat)
                || Constantes.CAT_ABRIGO.equals(cat)
                || Constantes.CAT_CALZADO.equals(cat)
                || Constantes.CAT_ACCESORIO.equals(cat);
    }

    private static boolean esColorNeutro(String colorNormalizado) {
        return COLORES_NEUTROS.contains(colorNormalizado);
    }

    private static int contarInterseccion(Set<String> a, Set<String> b) {
        int comunes = 0;
        for (String valor : a) {
            if (b.contains(valor)) {
                comunes++;
            }
        }
        return comunes;
    }

    private static Set<String> normalizarConjunto(List<String> valores) {
        if (valores == null || valores.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> set = new HashSet<>();
        for (String v : valores) {
            String norm = normalizarClave(v);
            if (!norm.isEmpty()) {
                set.add(norm);
            }
        }
        return set;
    }

    private static String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        String sinAcentos = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT);
    }

    private static String normalizarClave(String clave) {
        return normalizarTexto(clave).toUpperCase(Locale.ROOT);
    }

    private static String parOrdenado(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    private static Map<String, Integer> crearMapaFormalidad() {
        Map<String, Integer> map = new HashMap<>();
        map.put(Constantes.CODIGO_DEPORTE, 0);
        map.put(Constantes.CODIGO_CASUAL, 1);
        map.put(Constantes.CODIGO_SMART, 2);
        map.put("TRABAJO", 2);
        map.put(Constantes.CODIGO_FORMAL, 3);
        map.put(Constantes.CODIGO_FIESTA, 3);
        return map;
    }

    private static Map<String, Integer> crearMapaPrioridadEvento() {
        Map<String, Integer> map = new HashMap<>();
        map.put(Constantes.CODIGO_DEPORTE, 1);
        map.put(Constantes.CODIGO_CASUAL, 2);
        map.put(Constantes.CODIGO_SMART, 3);
        map.put(Constantes.CODIGO_FIESTA, 4);
        map.put(Constantes.CODIGO_FORMAL, 5);
        return map;
    }

    // =====================================================================
    // Estructuras internas auxiliares
    // =====================================================================

    private static final class CandidataPuntuada {
        final Prenda prenda;
        final double afinidad;

        CandidataPuntuada(Prenda prenda, double afinidad) {
            this.prenda = prenda;
            this.afinidad = afinidad;
        }
    }

    private static final class OutfitPuntuado {
        final List<PiezaOutfit> piezas;
        final double puntuacion;
        final long superiorId;
        final long maxFechaRegistro;
        final long maxPrendaId;

        OutfitPuntuado(List<PiezaOutfit> piezas, double puntuacion, long superiorId) {
            this.piezas = piezas;
            this.puntuacion = puntuacion;
            this.superiorId = superiorId;
            long maxFecha = 0;
            long maxId = 0;
            if (piezas != null) {
                for (PiezaOutfit pieza : piezas) {
                    if (pieza == null) continue;
                    if (pieza.getPrendaId() > maxId) {
                        maxId = pieza.getPrendaId();
                    }
                    Prenda p = pieza.getPrenda();
                    if (p != null) {
                        if (p.getFechaRegistro() > maxFecha) {
                            maxFecha = p.getFechaRegistro();
                        }
                        if (p.getId() > maxId) {
                            maxId = p.getId();
                        }
                    }
                }
            }
            this.maxFechaRegistro = maxFecha;
            this.maxPrendaId = maxId;
        }
    }

    private static final class PreferenciasContexto {
        final Set<String> coloresFavoritos = new HashSet<>();
        final Set<String> estilos = new HashSet<>();
        final List<String> evitar = new ArrayList<>();
        final Map<String, Double> pesosAprendidos = new HashMap<>();
        final boolean usarAprendizaje;

        PreferenciasContexto(boolean usarAprendizaje) {
            this.usarAprendizaje = usarAprendizaje;
        }

        static PreferenciasContexto desde(List<Preferencia> lista, boolean usarAprendizaje) {
            PreferenciasContexto ctx = new PreferenciasContexto(usarAprendizaje);
            if (lista == null) return ctx;
            for (Preferencia p : lista) {
                if (p == null || p.getTipo() == null || p.getValor() == null) continue;
                String tipo = normalizarClave(p.getTipo());
                String valor = p.getValor().trim();
                if (valor.isEmpty()) continue;

                if (Constantes.PREF_COLOR_FAV.equals(tipo)) {
                    ctx.coloresFavoritos.add(normalizarTexto(valor));
                } else if (Constantes.PREF_ESTILO.equals(tipo)) {
                    ctx.estilos.add(normalizarTexto(valor));
                } else if (Constantes.PREF_EVITAR.equals(tipo)) {
                    ctx.evitar.add(valor);
                } else if (Constantes.PREF_APRENDIDO.equals(tipo)) {
                    String claveNormalizada;
                    if (valor.startsWith("categoria:")) {
                        claveNormalizada = "categoria:" + normalizarClave(valor.substring(10));
                    } else if (valor.startsWith("color:")) {
                        claveNormalizada = "color:" + normalizarTexto(valor.substring(6));
                    } else {
                        claveNormalizada = valor.toLowerCase(Locale.ROOT);
                    }
                    ctx.pesosAprendidos.put(claveNormalizada, p.getPeso());
                }
            }
            return ctx;
        }

        String reglaEvitarViolada(Prenda p) {
            if (evitar.isEmpty()) return null;
            String corpus = construirCorpusPrenda(p);
            for (String reglaOriginal : evitar) {
                String reglaNorm = normalizarTexto(reglaOriginal).replace("#", "").trim();
                if (!reglaNorm.isEmpty() && corpus.contains(reglaNorm)) {
                    return reglaOriginal;
                }
            }
            return null;
        }
    }

    private static final class RegistroDescartes {
        String ejemploLluvia;
        String ejemploTemperatura;
        String ejemploOcasion;
        String ejemploTemporada;
        String ejemploEvitar;
        String reglaEvitar;
        int noDisponibles;

        void registrarNoDisponible(Prenda p) {
            noDisponibles++;
        }

        void registrarLluvia(Prenda p) {
            if (ejemploLluvia == null) ejemploLluvia = nombreDe(p);
        }

        void registrarTemperatura(Prenda p) {
            if (ejemploTemperatura == null) ejemploTemperatura = nombreDe(p);
        }

        void registrarOcasion(Prenda p) {
            if (ejemploOcasion == null) ejemploOcasion = nombreDe(p);
        }

        void registrarTemporada(Prenda p) {
            if (ejemploTemporada == null) ejemploTemporada = nombreDe(p);
        }

        void registrarEvitar(Prenda p, String regla) {
            if (ejemploEvitar == null) {
                ejemploEvitar = nombreDe(p);
                reglaEvitar = regla;
            }
        }

        String resumen() {
            if (ejemploLluvia != null) {
                return "Se descartó " + ejemploLluvia + " por no ser apta para lluvia.";
            }
            if (ejemploOcasion != null) {
                return "Se descartó " + ejemploOcasion + " por formalidad/ocasión incompatible.";
            }
            if (ejemploTemperatura != null) {
                return "Se descartó " + ejemploTemperatura + " por nivel de abrigo inadecuado.";
            }
            if (ejemploEvitar != null) {
                return "Se descartó " + ejemploEvitar + " por regla de descarte (" + reglaEvitar + ").";
            }
            if (ejemploTemporada != null) {
                return "Se descartó " + ejemploTemporada + " por temporada distinta.";
            }
            if (noDisponibles > 0) {
                return "Se omitieron prendas no disponibles.";
            }
            return "";
        }

        private static String nombreDe(Prenda p) {
            return (p.getNombre() != null && !p.getNombre().trim().isEmpty())
                    ? p.getNombre().trim()
                    : "una prenda";
        }
    }
}
