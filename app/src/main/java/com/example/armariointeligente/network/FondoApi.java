package com.example.armariointeligente.network;

import android.content.Context;
import android.util.Log;

import com.android.volley.AuthFailureError;
import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.NoConnectionError;
import com.android.volley.ParseError;
import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.TimeoutError;
import com.android.volley.VolleyError;
import com.example.armariointeligente.BuildConfig;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Cliente de la API que quita el fondo de las fotos de prendas. Dueño: Integrante 2.
 *
 * <p>{@code POST https://bg.joshiro.dev/remove?format=png} con la foto en un campo multipart
 * {@code file} y la llave en el header {@code X-API-Key}. Responde los bytes de un PNG con fondo
 * transparente y los headers {@code X-Model-Used} / {@code X-Processed-By}. Los errores llegan
 * como JSON {@code {"detail": "..."}}.
 *
 * <p>Volley no trae una petición multipart ni una que devuelva bytes, por eso se define
 * {@link PeticionFondo}. La llave sale de {@code local.properties} ({@code X-API-Key=...}) a
 * {@code BuildConfig.FONDO_API_KEY}; nunca se escribe en el código.
 */
public final class FondoApi {

    private static final String TAG = "FondoApi";

    public static final String URL_REMOVER = "https://bg.joshiro.dev/remove?format=png";
    private static final String HEADER_API_KEY = "X-API-Key";
    private static final String CAMPO_ARCHIVO = "file";

    /**
     * La documentación de la API recomienda 90-120 s (imágenes grandes o cola ocupada).
     * Sin reintentos automáticos: cada intento ocupa la cola del servidor y cuenta para el
     * límite por minuto. El usuario reintenta con el botón "Reintentar".
     */
    private static final int TIMEOUT_MS = 90_000;
    private static final int REINTENTOS = 0;

    private FondoApi() {
    }

    /** Resultado correcto: PNG sin fondo y quién lo procesó. */
    public static class Resultado {
        public final byte[] png;
        public final String modelo;        // X-Model-Used, p. ej. "birefnet-general-lite"
        public final String procesadoPor;  // X-Processed-By: "worker" o "local"

        Resultado(byte[] png, String modelo, String procesadoPor) {
            this.png = png;
            this.modelo = modelo;
            this.procesadoPor = procesadoPor;
        }
    }

    /** Error ya traducido para la UI. */
    public static class ErrorFondo {
        public final String mensaje;
        /** false si reintentar no sirve (p. ej. llave inválida). */
        public final boolean reintentable;

        ErrorFondo(String mensaje, boolean reintentable) {
            this.mensaje = mensaje;
            this.reintentable = reintentable;
        }
    }

    /** Se llama en el hilo principal (Volley entrega ahí sus respuestas). */
    public interface Listener {
        void onExito(Resultado resultado);

        void onError(ErrorFondo error);
    }

    /** true si la llave está configurada en local.properties. */
    public static boolean hayLlave() {
        return BuildConfig.FONDO_API_KEY != null && !BuildConfig.FONDO_API_KEY.isEmpty();
    }

    /**
     * Envía la foto a la API.
     *
     * @param jpeg bytes de la foto (ya escalada con ImagenUtils: pesa mucho menos que el límite de 10 MB)
     * @param tag  para cancelar la petición si la pantalla se cierra
     */
    public static void quitarFondo(Context ctx, byte[] jpeg, Object tag, Listener listener) {
        if (!hayLlave()) {
            listener.onError(new ErrorFondo("Falta configurar la llave del servicio de fondo", false));
            return;
        }
        PeticionFondo peticion = new PeticionFondo(jpeg, listener);
        peticion.setRetryPolicy(new DefaultRetryPolicy(TIMEOUT_MS, REINTENTOS, 1f));
        peticion.setShouldCache(false);
        peticion.setTag(tag);
        VolleySingleton.getInstance(ctx).agregar(peticion);
    }

    /** Cancela las peticiones pendientes con ese tag (al cerrar la pantalla). */
    public static void cancelar(Context ctx, Object tag) {
        VolleySingleton.getInstance(ctx).getCola().cancelAll(tag);
    }

    // =====================================================================
    // Errores
    // =====================================================================

    /** Traduce el error de Volley según los códigos que documenta la API. */
    static ErrorFondo traducir(VolleyError error) {
        int codigo = ErroresRed.codigoHttp(error);
        String detalle = detalle(error);
        Log.w(TAG, "Error " + codigo + ": " + detalle, error);

        if (error instanceof NoConnectionError) {
            return new ErrorFondo("Sin conexión a internet", true);
        }
        if (error instanceof TimeoutError) {
            return new ErrorFondo("El servicio tardó demasiado en responder", true);
        }
        switch (codigo) {
            case 401:
            case 403:
                return new ErrorFondo("La llave del servicio de fondo no es válida", false);
            case 400:
            case 413:
            case 415:
                return new ErrorFondo("El servicio no pudo leer la imagen", false);
            case 429:
            case 503:
                int espera = reintentarEn(error);
                return new ErrorFondo(espera > 0
                        ? "Servidor ocupado, intenta en " + espera + " s"
                        : "Servidor ocupado, intenta en unos segundos", true);
            default:
                // 500, otros HTTP o errores de red: mensaje común del proyecto
                return new ErrorFondo(ErroresRed.mensaje(error, "fondo"), true);
        }
    }

    /** Campo "detail" del JSON de error, para el log. */
    private static String detalle(VolleyError error) {
        if (error == null || error.networkResponse == null || error.networkResponse.data == null) {
            return error == null ? "" : String.valueOf(error.getMessage());
        }
        String cuerpo = new String(error.networkResponse.data, StandardCharsets.UTF_8);
        try {
            return new JSONObject(cuerpo).optString("detail", cuerpo);
        } catch (Exception e) {
            return cuerpo; // no era JSON
        }
    }

    /** Segundos del header Retry-After (429 / 503), o -1. */
    private static int reintentarEn(VolleyError error) {
        if (error.networkResponse == null || error.networkResponse.headers == null) return -1;
        for (Map.Entry<String, String> h : error.networkResponse.headers.entrySet()) {
            if ("retry-after".equalsIgnoreCase(h.getKey())) {
                try {
                    return Integer.parseInt(h.getValue().trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
    }

    // =====================================================================
    // Petición multipart que devuelve bytes
    // =====================================================================

    static class PeticionFondo extends Request<Resultado> {

        private final byte[] jpeg;
        private final Listener listener;
        private final String limite = "----ArmarIA" + UUID.randomUUID().toString().replace("-", "");

        PeticionFondo(byte[] jpeg, Listener listener) {
            super(Method.POST, URL_REMOVER, error -> listener.onError(traducir(error)));
            this.jpeg = jpeg;
            this.listener = listener;
        }

        @Override
        public Map<String, String> getHeaders() throws AuthFailureError {
            Map<String, String> headers = new HashMap<>();
            headers.put(HEADER_API_KEY, BuildConfig.FONDO_API_KEY);
            headers.put("Accept", "image/png, application/json");
            return headers;
        }

        @Override
        public String getBodyContentType() {
            return "multipart/form-data; boundary=" + limite;
        }

        /**
         * Cuerpo multipart con una sola parte:
         * <pre>
         * --limite
         * Content-Disposition: form-data; name="file"; filename="prenda.jpg"
         * Content-Type: image/jpeg
         *
         * (bytes de la foto)
         * --limite--
         * </pre>
         */
        @Override
        public byte[] getBody() {
            ByteArrayOutputStream out = new ByteArrayOutputStream(jpeg.length + 512);
            String cabecera = "--" + limite + "\r\n"
                    + "Content-Disposition: form-data; name=\"" + CAMPO_ARCHIVO + "\"; filename=\"prenda.jpg\"\r\n"
                    + "Content-Type: image/jpeg\r\n\r\n";
            String cierre = "\r\n--" + limite + "--\r\n";
            byte[] inicio = cabecera.getBytes(StandardCharsets.UTF_8);
            out.write(inicio, 0, inicio.length);
            out.write(jpeg, 0, jpeg.length);
            byte[] fin = cierre.getBytes(StandardCharsets.UTF_8);
            out.write(fin, 0, fin.length);
            return out.toByteArray();
        }

        @Override
        protected Response<Resultado> parseNetworkResponse(NetworkResponse response) {
            // Respuesta vacía o que no es PNG (p. ej. una página de error de un proxy): inválida
            if (!esPng(response.data)) {
                return Response.error(new ParseError(new VolleyError("La respuesta no es un PNG")));
            }
            Map<String, String> h = response.headers;
            String modelo = h == null ? null : buscar(h, "X-Model-Used");
            String procesadoPor = h == null ? null : buscar(h, "X-Processed-By");
            return Response.success(new Resultado(response.data, modelo, procesadoPor), null);
        }

        @Override
        protected void deliverResponse(Resultado resultado) {
            listener.onExito(resultado);
        }

        /** Firma de todo PNG: 0x89 'P' 'N' 'G'. */
        private static boolean esPng(byte[] datos) {
            return datos != null && datos.length > 8
                    && (datos[0] & 0xFF) == 0x89 && datos[1] == 'P' && datos[2] == 'N' && datos[3] == 'G';
        }

        private static String buscar(Map<String, String> headers, String nombre) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (nombre.equalsIgnoreCase(e.getKey())) return e.getValue();
            }
            return null;
        }
    }
}
