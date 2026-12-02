package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import com.example.armariointeligente.models.Preferencia;

import java.util.ArrayList;
import java.util.List;

/**
 * Acceso a la tabla {@code preferencia}. Dueño: Integrante 1.
 * Métodos síncronos: llamarlos desde {@code DbExecutor}.
 */
public class PreferenciaDao {

    private final DBHelper helper;

    public PreferenciaDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    /** Contrato (lo usa 4): todas las preferencias del usuario. Nunca null. */
    public List<Preferencia> listar(long usuarioId) {
        return consultar("SELECT * FROM preferencia WHERE usuario_id = ? ORDER BY tipo, valor",
                String.valueOf(usuarioId));
    }

    /** Preferencias de un tipo (COLOR_FAV, ESTILO, EVITAR o APRENDIDO). */
    public List<Preferencia> listarPorTipo(long usuarioId, String tipo) {
        return consultar("SELECT * FROM preferencia WHERE usuario_id = ? AND tipo = ? ORDER BY contador DESC, valor",
                String.valueOf(usuarioId), tipo);
    }

    /** Lo aprendido más importante primero (más veces contado). */
    public List<Preferencia> listarAprendidas(long usuarioId, int limite) {
        return consultar("SELECT * FROM preferencia WHERE usuario_id = ? AND tipo = 'APRENDIDO' "
                + "ORDER BY contador DESC LIMIT " + limite, String.valueOf(usuarioId));
    }

    /** @return la preferencia con ese tipo y valor, o null. */
    public Preferencia buscar(long usuarioId, String tipo, String valor) {
        List<Preferencia> lista = consultar(
                "SELECT * FROM preferencia WHERE usuario_id = ? AND tipo = ? AND valor = ?",
                String.valueOf(usuarioId), tipo, valor);
        return lista.isEmpty() ? null : lista.get(0);
    }

    public long insertar(Preferencia p) {
        return helper.getWritableDatabase().insert("preferencia", null, valores(p));
    }

    public int actualizar(Preferencia p) {
        return helper.getWritableDatabase().update("preferencia", valores(p),
                "id = ?", new String[]{String.valueOf(p.getId())});
    }

    /** Borra las de un tipo y guarda los valores nuevos (para colores, estilos y reglas a evitar). */
    public void reemplazar(long usuarioId, String tipo, List<String> valores) {
        helper.getWritableDatabase().delete("preferencia", "usuario_id = ? AND tipo = ?",
                new String[]{String.valueOf(usuarioId), tipo});
        for (String v : valores) {
            insertar(new Preferencia(usuarioId, tipo, v));
        }
    }

    /** Borra todas las preferencias de un tipo (p. ej. reiniciar lo aprendido). */
    public int eliminarPorTipo(long usuarioId, String tipo) {
        return helper.getWritableDatabase().delete("preferencia", "usuario_id = ? AND tipo = ?",
                new String[]{String.valueOf(usuarioId), tipo});
    }

    // ---------------------------------------------------------------------

    private ContentValues valores(Preferencia p) {
        ContentValues cv = new ContentValues();
        cv.put("usuario_id", p.getUsuarioId());
        cv.put("tipo", p.getTipo());
        cv.put("valor", p.getValor());
        cv.put("peso", p.getPeso());
        cv.put("contador", p.getContador());
        cv.put("actualizado", System.currentTimeMillis());
        return cv;
    }

    private List<Preferencia> consultar(String sql, String... args) {
        List<Preferencia> lista = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) {
                Preferencia p = new Preferencia();
                p.setId(c.getLong(c.getColumnIndexOrThrow("id")));
                p.setUsuarioId(c.getLong(c.getColumnIndexOrThrow("usuario_id")));
                p.setTipo(c.getString(c.getColumnIndexOrThrow("tipo")));
                p.setValor(c.getString(c.getColumnIndexOrThrow("valor")));
                p.setPeso(c.getDouble(c.getColumnIndexOrThrow("peso")));
                p.setContador(c.getInt(c.getColumnIndexOrThrow("contador")));
                p.setActualizado(c.getLong(c.getColumnIndexOrThrow("actualizado")));
                lista.add(p);
            }
        }
        return lista;
    }
}
