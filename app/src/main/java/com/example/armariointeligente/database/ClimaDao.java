package com.example.armariointeligente.database;

import android.content.Context;
import android.database.Cursor;

import com.example.armariointeligente.models.Clima;

/**
 * Acceso a la tabla {@code clima_cache}. Dueño: Integrante 3.
 * FASE 0 (líder): solo el método de contrato {@link #obtener}. El Integrante 3 agrega el resto.
 */
public class ClimaDao {

    private final DBHelper helper;

    public ClimaDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    /** Contrato (lo usa 1). @return el clima o null. */
    public Clima obtener(long climaId) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT * FROM clima_cache WHERE id = ?", new String[]{String.valueOf(climaId)})) {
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
