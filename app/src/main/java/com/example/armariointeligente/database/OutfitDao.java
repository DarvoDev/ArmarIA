package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.utils.Constantes;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Acceso a las tablas {@code outfit} y {@code outfit_prenda}. Dueño: Integrante 4.
 *
 * <p>FASE 0 (líder): aquí solo están los métodos de contrato que usan los módulos 1 y 2,
 * con una implementación simple. El Integrante 4 agrega insertar, actualizar piezas, etc.
 * Métodos síncronos: llamarlos desde {@code DbExecutor}.
 */
public class OutfitDao {

    private final DBHelper helper;

    public OutfitDao(Context context) {
        helper = DBHelper.getInstance(context);
    }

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
            sql.append(" AND origen = 'MODIFICADO'");
        } else if (Constantes.FILTRO_GENERADOS_IA.equals(filtro)) {
            sql.append(" AND origen = 'IA'");
        } else if (Constantes.FILTRO_DESCARTADOS.equals(filtro)) {
            sql.append(" AND estado = 'DESCARTADO'");
        } else {
            sql.append(" AND estado <> 'DESCARTADO'"); // RECIENTES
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
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                lista.add(leer(c));
            }
        }
        return lista;
    }

    /** Contrato (lo usa 1). Outfit con sus piezas (sin la Prenda llena), o null. */
    public Outfit obtenerConPiezas(long outfitId) {
        Outfit o = null;
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT * FROM outfit WHERE id = ?", new String[]{String.valueOf(outfitId)})) {
            if (c.moveToFirst()) o = leer(c);
        }
        if (o == null) return null;

        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT prenda_id, rol FROM outfit_prenda WHERE outfit_id = ?",
                new String[]{String.valueOf(outfitId)})) {
            while (c.moveToNext()) {
                PiezaOutfit p = new PiezaOutfit(c.getLong(0), c.getString(1));
                p.setOutfitId(outfitId);
                o.getPiezas().add(p);
            }
        }
        return o;
    }

    /** Contrato (lo usa 1). */
    public void marcarFavorito(long outfitId, boolean fav) {
        ContentValues cv = new ContentValues();
        cv.put("favorito", fav ? 1 : 0);
        helper.getWritableDatabase().update("outfit", cv, "id = ?", new String[]{String.valueOf(outfitId)});
    }

    /** Contrato (lo usa 1). Borra el outfit; sus piezas y cambios se borran en cascada. */
    public void eliminar(long outfitId) {
        helper.getWritableDatabase().delete("outfit", "id = ?", new String[]{String.valueOf(outfitId)});
    }

    /** Contrato (lo usa 1). Total de outfits del usuario. */
    public int contar(long usuarioId) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM outfit WHERE usuario_id = ?", new String[]{String.valueOf(usuarioId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Contrato (lo usa 2). Los outfits PROPUESTO / ELEGIDO que usan la prenda pasan a DESACTUALIZADO. */
    public void marcarDesactualizadosPorPrenda(long prendaId) {
        helper.getWritableDatabase().execSQL(
                "UPDATE outfit SET estado = 'DESACTUALIZADO' WHERE estado IN ('PROPUESTO','ELEGIDO') "
                        + "AND id IN (SELECT outfit_id FROM outfit_prenda WHERE prenda_id = ?)",
                new Object[]{prendaId});
    }

    // ---------------------------------------------------------------------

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
        o.setClimaId(c.getLong(c.getColumnIndexOrThrow("clima_id")));
        o.setEventoId(c.getLong(c.getColumnIndexOrThrow("evento_id")));
        return o;
    }
}
