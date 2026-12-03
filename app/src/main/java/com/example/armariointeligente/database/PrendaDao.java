package com.example.armariointeligente.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;

import java.util.ArrayList;
import java.util.List;

/**
 * Acceso a la tabla {@code prenda}. Dueño: Integrante 2.
 *
 * <p>Métodos síncronos: llamarlos SIEMPRE desde {@code DbExecutor}, nunca desde el hilo principal.
 * Nadie cambia una firma de contrato sin avisar al grupo.
 *
 * <p><b>Borrado lógico:</b> {@link #eliminar(long)} no borra la fila, la marca con
 * {@link #ESTADO_ELIMINADA}. Así {@code outfit_prenda} (ON DELETE CASCADE) y {@code cambio_outfit}
 * conservan la referencia y el historial sigue mostrando la prenda. Las listas y el conteo
 * excluyen las eliminadas; {@link #obtener(long)} sí las devuelve.
 *
 * <p>Uso: {@code PrendaDao dao = new PrendaDao(context);}
 */
public class PrendaDao {

    /** Estado interno de una prenda borrada por el usuario (no aparece en el guardarropa). */
    public static final String ESTADO_ELIMINADA = "ELIMINADA";

    private static final String TABLA = "prenda";
    private static final String NO_ELIMINADA = "estado <> '" + ESTADO_ELIMINADA + "'";
    private static final String ORDEN = " ORDER BY fecha_registro DESC, id DESC";

    private final DBHelper helper;
    private final Context appContext;

    public PrendaDao(Context context) {
        appContext = context.getApplicationContext();
        helper = DBHelper.getInstance(appContext);
    }

    // =====================================================================
    // Contratos (los usan otros módulos)
    // =====================================================================

    /**
     * Prendas del usuario con {@code estado = 'DISPONIBLE'}. Usado por: Integrante 4 (generador).
     * Nunca devuelve null; lista vacía si no hay.
     */
    public List<Prenda> listarDisponibles(long usuarioId) {
        return buscarVarias("SELECT * FROM prenda WHERE usuario_id = ? AND estado = ?" + ORDEN,
                String.valueOf(usuarioId), Constantes.PRENDA_DISPONIBLE);
    }

    /**
     * Una prenda por id, incluso si fue eliminada (el historial la sigue mostrando).
     * Usado por: Integrantes 1 y 4.
     *
     * @return la prenda o {@code null} si no existe.
     */
    public Prenda obtener(long prendaId) {
        List<Prenda> lista = buscarVarias("SELECT * FROM prenda WHERE id = ?", String.valueOf(prendaId));
        return lista.isEmpty() ? null : lista.get(0);
    }

