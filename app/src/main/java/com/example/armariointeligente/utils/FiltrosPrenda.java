package com.example.armariointeligente.utils;

import com.example.armariointeligente.models.Prenda;

import java.io.Serializable;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Filtros avanzados del guardarropa (FiltrosBottomSheet). Dueño: Integrante 2.
 *
 * <p>Clase pura (sin Context ni SQLite): se aplica en memoria sobre la lista que ya devolvió
 * {@code PrendaDao.buscar}, y se prueba con JUnit. Es Serializable para viajar en un Bundle.
 *
 * <p>Reglas: entre secciones se combinan con Y; dentro de una sección de varias opciones,
 * con O (p. ej. color Negro O Gris). Una sección vacía no filtra.
 */
public class FiltrosPrenda implements Serializable {

    private static final long serialVersionUID = 1L;

    // Temporada
    public static final String TEMP_PRIMAVERA_VERANO = "PRIMAVERA_VERANO";
    public static final String TEMP_OTONO_INVIERNO = "OTONO_INVIERNO";
    public static final String TEMP_ATEMPORAL = "ATEMPORAL";

    // Rango de temperatura (según nivel de abrigo, con los umbrales de ReglasClima)
    public static final String RANGO_FRIO = "FRIO";            // < 15 °C → abrigo medio o abrigador
    public static final String RANGO_TEMPLADO = "TEMPLADO";    // 15–22 °C → ligero o medio
    public static final String RANGO_CALIDO = "CALIDO";        // > 22 °C → solo ligero

    // Uso
    public static final String USO_NUNCA = "NUNCA";            // 0 usos
    public static final String USO_POCO = "POCO";              // 1..POCO_USO_MAX
    public static final String USO_MUCHO = "MUCHO";            // más de POCO_USO_MAX
    public static final int POCO_USO_MAX = 3;

    public final Set<String> categorias = new HashSet<>();   // Constantes.CAT_*
    public String temporada;                                  // TEMP_* o null
    public String rango;                                      // RANGO_* o null
    public final Set<String> ocasiones = new HashSet<>();     // CASUAL, TRABAJO, FORMAL, DEPORTE, FIESTA
    public final Set<String> colores = new HashSet<>();       // nombres en MAYÚSCULAS sin acentos
    public boolean soloDisponibles;
    public final Set<String> usos = new HashSet<>();          // USO_*

    public FiltrosPrenda copia() {
        FiltrosPrenda c = new FiltrosPrenda();
        c.categorias.addAll(categorias);
        c.temporada = temporada;
        c.rango = rango;
        c.ocasiones.addAll(ocasiones);
        c.colores.addAll(colores);
        c.soloDisponibles = soloDisponibles;
        c.usos.addAll(usos);
        return c;
    }

    public void limpiar() {
        categorias.clear();
        temporada = null;
        rango = null;
        ocasiones.clear();
        colores.clear();
        soloDisponibles = false;
        usos.clear();
    }

    /** Cuántas secciones tienen algo elegido (para marcar el botón de filtros). */
    public int contarActivos() {
        int n = 0;
        if (!categorias.isEmpty()) n++;
        if (temporada != null) n++;
        if (rango != null) n++;
        if (!ocasiones.isEmpty()) n++;
        if (!colores.isEmpty()) n++;
        if (soloDisponibles) n++;
        if (!usos.isEmpty()) n++;
        return n;
    }

    public boolean estaVacio() {
        return contarActivos() == 0;
    }

    public List<Prenda> aplicar(List<Prenda> prendas) {
        if (estaVacio()) return prendas;
        List<Prenda> resultado = new ArrayList<>();
        for (Prenda p : prendas) {
            if (cumple(p)) resultado.add(p);
        }
        return resultado;
    }

    public boolean cumple(Prenda p) {
        if (!categorias.isEmpty() && !categorias.contains(p.getCategoria())) return false;
        if (temporada != null && !cumpleTemporada(p)) return false;
        if (rango != null && !cumpleRango(p.getNivelAbrigo())) return false;
        if (!ocasiones.isEmpty() && !cumpleOcasion(p)) return false;
        if (!colores.isEmpty() && !colores.contains(clave(p.getColor()))) return false;
        if (soloDisponibles && !p.isDisponible()) return false;
        if (!usos.isEmpty() && !cumpleUso(p.getVecesUsada())) return false;
        return true;
    }

    // ---------------------------------------------------------------------

    /** "Todo el año" cuenta para cualquier temporada. */
    private boolean cumpleTemporada(Prenda p) {
        Set<String> t = new HashSet<>();
        for (String s : p.getTemporadasLista()) t.add(clave(s));
        boolean todoElAnio = false;
        for (String s : t) {
            if (s.startsWith("TODO")) todoElAnio = true;
        }
        switch (temporada) {
            case TEMP_PRIMAVERA_VERANO:
                return todoElAnio || t.contains("PRIMAVERA") || t.contains("VERANO");
            case TEMP_OTONO_INVIERNO:
                return todoElAnio || t.contains("OTONO") || t.contains("INVIERNO");
            case TEMP_ATEMPORAL:
                return todoElAnio;
            default:
                return true;
        }
    }

    private boolean cumpleRango(int nivelAbrigo) {
        switch (rango) {
            case RANGO_FRIO:
                return nivelAbrigo >= 2;
            case RANGO_TEMPLADO:
                return nivelAbrigo <= 2;
            case RANGO_CALIDO:
                return nivelAbrigo <= 1;
            default:
                return true;
        }
    }

    /** TRABAJO y SMART son la misma ocasión (prendas guardan TRABAJO, eventos SMART). */
    private boolean cumpleOcasion(Prenda p) {
        for (String o : p.getOcasionesLista()) {
            String c = clave(o);
            if (c.equals(Constantes.CODIGO_SMART)) c = "TRABAJO";
            if (ocasiones.contains(c)) return true;
        }
        return false;
    }

    private boolean cumpleUso(int veces) {
        if (usos.contains(USO_NUNCA) && veces <= 0) return true;
        if (usos.contains(USO_POCO) && veces >= 1 && veces <= POCO_USO_MAX) return true;
        return usos.contains(USO_MUCHO) && veces > POCO_USO_MAX;
    }

    /** Mayúsculas sin acentos: "Otoño" → "OTONO", "Café" → "CAFE". */
    public static String clave(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
    }
}
