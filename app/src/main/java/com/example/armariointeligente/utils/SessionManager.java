package com.example.armariointeligente.utils;

import android.content.Context;
import android.content.SharedPreferences;

/** Guarda en SharedPreferences el id del usuario con sesión iniciada. */
public class SessionManager {

    private static final String ARCHIVO = "sesion";
    private static final String CLAVE_USUARIO = "usuario_id";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE);
    }

    public void guardarUsuario(long usuarioId) {
        prefs.edit().putLong(CLAVE_USUARIO, usuarioId).apply();
    }

    /** @return id del usuario o -1 si no hay sesión. */
    public long getUsuarioId() {
        return prefs.getLong(CLAVE_USUARIO, -1);
    }

    public boolean haySesion() {
        return getUsuarioId() != -1;
    }

    public void cerrarSesion() {
        prefs.edit().remove(CLAVE_USUARIO).apply();
    }
}
