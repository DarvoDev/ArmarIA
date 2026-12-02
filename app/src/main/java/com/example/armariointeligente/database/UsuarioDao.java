package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.armariointeligente.models.Usuario;

/**
 * Acceso a la tabla {@code usuario}. Dueño: Integrante 1.
 * Métodos síncronos: llamarlos desde {@code DbExecutor}.
 */
public class UsuarioDao {

    private final DBHelper helper;

    public UsuarioDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    /** @return id generado, o -1 si falla (p. ej. correo repetido). */
    public long insertar(Usuario u) {
        ContentValues cv = valores(u);
        cv.put("correo", u.getCorreo().trim().toLowerCase());
        cv.put("contrasena_hash", u.getContrasenaHash());
        cv.put("fecha_registro", System.currentTimeMillis());
        return helper.getWritableDatabase().insert("usuario", null, cv);
    }

    /** Contrato (lo usan 3 y 4). @return el usuario o null si no existe. */
    public Usuario obtener(long usuarioId) {
        return buscarUno("SELECT * FROM usuario WHERE id = ?", String.valueOf(usuarioId));
    }

    /** @return el usuario con ese correo o null. */
    public Usuario obtenerPorCorreo(String correo) {
        return buscarUno("SELECT * FROM usuario WHERE correo = ?", correo.trim().toLowerCase());
    }

    public boolean existeCorreo(String correo) {
        return obtenerPorCorreo(correo) != null;
    }

    /** Actualiza nombre, ciudad, sensibilidad y switches (no el correo ni la contraseña). */
    public int actualizar(Usuario u) {
        return helper.getWritableDatabase().update("usuario", valores(u),
                "id = ?", new String[]{String.valueOf(u.getId())});
    }

    // ---------------------------------------------------------------------

    private ContentValues valores(Usuario u) {
        ContentValues cv = new ContentValues();
        cv.put("nombre", u.getNombre());
        cv.put("ciudad", u.getCiudad());
        cv.put("sensibilidad", u.getSensibilidad());
        cv.put("usar_clima", u.isUsarClima() ? 1 : 0);
        cv.put("usar_agenda", u.isUsarAgenda() ? 1 : 0);
        cv.put("aprender", u.isAprender() ? 1 : 0);
        cv.put("avisos_cambio", u.isAvisosCambio() ? 1 : 0);
        return cv;
    }

    private Usuario buscarUno(String sql, String arg) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Usuario u = null;
        try (Cursor c = db.rawQuery(sql, new String[]{arg})) {
            if (c.moveToFirst()) {
                u = new Usuario();
                u.setId(c.getLong(c.getColumnIndexOrThrow("id")));
                u.setNombre(c.getString(c.getColumnIndexOrThrow("nombre")));
                u.setCorreo(c.getString(c.getColumnIndexOrThrow("correo")));
                u.setContrasenaHash(c.getString(c.getColumnIndexOrThrow("contrasena_hash")));
                u.setCiudad(c.getString(c.getColumnIndexOrThrow("ciudad")));
                u.setSensibilidad(c.getString(c.getColumnIndexOrThrow("sensibilidad")));
                u.setUsarClima(c.getInt(c.getColumnIndexOrThrow("usar_clima")) == 1);
                u.setUsarAgenda(c.getInt(c.getColumnIndexOrThrow("usar_agenda")) == 1);
                u.setAprender(c.getInt(c.getColumnIndexOrThrow("aprender")) == 1);
                u.setAvisosCambio(c.getInt(c.getColumnIndexOrThrow("avisos_cambio")) == 1);
                u.setFechaRegistro(c.getLong(c.getColumnIndexOrThrow("fecha_registro")));
            }
        }
        return u;
    }
}
