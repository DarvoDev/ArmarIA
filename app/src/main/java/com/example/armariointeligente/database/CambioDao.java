package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import com.example.armariointeligente.models.CambioOutfit;

import java.util.ArrayList;
import java.util.List;

/**
 * Acceso a la tabla {@code cambio_outfit} (historial de cambios). Dueño: Integrante 1.
 * Métodos síncronos: llamarlos desde {@code DbExecutor}.
 */
public class CambioDao {

    private final DBHelper helper;

    public CambioDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    /** Contrato (lo usa 4). @return id generado o -1. */
    public long insertar(CambioOutfit c) {
        ContentValues cv = new ContentValues();
        cv.put("outfit_id", c.getOutfitId());
        cv.put("fecha", c.getFecha() > 0 ? c.getFecha() : System.currentTimeMillis());
        cv.put("tipo", c.getTipo());
        cv.put("rol", c.getRol());
        if (c.getPrendaAntesId() > 0) cv.put("prenda_antes_id", c.getPrendaAntesId());
        if (c.getPrendaDespuesId() > 0) cv.put("prenda_despues_id", c.getPrendaDespuesId());
        cv.put("criterio", c.getCriterio());
        cv.put("descripcion", c.getDescripcion());
        return helper.getWritableDatabase().insert("cambio_outfit", null, cv);
    }

    /** Cambios de un outfit, el más reciente primero, con el nombre de las prendas antes y después. */
    public List<CambioOutfit> listarPorOutfit(long outfitId) {
        String sql = "SELECT c.*, pa.nombre AS nombre_antes, pd.nombre AS nombre_despues "
                + "FROM cambio_outfit c "
                + "LEFT JOIN prenda pa ON pa.id = c.prenda_antes_id "
                + "LEFT JOIN prenda pd ON pd.id = c.prenda_despues_id "
                + "WHERE c.outfit_id = ? ORDER BY c.fecha DESC, c.id DESC";
        List<CambioOutfit> lista = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(outfitId)})) {
            while (c.moveToNext()) {
                CambioOutfit cambio = new CambioOutfit();
                cambio.setId(c.getLong(c.getColumnIndexOrThrow("id")));
                cambio.setOutfitId(c.getLong(c.getColumnIndexOrThrow("outfit_id")));
                cambio.setFecha(c.getLong(c.getColumnIndexOrThrow("fecha")));
                cambio.setTipo(c.getString(c.getColumnIndexOrThrow("tipo")));
                cambio.setRol(c.getString(c.getColumnIndexOrThrow("rol")));
                cambio.setPrendaAntesId(c.getLong(c.getColumnIndexOrThrow("prenda_antes_id")));
                cambio.setPrendaDespuesId(c.getLong(c.getColumnIndexOrThrow("prenda_despues_id")));
                cambio.setCriterio(c.getString(c.getColumnIndexOrThrow("criterio")));
                cambio.setDescripcion(c.getString(c.getColumnIndexOrThrow("descripcion")));
                cambio.setNombreAntes(c.getString(c.getColumnIndexOrThrow("nombre_antes")));
                cambio.setNombreDespues(c.getString(c.getColumnIndexOrThrow("nombre_despues")));
                lista.add(cambio);
            }
        }
        return lista;
    }

    /** El cambio más reciente del outfit, o null. Sirve para la nota del historial. */
    public CambioOutfit ultimo(long outfitId) {
        List<CambioOutfit> lista = listarPorOutfit(outfitId);
        return lista.isEmpty() ? null : lista.get(0);
    }
}
