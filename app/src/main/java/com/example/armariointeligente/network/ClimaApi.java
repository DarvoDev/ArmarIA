package com.example.armariointeligente.network;

import android.content.Context;
import android.util.Log;

import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.utils.Callback;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Cliente de OpenWeatherMap. Dueño: Integrante 3.
 *
 * <p>Una sola tarea: ciudad → petición HTTP → objeto {@link Clima} (o un mensaje de error).
 * NO guarda en SQLite ni toca la pantalla: eso lo decide quien la llama (ContextoRepository).
 *
 * <p>Volley es asíncrono: la respuesta llega después y en el hilo principal,
 * por eso el resultado se entrega con {@link Callback} y no con {@code return}.
 */
public class ClimaApi {

    private static final String TAG = "ClimaApi";

    private final Context appContext;

    public ClimaApi(Context context) {
        // Contexto de la aplicación (no de la Activity) para no retenerla en memoria
        // si la pantalla se cierra antes de que llegue la respuesta.
        appContext = context.getApplicationContext();
    }

    /**
     * Pide el clima de la ciudad.
     *
     * @param cb onExito(Clima) con los datos ya convertidos, u onError(mensaje para el usuario).
     */
    public void obtener(String ciudad, Callback<Clima> cb) {
        if (!ApiConfig.hayLlaveClima()) {
            cb.onError("Falta configurar la llave del servicio de clima");
            return;
        }

        JsonObjectRequest peticion = new JsonObjectRequest(
                Request.Method.GET,
                ApiConfig.urlClimaActual(ciudad),
                null, // GET no lleva cuerpo
                respuesta -> {
                    // Llegó un JSON. Puede que no tenga la forma esperada: por eso el try.
                    Clima clima;
                    try {
                        clima = leerClimaActual(respuesta);
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON inesperado de /weather: " + respuesta, e);
                        cb.onError("Respuesta inválida del servicio de clima");
                        return;
                    }
                    // Ya hay clima. Ahora se pide el pronóstico para afinar lluvia y rango.
                    completarConPronostico(ciudad, clima, cb);
                },
                error -> {
                    int codigo = ErroresRed.codigoHttp(error);
                    Log.e(TAG, "Falló /weather (" + error.getClass().getSimpleName()
                            + ", HTTP " + codigo + ")", error);
                    if (codigo == 404) {
                        // En OpenWeatherMap, 404 = no conoce esa ciudad (dato del perfil mal escrito).
                        cb.onError("No se encontró la ciudad \"" + ciudad + "\". Revísala en tu perfil");
                    } else {
                        cb.onError(ErroresRed.mensaje(error, "clima"));
                    }
                });

        peticion.setRetryPolicy(ApiConfig.politicaReintentos());
        peticion.setTag(TAG);
        VolleySingleton.getInstance(appContext).agregar(peticion);
    }

    /**
     * Segunda petición: /forecast. Solo se llama cuando /weather ya respondió bien.
     *
     * <p>Pase lo que pase aquí, el resultado es ÉXITO: el clima actual ya es útil.
     * Si el pronóstico falla, el Clima se entrega con los valores provisionales
     * (lluvia estimada por la condición y rango de /weather).
     */
    private void completarConPronostico(String ciudad, Clima clima, Callback<Clima> cb) {
        JsonObjectRequest peticion = new JsonObjectRequest(
                Request.Method.GET,
                ApiConfig.urlPronostico(ciudad),
                null,
                respuesta -> {
                    try {
                        aplicarPronostico(respuesta, clima);
                    } catch (JSONException e) {
                        Log.w(TAG, "JSON inesperado de /forecast; se usa la estimación", e);
                    }
                    cb.onExito(clima);
                },
                error -> {
                    Log.w(TAG, "Falló /forecast; se usa la estimación", error);
                    cb.onExito(clima);
                });

        peticion.setRetryPolicy(ApiConfig.politicaReintentos()); // política NUEVA, no la de /weather
        peticion.setTag(TAG);
        VolleySingleton.getInstance(appContext).agregar(peticion);
    }

    // =====================================================================
    // Parseo: JSON → Clima
    // =====================================================================

    /**
     * Convierte la respuesta de /weather en un Clima.
     *
     * <p>Regla: los datos SIN los que no hay clima se leen con {@code getX} (si faltan, lanzan
     * JSONException → "respuesta inválida"). Los datos opcionales se leen con {@code optX}
     * y un valor por defecto, para no descartar una respuesta útil por un detalle.
     */
    static Clima leerClimaActual(JSONObject json) throws JSONException {
        Clima c = new Clima();

        // Obligatorios: sin temperatura ni condición no sirve de nada.
        JSONObject main = json.getJSONObject("main");
        c.setTemperatura(main.getDouble("temp"));
        c.setCondicion(json.getJSONArray("weather").getJSONObject(0).getString("main"));

        // Opcionales: si faltan, se usa algo razonable.
        c.setSensacion(main.optDouble("feels_like", c.getTemperatura()));
        c.setTempMin(main.optDouble("temp_min", c.getTemperatura())); // provisional: lo afina /forecast
        c.setTempMax(main.optDouble("temp_max", c.getTemperatura())); // provisional: lo afina /forecast
        JSONObject viento = json.optJSONObject("wind");
        c.setViento(viento != null ? viento.optDouble("speed", 0) : 0);
        c.setCiudad(json.optString("name", ""));

        // Lluvia provisional (este endpoint no trae probabilidad): se estima por la condición.
        // Si /forecast responde, la reemplaza por el dato real.
        c.setProbLluvia(esCondicionDeLluvia(c.getCondicion()) ? 1.0 : 0.0);

        // Metadatos: cuándo se consultó y el JSON original como evidencia de la API.
        c.setFechaConsulta(System.currentTimeMillis());
        c.setJsonCrudo(json.toString());
        return c;
    }

    /**
     * Afina el Clima con las franjas de 3 h de /forecast (las próximas 12 h, ver ApiConfig):
     * <ul>
     *   <li>{@code probLluvia} = la MAYOR "pop" de las franjas. Si a las 3 pm hay 70 %,
     *       el outfit de la mañana ya necesita calzado impermeable.</li>
     *   <li>{@code tempMin} / {@code tempMax} = la menor y la mayor "temp", contando la de ahora.</li>
     * </ul>
     * Se calcula todo en variables locales y se escribe en el Clima AL FINAL:
     * si el JSON falla a la mitad, el Clima queda intacto (con sus valores provisionales).
     */
    static void aplicarPronostico(JSONObject json, Clima c) throws JSONException {
        JSONArray franjas = json.getJSONArray("list");
        if (franjas.length() == 0) return; // pronóstico vacío: se quedan los provisionales

        double lluvia = c.getProbLluvia(); // si ya está lloviendo (1.0), se conserva
        double min = c.getTemperatura();
        double max = c.getTemperatura();

        for (int i = 0; i < franjas.length(); i++) {
            JSONObject franja = franjas.getJSONObject(i);
            lluvia = Math.max(lluvia, franja.optDouble("pop", 0));
            double t = franja.getJSONObject("main").getDouble("temp");
            min = Math.min(min, t);
            max = Math.max(max, t);
        }

        c.setProbLluvia(lluvia);
        c.setTempMin(min);
        c.setTempMax(max);
    }

    /** Condiciones de OpenWeatherMap que significan que ya está lloviendo. */
    static boolean esCondicionDeLluvia(String condicion) {
        return "Rain".equals(condicion)
                || "Drizzle".equals(condicion)
                || "Thunderstorm".equals(condicion);
    }
}
