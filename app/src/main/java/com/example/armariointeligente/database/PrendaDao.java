package com.example.armariointeligente.database;

import android.content.Context;

import com.example.armariointeligente.models.Prenda;

import java.util.ArrayList;
import java.util.List;

/**
 * Acceso a la tabla {@code prenda}. Dueño: Integrante 2.
 *
 * <p>ESQUELETO DE FASE 0: las firmas de la sección "Contratos" ya están fijas y los demás
 * módulos pueden llamarlas desde ahora; por dentro todavía devuelven valores vacíos.
 * Nadie cambia una firma de contrato sin avisar al grupo.
 *
 * <p>Todos los métodos son síncronos y tocan SQLite: se llaman SIEMPRE desde un hilo de
 * {@code DbExecutor}, nunca desde el hilo principal.
 *
 * <p>Uso: {@code PrendaDao dao = new PrendaDao(context);}
 */
public class PrendaDao {

    private final Context appContext;

    public PrendaDao(Context context) {
        // TODO(2): obtener la BD con DBHelper.getInstance(appContext) cuando el líder suba DBHelper.
        this.appContext = context.getApplicationContext();
    }

    // =====================================================================
    // Contratos (los usan otros módulos)
    // =====================================================================

    /**
     * Prendas del usuario con {@code estado = 'DISPONIBLE'}. Usado por: Integrante 4 (generador).
     * Nunca devuelve null; lista vacía si no hay.
     */
    public List<Prenda> listarDisponibles(long usuarioId) {
        // TODO(2): SELECT * FROM prenda WHERE usuario_id = ? AND estado = 'DISPONIBLE'
        return new ArrayList<>();
    }

    /**
     * Una prenda por id. Usado por: Integrantes 1 y 4.
     *
     * @return la prenda o {@code null} si no existe (p. ej. fue eliminada).
     */
    public Prenda obtener(long prendaId) {
        // TODO(2): SELECT * FROM prenda WHERE id = ?
        return null;
    }

    /** Total de prendas del usuario (todas, sin importar el estado). Usado por: Integrante 1 (perfil). */
    public int contar(long usuarioId) {
        // TODO(2): SELECT COUNT(*) FROM prenda WHERE usuario_id = ?
        return 0;
    }

    /**
     * Registra que la prenda se usó hoy: {@code veces_usada + 1} y {@code ultimo_uso = ahora}.
     * Usado por: Integrante 4 (al elegir un outfit).
     */
    public void registrarUso(long prendaId) {
        // TODO(2): UPDATE prenda SET veces_usada = veces_usada + 1, ultimo_uso = ? WHERE id = ?
    }

    // =====================================================================
    // CRUD interno del módulo Guardarropa (solo lo usa el Integrante 2)
    // =====================================================================

    /** @return id generado, o -1 si falla. */
    public long insertar(Prenda prenda) {
        // TODO(2)
        return -1;
    }

    /** @return filas afectadas. */
    public int actualizar(Prenda prenda) {
        // TODO(2)
        return 0;
    }

    /** @return filas afectadas. Al eliminar, el módulo 2 llama además a OutfitDao.marcarDesactualizadosPorPrenda. */
    public int eliminar(long prendaId) {
        // TODO(2)
        return 0;
    }

    /** Todas las prendas del usuario, más recientes primero. */
    public List<Prenda> listar(long usuarioId) {
        // TODO(2)
        return new ArrayList<>();
    }

    public void marcarFavorita(long prendaId, boolean favorita) {
        // TODO(2)
    }

    /** @param estado DISPONIBLE | LAVANDERIA | PRESTADA */
    public void cambiarEstado(long prendaId, String estado) {
        // TODO(2)
    }
}
