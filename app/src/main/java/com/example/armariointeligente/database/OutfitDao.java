package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.utils.Constantes;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Acceso a las tablas {@code outfit} y {@code outfit_prenda}. Dueño: Integrante 4.
 *
 * <p>CRUD completo usando consultas parametrizadas, cierre seguro de {@link Cursor}
 * y transacciones al guardar o modificar un outfit junto con sus piezas.
 * Métodos síncronos: llamarlos siempre desde {@code DbExecutor}.
 */
public class OutfitDao {

    private final DBHelper helper;

    public OutfitDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

    // =====================================================================
    // Contratos entre módulos (firmas fijas — no modificar)
    // =====================================================================

    /**
     * Contrato (lo usa 1). Outfits del usuario, más recientes primero.
     *
     * @param filtro una de Constantes.FILTRO_*
     * @param mes    1..12, o 0 para todos los meses
     * @param anio   año del mes (se ignora si mes = 0)
     */
    public List<Outfit> listarHistorial(long usuarioId, String filtro, int mes, int anio) {
        StringBuilder sql = new StringBuilder("SELECT * FROM outfit WHERE usuario_id = ?");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(usuarioId));

        if (Constantes.FILTRO_FAVORITOS.equals(filtro)) {
            sql.append(" AND favorito = 1");
        } else if (Constantes.FILTRO_MODIFICADOS.equals(filtro)) {
            sql.append(" AND origen = ?");
            args.add(Constantes.ORIGEN_MODIFICADO);
        } else if (Constantes.FILTRO_GENERADOS_IA.equals(filtro)) {
            sql.append(" AND origen = ?");
            args.add(Constantes.ORIGEN_IA);
        } else if (Constantes.FILTRO_DESCARTADOS.equals(filtro)) {
            sql.append(" AND estado = ?");
            args.add(Constantes.OUTFIT_DESCARTADO);
        } else {
            sql.append(" AND estado <> ?"); // RECIENTES
            args.add(Constantes.OUTFIT_DESCARTADO);
        }

        if (mes >= 1 && mes <= 12) {
            Calendar cal = Calendar.getInstance();
            cal.clear();
            cal.set(anio, mes - 1, 1);
            long desde = cal.getTimeInMillis();
            cal.add(Calendar.MONTH, 1);
            long hasta = cal.getTimeInMillis();
            sql.append(" AND fecha >= ? AND fecha < ?");
            args.add(String.valueOf(desde));
            args.add(String.valueOf(hasta));
        }
        sql.append(" ORDER BY fecha DESC, id DESC");

