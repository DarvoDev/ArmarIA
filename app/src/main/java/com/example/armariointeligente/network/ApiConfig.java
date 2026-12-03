package com.example.armariointeligente.network;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.RetryPolicy;
import com.example.armariointeligente.BuildConfig;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/*
  Configuración de los servicios externos.

  Todo lo que identifica a una API (URL, llave, tiempos) vive aquí, en un solo lugar.
  Si cambia un servicio, solo se toca este archivo.

  Las llaves NO están escritas en el código: Gradle las copia de {@code local.properties}
  (que no se sube a git) a la clase generada {@code BuildConfig}.
 */
public final class ApiConfig {

    private ApiConfig() {
    }

    // =====================================================================
    // Clima · OpenWeatherMap
    // =====================================================================

    private static final String CLIMA_BASE = "https://api.openweathermap.org/data/2.5/";
    public static final String CLIMA_KEY = BuildConfig.OWM_API_KEY;

    /**
     * Cuántas franjas de 3 h del pronóstico se revisan para la lluvia y el rango de temperatura.
     * 4 franjas = las próximas 12 horas.
     */
    public static final int FRANJAS_PRONOSTICO = 4;

    /** Clima de este momento. Ej. .../weather?q=Puebla&units=metric&lang=es&appid=... */
    public static String urlClimaActual(String ciudad) {
        return CLIMA_BASE + "weather?q=" + codificar(ciudad)
                + "&units=metric&lang=es&appid=" + CLIMA_KEY;
    }

    /** Pronóstico por franjas de 3 h (trae la probabilidad de lluvia "pop"). */
    public static String urlPronostico(String ciudad) {
        return CLIMA_BASE + "forecast?q=" + codificar(ciudad)
                + "&units=metric&lang=es&cnt=" + FRANJAS_PRONOSTICO + "&appid=" + CLIMA_KEY;
    }

    // =====================================================================
    // Calendario · mockapi.com (proyecto "armaria", modo stateful)
    // =====================================================================

    /** Colección: GET (listar) y POST (crear). */
    public static final String CALENDARIO_EVENTOS = "https://api.mockapi.com/eventos";
    public static final String CALENDARIO_KEY = BuildConfig.MOCKAPI_KEY;

    /** Encabezado HTTP en el que MockAPI espera la llave. */
    public static final String HEADER_API_KEY = "x-api-key";

    /** Un evento: GET, PUT y DELETE. El id es el UUID que asignó MockAPI. */
    public static String urlEvento(String idRemoto) {
        return CALENDARIO_EVENTOS + "/" + idRemoto;
    }

    // =====================================================================
    // Reintentos (Volley)
    // =====================================================================

    /** Milisegundos que se espera una respuesta antes de reintentar. */
    public static final int TIMEOUT_MS = 8000;
    /** Reintentos después del primer intento (en total, hasta 3 intentos). */
    public static final int REINTENTOS = 2;
    /** 1 = cada reintento espera lo mismo que el anterior (2 = el doble). */
    public static final float BACKOFF = 1f;

    /**
     * Política de reintentos para UNA petición.
     * Se crea una nueva cada vez porque la política lleva la cuenta de sus propios reintentos:
     * si dos peticiones compartieran el mismo objeto, se gastarían los intentos entre ellas.
     */
    public static RetryPolicy politicaReintentos() {
        return new DefaultRetryPolicy(TIMEOUT_MS, REINTENTOS, BACKOFF);
    }

    /**
     * Política SIN reintentos, para peticiones que crean algo (POST).
     * Si la respuesta tarda pero el servidor sí guardó, un reintento crearía un duplicado.
     */
    public static RetryPolicy politicaSinReintentos() {
        return new DefaultRetryPolicy(TIMEOUT_MS, 0, BACKOFF);
    }

    // =====================================================================
    // Auxiliares
    // =====================================================================

    /** true si la llave del clima está configurada en local.properties. */
    public static boolean hayLlaveClima() {
        return CLIMA_KEY != null && !CLIMA_KEY.isEmpty();
    }

    /** true si la llave del calendario está configurada en local.properties. */
    public static boolean hayLlaveCalendario() {
        return CALENDARIO_KEY != null && !CALENDARIO_KEY.isEmpty();
    }

    /**
     * Prepara un texto para ir dentro de una URL.
     * Ej. "Ciudad de México" → "Ciudad+de+M%C3%A9xico". Sin esto, el espacio o la "é" rompen la URL.
     */
    private static String codificar(String texto) {
        try {
            return URLEncoder.encode(texto.trim(), "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return texto; // UTF-8 siempre existe en Android; no debería pasar.
        }
    }
}
