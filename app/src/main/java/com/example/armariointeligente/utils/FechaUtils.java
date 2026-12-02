package com.example.armariointeligente.utils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Formatos de fecha en español. Dueño: Integrante 1. */
public final class FechaUtils {

    private static final Locale ES = new Locale("es", "MX");
    public static final String[] MESES = {"Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
            "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"};

    private FechaUtils() {
    }

    /** Ej. "1 dic 2026". */
    public static String fecha(long millis) {
        return new SimpleDateFormat("d MMM yyyy", ES).format(new Date(millis));
    }

    /** Ej. "1 dic, 18:30". */
    public static String fechaHora(long millis) {
        return new SimpleDateFormat("d MMM, HH:mm", ES).format(new Date(millis));
    }

    /** Ej. "18:30". */
    public static String hora(long millis) {
        return new SimpleDateFormat("HH:mm", ES).format(new Date(millis));
    }

    /** Ej. "hace 5 min", "hace 2 h", "hace 3 días". */
    public static String haceCuanto(long millis) {
        long minutos = (System.currentTimeMillis() - millis) / 60000;
        if (minutos < 1) return "justo ahora";
        if (minutos < 60) return "hace " + minutos + " min";
        long horas = minutos / 60;
        if (horas < 24) return "hace " + horas + " h";
        long dias = horas / 24;
        return dias == 1 ? "hace 1 día" : "hace " + dias + " días";
    }

    /** @param mes 1..12 */
    public static String nombreMes(int mes) {
        return MESES[mes - 1];
    }
}