        List<Outfit> lista = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                lista.add(leer(c));
            }
        }
        return lista;
    }

    /** Contrato (lo usa 1). Outfit con sus piezas (sin la Prenda llena), o null. */
    public Outfit obtenerConPiezas(long outfitId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Outfit o = null;
        try (Cursor c = db.rawQuery(
                "SELECT * FROM outfit WHERE id = ?",
                new String[]{String.valueOf(outfitId)})) {
            if (c.moveToFirst()) {
                o = leer(c);
            }
        }
        if (o == null) {
            return null;
        }
        cargarPiezas(db, o);
        return o;
    }

    /** Contrato (lo usa 1). */
    public void marcarFavorito(long outfitId, boolean fav) {
        ContentValues cv = new ContentValues();
        cv.put("favorito", fav ? 1 : 0);
        helper.getWritableDatabase().update(
                "outfit",
                cv,
                "id = ?",
                new String[]{String.valueOf(outfitId)});
    }

    /** Contrato (lo usa 1). Borra el outfit; sus piezas y cambios se borran en cascada. */
    public void eliminar(long outfitId) {
        helper.getWritableDatabase().delete(
                "outfit",
                "id = ?",
                new String[]{String.valueOf(outfitId)});
    }

    /** Contrato (lo usa 1). Total de outfits del usuario. */
    public int contar(long usuarioId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM outfit WHERE usuario_id = ?",
                new String[]{String.valueOf(usuarioId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Contrato (lo usa 2). Los outfits PROPUESTO / ELEGIDO que usan la prenda pasan a DESACTUALIZADO. */
    public void marcarDesactualizadosPorPrenda(long prendaId) {
        helper.getWritableDatabase().execSQL(
                "UPDATE outfit SET estado = ? WHERE estado IN (?, ?) "
                        + "AND id IN (SELECT outfit_id FROM outfit_prenda WHERE prenda_id = ?)",
                new Object[]{
                        Constantes.OUTFIT_DESACTUALIZADO,
                        Constantes.OUTFIT_PROPUESTO,
                        Constantes.OUTFIT_ELEGIDO,
                        prendaId
                });
    }

    // =====================================================================
    // Métodos del módulo Motor de Outfits (Integrante 4)
    // =====================================================================

    /**
     * Inserta un outfit y todas sus piezas ({@code outfit_prenda}) dentro de una transacción.
     *
     * @return id generado del outfit, o {@code -1} si falla.
     */
    public long insertar(Outfit outfit) {
        if (outfit == null) {
            return -1;
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            long outfitId = db.insert("outfit", null, valoresOutfit(outfit));
            if (outfitId == -1) {
                return -1;
            }
            outfit.setId(outfitId);

            List<PiezaOutfit> piezas = outfit.getPiezas();
            if (piezas != null) {
                for (PiezaOutfit pieza : piezas) {
                    if (pieza == null || pieza.getPrendaId() <= 0
                            || pieza.getRol() == null || pieza.getRol().trim().isEmpty()) {
                        continue;
                    }
                    ContentValues cvPieza = new ContentValues();
                    cvPieza.put("outfit_id", outfitId);
                    cvPieza.put("prenda_id", pieza.getPrendaId());
                    cvPieza.put("rol", pieza.getRol().trim());
                    long res = db.insertWithOnConflict(
                            "outfit_prenda", null, cvPieza, SQLiteDatabase.CONFLICT_REPLACE);
                    if (res == -1) {
                        return -1;
                    }
                    pieza.setOutfitId(outfitId);
                }
            }

            db.setTransactionSuccessful();
            return outfitId;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Actualiza los campos generales de un outfit existente (sin tocar sus piezas).
     *
     * @return filas afectadas.
     */
    public int actualizar(Outfit outfit) {
        if (outfit == null || outfit.getId() <= 0) {
            return 0;
        }
        return helper.getWritableDatabase().update(
                "outfit",
                valoresOutfit(outfit),
                "id = ?",
                new String[]{String.valueOf(outfit.getId())});
    }

    /**
     * Sustituye la prenda asignada a un {@code rol} en {@code outfit_prenda},
     * marca el outfit con {@code origen = 'MODIFICADO'} e incrementa {@code version} en 1,
     * todo dentro de una transacción.
     *
     * @return {@code true} si se aplicó el cambio, {@code false} si el outfit no existe o falla.
     */
    public boolean actualizarPieza(long outfitId, String rol, long nuevaPrendaId) {
        if (outfitId <= 0 || nuevaPrendaId <= 0 || rol == null || rol.trim().isEmpty()) {
            return false;
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!existeOutfit(db, outfitId)) {
                return false;
            }

            ContentValues cvPieza = new ContentValues();
            cvPieza.put("outfit_id", outfitId);
            cvPieza.put("prenda_id", nuevaPrendaId);
            cvPieza.put("rol", rol.trim());
            long res = db.insertWithOnConflict(
                    "outfit_prenda", null, cvPieza, SQLiteDatabase.CONFLICT_REPLACE);
            if (res == -1) {
                return false;
            }

            db.execSQL(
                    "UPDATE outfit SET origen = ?, version = version + 1 WHERE id = ?",
                    new Object[]{Constantes.ORIGEN_MODIFICADO, outfitId});

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Actualiza el {@code estado} del outfit (p. ej. PROPUESTO, ELEGIDO, USADO,
     * DESCARTADO o DESACTUALIZADO).
     *
     * @return filas afectadas.
     */
    public int actualizarEstado(long outfitId, String nuevoEstado) {
        if (outfitId <= 0 || nuevoEstado == null || nuevoEstado.trim().isEmpty()) {
            return 0;
        }
        ContentValues cv = new ContentValues();
        cv.put("estado", nuevoEstado.trim());
        return helper.getWritableDatabase().update(
                "outfit",
                cv,
                "id = ?",
                new String[]{String.valueOf(outfitId)});
    }

    /**
     * Lista los outfits no descartados del usuario correspondientes al día de {@code fechaMillis},
     * incluyendo sus piezas (sin el objeto {@code Prenda} lleno).
     * Los outfits {@code ELEGIDO} aparecen primero y luego ordenados por puntuación descendente.
     */
    public List<Outfit> listarDelDia(long usuarioId, long fechaMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(fechaMillis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long inicioDia = cal.getTimeInMillis();
        cal.add(Calendar.DAY_OF_MONTH, 1);
        long finDia = cal.getTimeInMillis();

        String sql = "SELECT * FROM outfit "
                + "WHERE usuario_id = ? AND fecha >= ? AND fecha < ? AND estado <> ? "
                + "ORDER BY CASE "
                + "WHEN estado = ? THEN 0 "
                + "WHEN estado = ? THEN 2 "
                + "ELSE 1 END, puntuacion DESC, id DESC";
        String[] args = new String[]{
                String.valueOf(usuarioId),
                String.valueOf(inicioDia),
                String.valueOf(finDia),
                Constantes.OUTFIT_DESCARTADO,
                Constantes.OUTFIT_ELEGIDO,
                Constantes.OUTFIT_DESACTUALIZADO
        };

        List<Outfit> lista = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                lista.add(leer(c));
            }
        }
        for (Outfit o : lista) {
            cargarPiezas(db, o);
        }
        return lista;
    }

    /** Conveniencia: lista los outfits activos del día actual. */
    public List<Outfit> listarDelDia(long usuarioId) {
        return listarDelDia(usuarioId, System.currentTimeMillis());
    }

    // =====================================================================
    // Helpers internos
    // =====================================================================

    private ContentValues valoresOutfit(Outfit outfit) {
        ContentValues cv = new ContentValues();
        cv.put("usuario_id", outfit.getUsuarioId());
        cv.put("nombre", outfit.getNombre());
        cv.put("fecha", outfit.getFecha() > 0 ? outfit.getFecha() : System.currentTimeMillis());
        cv.put("estado", outfit.getEstado() != null ? outfit.getEstado() : Constantes.OUTFIT_PROPUESTO);
        cv.put("origen", outfit.getOrigen() != null ? outfit.getOrigen() : Constantes.ORIGEN_IA);
        cv.put("puntuacion", outfit.getPuntuacion());
        cv.put("razon", outfit.getRazon());
        cv.put("favorito", outfit.isFavorito() ? 1 : 0);
        cv.put("version", outfit.getVersion() > 0 ? outfit.getVersion() : 1);
        if (outfit.getClimaId() > 0) {
            cv.put("clima_id", outfit.getClimaId());
        } else {
            cv.putNull("clima_id");
        }
        if (outfit.getEventoId() > 0) {
            cv.put("evento_id", outfit.getEventoId());
        } else {
            cv.putNull("evento_id");
        }
        return cv;
    }

    private boolean existeOutfit(SQLiteDatabase db, long outfitId) {
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM outfit WHERE id = ?",
                new String[]{String.valueOf(outfitId)})) {
            return c.moveToFirst();
        }
    }

    private void cargarPiezas(SQLiteDatabase db, Outfit outfit) {
        List<PiezaOutfit> piezas = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT prenda_id, rol FROM outfit_prenda WHERE outfit_id = ?",
                new String[]{String.valueOf(outfit.getId())})) {
            int idxPrenda = c.getColumnIndexOrThrow("prenda_id");
            int idxRol = c.getColumnIndexOrThrow("rol");
            while (c.moveToNext()) {
                PiezaOutfit p = new PiezaOutfit(c.getLong(idxPrenda), c.getString(idxRol));
                p.setOutfitId(outfit.getId());
                piezas.add(p);
            }
        }
        outfit.setPiezas(piezas);
    }

    private Outfit leer(Cursor c) {
        Outfit o = new Outfit();
        o.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        o.setUsuarioId(c.getLong(c.getColumnIndexOrThrow("usuario_id")));
        o.setNombre(c.getString(c.getColumnIndexOrThrow("nombre")));
        o.setFecha(c.getLong(c.getColumnIndexOrThrow("fecha")));
        o.setEstado(c.getString(c.getColumnIndexOrThrow("estado")));
        o.setOrigen(c.getString(c.getColumnIndexOrThrow("origen")));
        o.setPuntuacion(c.getDouble(c.getColumnIndexOrThrow("puntuacion")));
        o.setRazon(c.getString(c.getColumnIndexOrThrow("razon")));
        o.setFavorito(c.getInt(c.getColumnIndexOrThrow("favorito")) == 1);
        o.setVersion(c.getInt(c.getColumnIndexOrThrow("version")));
        int idxClima = c.getColumnIndexOrThrow("clima_id");
        o.setClimaId(c.isNull(idxClima) ? 0 : c.getLong(idxClima));
        int idxEvento = c.getColumnIndexOrThrow("evento_id");
        o.setEventoId(c.isNull(idxEvento) ? 0 : c.getLong(idxEvento));
        return o;
    }
}
