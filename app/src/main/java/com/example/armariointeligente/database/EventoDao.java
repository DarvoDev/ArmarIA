package com.example.armariointeligente.database;

import android.content.Context;
import android.database.Cursor;

import com.example.armariointeligente.models.Evento;

/**
 * Acceso a la tabla {@code evento}. Dueño: Integrante 3.
 * FASE 0 (líder): solo el método de contrato {@link #obtener}. El Integrante 3 agrega el CRUD.
 */
public class EventoDao {

    private final DBHelper helper;

    public EventoDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    /** Contrato (lo usa 1). @return el evento o null. */
    public Evento obtener(long eventoId) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT * FROM evento WHERE id = ?", new String[]{String.valueOf(eventoId)})) {
            if (!c.moveToFirst()) return null;
            Evento e = new Evento();
            e.setId(c.getLong(c.getColumnIndexOrThrow("id")));
            e.setUsuarioId(c.getLong(c.getColumnIndexOrThrow("usuario_id")));
            e.setIdRemoto(c.getString(c.getColumnIndexOrThrow("id_remoto")));
            e.setTitulo(c.getString(c.getColumnIndexOrThrow("titulo")));
            e.setInicio(c.getLong(c.getColumnIndexOrThrow("inicio")));
            e.setFin(c.getLong(c.getColumnIndexOrThrow("fin")));
            e.setUbicacion(c.getString(c.getColumnIndexOrThrow("ubicacion")));
            e.setCodigo(c.getString(c.getColumnIndexOrThrow("codigo")));
            e.setAireLibre(c.getInt(c.getColumnIndexOrThrow("aire_libre")) == 1);
            e.setOrigen(c.getString(c.getColumnIndexOrThrow("origen")));
            e.setEstado(c.getString(c.getColumnIndexOrThrow("estado")));
            e.setActualizado(c.getLong(c.getColumnIndexOrThrow("actualizado")));
            return e;
        }
    }
}
