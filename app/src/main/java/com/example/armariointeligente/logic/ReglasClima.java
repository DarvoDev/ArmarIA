package com.example.armariointeligente.logic;

import com.example.armariointeligente.utils.Constantes;

/**
 * Reglas de clima compartidas (Integrantes 3 y 4) para que la explicación del clima
 * y el generador digan lo mismo. Clase pura: sin Context ni SQLite.
 */
public final class ReglasClima {

    public static final double FRIO = 15;          // menos de 15 °C → frío
    public static final double CALOR = 22;         // más de 22 °C → calor
    public static final double LLUVIA = 0.5;       // probabilidad ≥ 50 % → lluvia
    public static final double AJUSTE_SENSIBILIDAD = 3;

    public static final String RANGO_FRIO = "FRIO";
    public static final String RANGO_TEMPLADO = "TEMPLADO";
    public static final String RANGO_CALOR = "CALOR";

    private ReglasClima() {
    }

    /** Friolento siente 3 °C menos y caluroso 3 °C más. */
    public static double temperaturaPercibida(double temperatura, String sensibilidad) {
        if (Constantes.SENS_FRIOLENTO.equals(sensibilidad)) return temperatura - AJUSTE_SENSIBILIDAD;
        if (Constantes.SENS_CALUROSO.equals(sensibilidad)) return temperatura + AJUSTE_SENSIBILIDAD;
        return temperatura;
    }

    public static String rango(double temperatura, String sensibilidad) {
        double t = temperaturaPercibida(temperatura, sensibilidad);
        if (t < FRIO) return RANGO_FRIO;
        if (t > CALOR) return RANGO_CALOR;
        return RANGO_TEMPLADO;
    }

    public static boolean hayLluvia(double probLluvia) {
        return probLluvia >= LLUVIA;
    }

    /** Frío o lluvia → la capa (abrigo) es obligatoria. */
    public static boolean capaObligatoria(double temperatura, String sensibilidad, double probLluvia) {
        return RANGO_FRIO.equals(rango(temperatura, sensibilidad)) || hayLluvia(probLluvia);
    }

    /** Nivel de abrigo mínimo de las prendas: 2 con frío, 1 en otro caso. */
    public static int abrigoMinimo(double temperatura, String sensibilidad) {
        return RANGO_FRIO.equals(rango(temperatura, sensibilidad)) ? 2 : 1;
    }

    /** Nivel de abrigo máximo: 1 con calor, 3 en otro caso. */
    public static int abrigoMaximo(double temperatura, String sensibilidad) {
        return RANGO_CALOR.equals(rango(temperatura, sensibilidad)) ? 1 : 3;
    }

    /** Texto corto del impacto en la ropa. Ej. "14 °C y 60 % de lluvia → capa abrigadora y calzado impermeable". */
    public static String explicar(double temperatura, double probLluvia, String sensibilidad) {
        StringBuilder sb = new StringBuilder();
        sb.append(Math.round(temperatura)).append(" °C");
        if (hayLluvia(probLluvia)) {
            sb.append(" y ").append(Math.round(probLluvia * 100)).append(" % de lluvia");
        }
        sb.append(" → ");
        String r = rango(temperatura, sensibilidad);
        if (RANGO_FRIO.equals(r)) sb.append("capa abrigadora");
        else if (RANGO_CALOR.equals(r)) sb.append("ropa ligera, sin capa");
        else sb.append("capa ligera opcional");
        if (hayLluvia(probLluvia)) sb.append(" y calzado impermeable");
        return sb.toString();
    }
}
