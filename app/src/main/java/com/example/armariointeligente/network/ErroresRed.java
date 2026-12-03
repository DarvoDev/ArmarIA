package com.example.armariointeligente.network;

import com.android.volley.AuthFailureError;
import com.android.volley.NetworkError;
import com.android.volley.NoConnectionError;
import com.android.volley.ParseError;
import com.android.volley.ServerError;
import com.android.volley.TimeoutError;
import com.android.volley.VolleyError;

/**
 * Traduce los errores de Volley a mensajes para el usuario. Dueño: Integrante 3.
 * Lo usan ClimaApi y CalendarioApi, para que los dos servicios hablen igual.
 *
 * <p>Volley avisa la causa de un fallo con el TIPO de la excepción:
 * <pre>
 * VolleyError
 *  ├─ NetworkError ─── NoConnectionError   sin internet / modo avión / DNS
 *  ├─ TimeoutError                         nadie respondió a tiempo (tras los reintentos)
 *  ├─ AuthFailureError                     HTTP 401 / 403: llave inválida
 *  ├─ ServerError ──── ClientError         HTTP 4xx (p. ej. 404) y 5xx
 *  └─ ParseError                           llegó algo que no es JSON (vacío, HTML…)
 * </pre>
 * El orden de los {@code instanceof} importa: primero las clases hijas y después las madres
 * (NoConnectionError antes que NetworkError), o la madre "se come" a la hija.
 */
public final class ErroresRed {

    /** Código cuando no hubo respuesta HTTP (sin conexión o timeout). */
    public static final int SIN_CODIGO = -1;

    private ErroresRed() {
    }

    /** @return el código HTTP de la respuesta (401, 404, 500…) o {@link #SIN_CODIGO}. */
    public static int codigoHttp(VolleyError error) {
        return (error != null && error.networkResponse != null)
                ? error.networkResponse.statusCode
                : SIN_CODIGO;
    }

    /**
     * Mensaje corto y entendible para el usuario.
     *
     * @param servicio nombre para el mensaje, p. ej. "clima" o "calendario".
     */
    public static String mensaje(VolleyError error, String servicio) {
        if (error instanceof NoConnectionError) {
            return "Sin conexión a internet";
        }
        if (error instanceof TimeoutError) {
            return "El servicio de " + servicio + " tardó demasiado en responder";
        }
        if (error instanceof AuthFailureError) {
            return "La llave del servicio de " + servicio + " no es válida";
        }
        if (error instanceof ParseError) {
            return "Respuesta inválida del servicio de " + servicio;
        }
        if (error instanceof ServerError) {
            int codigo = codigoHttp(error);
            if (codigo >= 500) {
                return "El servicio de " + servicio + " no está disponible (error " + codigo + ")";
            }
            return "El servicio de " + servicio + " rechazó la petición (error " + codigo + ")";
        }
        if (error instanceof NetworkError) {
            return "Error de red al contactar el servicio de " + servicio;
        }
        return "Error inesperado con el servicio de " + servicio;
    }
}
