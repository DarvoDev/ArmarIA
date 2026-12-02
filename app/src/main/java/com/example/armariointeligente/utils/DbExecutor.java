package com.example.armariointeligente.utils;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hilo de fondo para SQLite y un Handler para volver al hilo principal.
 *
 * <pre>
 * DbExecutor.ejecutar(() -> {
 *     Usuario u = new UsuarioDao(this).obtener(id);   // hilo de fondo
 *     DbExecutor.enUi(() -> mostrar(u));               // hilo principal
 * });
 * </pre>
 */
public final class DbExecutor {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private DbExecutor() {
    }

    /** Ejecuta la tarea en el hilo de base de datos. */
    public static void ejecutar(Runnable tarea) {
        EXECUTOR.execute(tarea);
    }

    /** Ejecuta la tarea en el hilo principal (para tocar la UI). */
    public static void enUi(Runnable tarea) {
        UI.post(tarea);
    }
}