    /** Total de prendas del usuario en el guardarropa (sin las eliminadas). Usado por: Integrante 1. */
    public int contar(long usuarioId) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM prenda WHERE usuario_id = ? AND " + NO_ELIMINADA,
                new String[]{String.valueOf(usuarioId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * Registra que la prenda se usó: {@code veces_usada + 1} y {@code ultimo_uso = ahora}.
     * Usado por: Integrante 4 (al elegir un outfit).
     */
    public void registrarUso(long prendaId) {
        helper.getWritableDatabase().execSQL(
                "UPDATE prenda SET veces_usada = veces_usada + 1, ultimo_uso = ? WHERE id = ?",
                new Object[]{System.currentTimeMillis(), prendaId});
    }

    // =====================================================================
    // CRUD del módulo Guardarropa
    // =====================================================================

    /**
     * Inserta la prenda. Si {@code fechaRegistro} es 0 usa la fecha actual.
     *
     * @return id generado, o -1 si falla.
     */
    public long insertar(Prenda prenda) {
        ContentValues cv = valores(prenda);
        cv.put("usuario_id", prenda.getUsuarioId());
        cv.put("veces_usada", prenda.getVecesUsada());
        cv.put("ultimo_uso", prenda.getUltimoUso() == 0 ? null : prenda.getUltimoUso());
        cv.put("fecha_registro", prenda.getFechaRegistro() == 0
                ? System.currentTimeMillis() : prenda.getFechaRegistro());
        long id = helper.getWritableDatabase().insert(TABLA, null, cv);
        if (id != -1) {
            prenda.setId(id);
        }
        return id;
    }

    /**
     * Actualiza los datos editables (clasificación, fotos, estado y favorita).
     * No toca el usuario, las métricas de uso ni la fecha de registro.
     * Si la prenda deja de estar disponible, marca como desactualizados sus outfits.
     *
     * @return filas afectadas.
     */
    public int actualizar(Prenda prenda) {
        int filas = helper.getWritableDatabase().update(TABLA, valores(prenda),
                "id = ?", new String[]{String.valueOf(prenda.getId())});
        if (filas > 0 && !prenda.isDisponible()) {
            new OutfitDao(appContext).marcarDesactualizadosPorPrenda(prenda.getId());
        }
        return filas;
    }

    /**
     * Borrado lógico: marca como desactualizados los outfits PROPUESTO/ELEGIDO que la usan
     * y deja la prenda con {@link #ESTADO_ELIMINADA}.
     *
     * @return filas afectadas (1 si se eliminó).
     */
    public int eliminar(long prendaId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            new OutfitDao(appContext).marcarDesactualizadosPorPrenda(prendaId);
            ContentValues cv = new ContentValues();
            cv.put("estado", ESTADO_ELIMINADA);
            cv.put("favorita", 0);
            int filas = db.update(TABLA, cv, "id = ?", new String[]{String.valueOf(prendaId)});
            db.setTransactionSuccessful();
            return filas;
        } finally {
            db.endTransaction();
        }
    }

    /** Todas las prendas del guardarropa del usuario (sin las eliminadas), más recientes primero. */
    public List<Prenda> listar(long usuarioId) {
        return buscarVarias("SELECT * FROM prenda WHERE usuario_id = ? AND " + NO_ELIMINADA + ORDEN,
                String.valueOf(usuarioId));
    }

    /**
     * Búsqueda del guardarropa. Los parámetros null o vacíos no filtran.
     *
     * @param texto         busca en nombre, tipo, marca, color, material y etiquetas
     * @param categoria     una de {@code Constantes.CAT_*}
     * @param soloFavoritas solo las marcadas como favoritas
     */
    public List<Prenda> buscar(long usuarioId, String texto, String categoria, boolean soloFavoritas) {
        StringBuilder sql = new StringBuilder("SELECT * FROM prenda WHERE usuario_id = ? AND " + NO_ELIMINADA);
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(usuarioId));

        if (categoria != null && !categoria.isEmpty()) {
            sql.append(" AND categoria = ?");
            args.add(categoria);
        }
        if (soloFavoritas) {
            sql.append(" AND favorita = 1");
        }
        if (texto != null && !texto.trim().isEmpty()) {
            sql.append(" AND (nombre LIKE ? OR tipo LIKE ? OR marca LIKE ? OR color LIKE ?"
                    + " OR material LIKE ? OR etiquetas LIKE ?)");
            String patron = "%" + texto.trim() + "%";
            for (int i = 0; i < 6; i++) {
                args.add(patron);
            }
        }
        sql.append(ORDEN);
        return buscarVarias(sql.toString(), args.toArray(new String[0]));
    }

    public void marcarFavorita(long prendaId, boolean favorita) {
        ContentValues cv = new ContentValues();
        cv.put("favorita", favorita ? 1 : 0);
        helper.getWritableDatabase().update(TABLA, cv, "id = ?", new String[]{String.valueOf(prendaId)});
    }

    /**
     * Cambia el estado. Si deja de estar disponible, marca como desactualizados sus outfits.
     *
     * @param estado DISPONIBLE | LAVANDERIA | PRESTADA
     */
    public void cambiarEstado(long prendaId, String estado) {
        ContentValues cv = new ContentValues();
        cv.put("estado", estado);
        int filas = helper.getWritableDatabase().update(TABLA, cv,
                "id = ?", new String[]{String.valueOf(prendaId)});
        if (filas > 0 && !Constantes.PRENDA_DISPONIBLE.equals(estado)) {
            new OutfitDao(appContext).marcarDesactualizadosPorPrenda(prendaId);
        }
    }

