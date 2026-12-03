package com.example.armariointeligente.logic;

import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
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

    private static final double PESO_COLOR = 0.45;
    private static final double PESO_TEMPORADA = 0.30;
    private static final double PESO_OCASION = 0.25;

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

    /** Escala de formalidad para evaluar cercanía cuando no hay coincidencia exacta de ocasión. */
    private static final Map<String, Integer> NIVEL_FORMALIDAD = crearMapaFormalidad();

    public GeneradorOutfits() {
    }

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
        return PESO_COLOR * color + PESO_TEMPORADA * temporada + PESO_OCASION * ocasion;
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
            return a.equals(b) ? 0.85 : 1.0;
        }
        if (neutroA || neutroB) {
            return 0.95;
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
    // Helpers privados
    // =====================================================================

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

    private static final class CandidataPuntuada {
        final Prenda prenda;
        final double afinidad;

        CandidataPuntuada(Prenda prenda, double afinidad) {
            this.prenda = prenda;
            this.afinidad = afinidad;
        }
    }
}
