package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.armariointeligente.models.Evento;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Acceso a la tabla {@code evento}. Dueño: Integrante 3.
 *
 * <p>Aquí viven TODOS los eventos del usuario, vengan de donde vengan:
 * <ul>
 *   <li>{@code origen = MANUAL}: los creó el usuario en el diálogo (id_remoto = null).</li>
 *   <li>{@code origen = CALENDARIO}: llegaron del servicio mock por Volley (id_remoto = id del servidor).</li>
 * </ul>
 * La UI siempre lee de esta tabla (cache-first), así la agenda funciona sin conexión.
 *
 * <p>Métodos síncronos: llamarlos desde {@code DbExecutor}, nunca en el hilo principal.
 */
public class EventoDao {

    private static final long UN_DIA = 24L * 60 * 60 * 1000;

    private final DBHelper helper;

    public EventoDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    // =====================================================================
    // Contrato (lo usa 1)
    // =====================================================================

    /** @return el evento o null. */
    public Evento obtener(long eventoId) {
        List<Evento> lista = consultar("SELECT * FROM evento WHERE id = ?",
                String.valueOf(eventoId));
        return lista.isEmpty() ? null : lista.get(0);
    }

    // =====================================================================
    // CRUD
    // =====================================================================

    /** @return id generado, o -1 si falla. */
    public long insertar(Evento e) {
        ContentValues cv = valores(e);
        cv.put("usuario_id", e.getUsuarioId());
        return helper.getWritableDatabase().insert("evento", null, cv);
    }

    /** @return filas afectadas (1 si se actualizó). */
    public int actualizar(Evento e) {
        return helper.getWritableDatabase().update("evento", valores(e),
                "id = ?", new String[]{String.valueOf(e.getId())});
    }

    /** @return filas afectadas. Los outfits que apuntaban a él quedan con evento_id = NULL (ON DELETE SET NULL). */
    public int eliminar(long eventoId) {
        return helper.getWritableDatabase().delete("evento",
                "id = ?", new String[]{String.valueOf(eventoId)});
    }

    // =====================================================================
    // Consultas
    // =====================================================================

    /**
     * Eventos de un día (de 00:00 a 23:59), ordenados por hora de inicio.
     * Incluye los CANCELADOS para que la Agenda pueda mostrarlos tachados;
     * quien no los quiera (el generador) los filtra.
     *
     * @param fecha cualquier instante de ese día, en milisegundos.
     */
    public List<Evento> listarDelDia(long usuarioId, long fecha) {
        long desde = inicioDelDia(fecha);
        long hasta = desde + UN_DIA;
        return consultar("SELECT * FROM evento WHERE usuario_id = ? AND inicio >= ? AND inicio < ? "
                        + "ORDER BY inicio",
                String.valueOf(usuarioId), String.valueOf(desde), String.valueOf(hasta));
    }

    /** Busca el evento local que corresponde a un id del servidor. @return el evento o null. */
    public Evento obtenerPorIdRemoto(long usuarioId, String idRemoto) {
        List<Evento> lista = consultar("SELECT * FROM evento WHERE usuario_id = ? AND id_remoto = ?",
                String.valueOf(usuarioId), idRemoto);
        return lista.isEmpty() ? null : lista.get(0);
    }

    /** Todos los eventos que vinieron del calendario remoto (para detectar los que ya no existen allá). */
    public List<Evento> listarRemotos(long usuarioId) {
        return consultar("SELECT * FROM evento WHERE usuario_id = ? AND id_remoto IS NOT NULL",
                String.valueOf(usuarioId));
    }

    /**
     * Ejecuta varias operaciones como UNA sola: o se guardan todas o ninguna.
     * Si algo lanza una excepción a la mitad, SQLite deshace lo que ya se había hecho.
     * (De paso es más rápido: SQLite escribe en disco una vez al final, no en cada operación.)
     */
    public void enTransaccion(Runnable operaciones) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            operaciones.run();
            db.setTransactionSuccessful(); // "todo salió bien": confirmar al cerrar
        } finally {
            db.endTransaction();           // confirma si se marcó como exitosa; si no, deshace
        }
    }

    // =====================================================================
    // Auxiliares
    // =====================================================================

    /** Objeto Java → columnas de SQLite (sin id ni usuario_id). */
    private ContentValues valores(Evento e) {
        ContentValues cv = new ContentValues();
        cv.put("id_remoto", e.getIdRemoto());
        cv.put("titulo", e.getTitulo());
        cv.put("inicio", e.getInicio());
        if (e.getFin() > 0) cv.put("fin", e.getFin());
        else cv.putNull("fin");
        cv.put("ubicacion", e.getUbicacion());
        cv.put("codigo", e.getCodigo());
        cv.put("aire_libre", e.isAireLibre() ? 1 : 0);
        cv.put("origen", e.getOrigen());
        cv.put("estado", e.getEstado());
        cv.put("actualizado", e.getActualizado() > 0 ? e.getActualizado() : System.currentTimeMillis());
        return cv;
    }

    /** Ejecuta un SELECT y convierte cada fila en un Evento. Nunca devuelve null. */
    private List<Evento> consultar(String sql, String... args) {
        List<Evento> lista = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) {
                lista.add(leer(c));
            }
        }
        return lista;
    }

    /** Fila del cursor → objeto Java. */
    private Evento leer(Cursor c) {
        Evento e = new Evento();
        e.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        e.setUsuarioId(c.getLong(c.getColumnIndexOrThrow("usuario_id")));
        e.setIdRemoto(c.getString(c.getColumnIndexOrThrow("id_remoto")));
        e.setTitulo(c.getString(c.getColumnIndexOrThrow("titulo")));
        e.setInicio(c.getLong(c.getColumnIndexOrThrow("inicio")));
        e.setFin(c.getLong(c.getColumnIndexOrThrow("fin")));               // NULL → 0
        e.setUbicacion(c.getString(c.getColumnIndexOrThrow("ubicacion")));
        e.setCodigo(c.getString(c.getColumnIndexOrThrow("codigo")));
        e.setAireLibre(c.getInt(c.getColumnIndexOrThrow("aire_libre")) == 1);
        e.setOrigen(c.getString(c.getColumnIndexOrThrow("origen")));
        e.setEstado(c.getString(c.getColumnIndexOrThrow("estado")));
        e.setActualizado(c.getLong(c.getColumnIndexOrThrow("actualizado")));
        return e;
    }

    /** Medianoche (00:00:00.000) del día al que pertenece {@code millis}. */
    public static long inicioDelDia(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