    /**
     * Métrica del detalle: outfits en los que aparece la prenda desde {@code desde} (epoch ms),
     * sin contar los descartados. Solo lee {@code outfit} y {@code outfit_prenda}.
     */
    public int contarOutfitsDesde(long prendaId, long desde) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT COUNT(DISTINCT o.id) FROM outfit o "
                        + "JOIN outfit_prenda op ON op.outfit_id = o.id "
                        + "WHERE op.prenda_id = ? AND o.fecha >= ? AND o.estado <> ?",
                new String[]{String.valueOf(prendaId), String.valueOf(desde),
                        Constantes.OUTFIT_DESCARTADO})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    // ---------------------------------------------------------------------

    /** Columnas editables de la prenda. */
    private ContentValues valores(Prenda p) {
        ContentValues cv = new ContentValues();
        cv.put("nombre", p.getNombre());
        cv.put("categoria", p.getCategoria());
        cv.put("tipo", p.getTipo());
        cv.put("color", p.getColor());
        cv.put("color_hex", p.getColorHex());
        cv.put("temporadas", p.getTemporadas());
        cv.put("nivel_abrigo", p.getNivelAbrigo());
        cv.put("apta_lluvia", p.isAptaLluvia() ? 1 : 0);
        cv.put("ocasiones", p.getOcasiones());
        cv.put("marca", p.getMarca());
        cv.put("material", p.getMaterial());
        cv.put("etiquetas", p.getEtiquetas());
        cv.put("ruta_original", p.getRutaOriginal());
        cv.put("ruta_sin_fondo", p.getRutaSinFondo());
        cv.put("estado", p.getEstado() == null ? Constantes.PRENDA_DISPONIBLE : p.getEstado());
        cv.put("favorita", p.isFavorita() ? 1 : 0);
        return cv;
    }

    private List<Prenda> buscarVarias(String sql, String... args) {
        List<Prenda> lista = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) {
                lista.add(leer(c));
            }
        }
        return lista;
    }

    private Prenda leer(Cursor c) {
        Prenda p = new Prenda();
        p.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        p.setUsuarioId(c.getLong(c.getColumnIndexOrThrow("usuario_id")));
        p.setNombre(c.getString(c.getColumnIndexOrThrow("nombre")));
        p.setCategoria(c.getString(c.getColumnIndexOrThrow("categoria")));
        p.setTipo(c.getString(c.getColumnIndexOrThrow("tipo")));
        p.setColor(c.getString(c.getColumnIndexOrThrow("color")));
        p.setColorHex(c.getString(c.getColumnIndexOrThrow("color_hex")));
        p.setTemporadas(c.getString(c.getColumnIndexOrThrow("temporadas")));
        p.setNivelAbrigo(c.getInt(c.getColumnIndexOrThrow("nivel_abrigo")));
        p.setAptaLluvia(c.getInt(c.getColumnIndexOrThrow("apta_lluvia")) == 1);
        p.setOcasiones(c.getString(c.getColumnIndexOrThrow("ocasiones")));
        p.setMarca(c.getString(c.getColumnIndexOrThrow("marca")));
        p.setMaterial(c.getString(c.getColumnIndexOrThrow("material")));
        p.setEtiquetas(c.getString(c.getColumnIndexOrThrow("etiquetas")));
        p.setRutaOriginal(c.getString(c.getColumnIndexOrThrow("ruta_original")));
        p.setRutaSinFondo(c.getString(c.getColumnIndexOrThrow("ruta_sin_fondo")));
        p.setEstado(c.getString(c.getColumnIndexOrThrow("estado")));
        p.setFavorita(c.getInt(c.getColumnIndexOrThrow("favorita")) == 1);
        p.setVecesUsada(c.getInt(c.getColumnIndexOrThrow("veces_usada")));
        int idxUltimo = c.getColumnIndexOrThrow("ultimo_uso");
        p.setUltimoUso(c.isNull(idxUltimo) ? 0 : c.getLong(idxUltimo));
        p.setFechaRegistro(c.getLong(c.getColumnIndexOrThrow("fecha_registro")));
        return p;
    }
}
