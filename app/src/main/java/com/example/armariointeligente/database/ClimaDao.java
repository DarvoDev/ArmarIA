package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import com.example.armariointeligente.models.Clima;

/**
 * Acceso a la tabla {@code clima_cache}. Dueño: Integrante 3.
 *
 * <p>Es la CACHÉ del clima: cada consulta exitosa a OpenWeatherMap se guarda como una fila
 * nueva (no se sobrescribe). Así:
 * <ul>
 *   <li>Sin conexión, se muestra la última fila guardada ("actualizado hace X min").</li>
 *   <li>Cada outfit guarda {@code clima_id}: el historial recuerda con qué clima se generó.</li>
 *   <li>{@code json_crudo} conserva la respuesta original como evidencia de la API.</li>
 * </ul>
 *
 * <p>Métodos síncronos: llamarlos desde {@code DbExecutor}.
 */
public class ClimaDao {

    private final DBHelper helper;

    public ClimaDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    /** Contrato (lo usa 1). @return el clima o null. */
    public Clima obtener(long climaId) {
        return buscarUno("SELECT * FROM clima_cache WHERE id = ?", String.valueOf(climaId));
    }

    /** Guarda una consulta nueva. @return id generado (el clima_id que usarán los outfits), o -1 si falla. */
    public long insertar(Clima cl) {
        ContentValues cv = new ContentValues();
        cv.put("ciudad", cl.getCiudad());
        cv.put("fecha_consulta", cl.getFechaConsulta() > 0 ? cl.getFechaConsulta() : System.currentTimeMillis());
        cv.put("temperatura", cl.getTemperatura());
        cv.put("sensacion", cl.getSensacion());
        cv.put("temp_min", cl.getTempMin());
        cv.put("temp_max", cl.getTempMax());
        cv.put("prob_lluvia", cl.getProbLluvia());
        cv.put("condicion", cl.getCondicion());
        cv.put("viento", cl.getViento());
        cv.put("json_crudo", cl.getJsonCrudo());
        return helper.getWritableDatabase().insert("clima_cache", null, cv);
    }

    /**
     * El clima más reciente guardado para la ciudad (sin importar mayúsculas).
     * Es lo que se muestra cuando no hay internet.
     *
     * @return el último clima o null si nunca se ha consultado esa ciudad.
     */
    public Clima ultimo(String ciudad) {
        return buscarUno("SELECT * FROM clima_cache WHERE ciudad = ? COLLATE NOCASE "
                + "ORDER BY fecha_consulta DESC LIMIT 1", ciudad);
    }

    // ---------------------------------------------------------------------

    private Clima buscarUno(String sql, String arg) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, new String[]{arg})) {
            if (!c.moveToFirst()) return null;
            Clima cl = new Clima();
            cl.setId(c.getLong(c.getColumnIndexOrThrow("id")));
            cl.setCiudad(c.getString(c.getColumnIndexOrThrow("ciudad")));
            cl.setFechaConsulta(c.getLong(c.getColumnIndexOrThrow("fecha_consulta")));
            cl.setTemperatura(c.getDouble(c.getColumnIndexOrThrow("temperatura")));
            cl.setSensacion(c.getDouble(c.getColumnIndexOrThrow("sensacion")));
            cl.setTempMin(c.getDouble(c.getColumnIndexOrThrow("temp_min")));
            cl.setTempMax(c.getDouble(c.getColumnIndexOrThrow("temp_max")));
            cl.setProbLluvia(c.getDouble(c.getColumnIndexOrThrow("prob_lluvia")));
            cl.setCondicion(c.getString(c.getColumnIndexOrThrow("condicion")));
            cl.setViento(c.getDouble(c.getColumnIndexOrThrow("viento")));
            cl.setJsonCrudo(c.getString(c.getColumnIndexOrThrow("json_crudo")));
            return cl;
        }
    }
}
