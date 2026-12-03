package com.example.armariointeligente.utils;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.armariointeligente.repository.ContextoRepository;
import com.example.armariointeligente.repository.OutfitRepository;
import com.example.armariointeligente.repository.ResultadoSync;

/**
 * Trae clima y agenda ANTES de que el usuario llegue a Inicio. Dueño: Integrante 3.
 *
 * <p>Inicio solo lee SQLite; si nadie sincroniza antes, muestra datos viejos o de otra ciudad.
 * Por eso se llama en cada puerta de entrada a Inicio:
 * <ul>
 *   <li>Splash con sesión, Login y Registro: {@link #ejecutar} (espera un poco y luego abre Inicio).</li>
 *   <li>Editar preferencias, si cambió la ciudad: {@link #enSegundoPlano} (no espera a nadie).</li>
 * </ul>
 *
 * <p>Después de sincronizar, si cambió el clima o la agenda de hoy, pide al Integrante 4 que
 * revise los outfits (mismo criterio que Perfil y Agenda).
 */
public final class PrecargaContexto {

    private static final String TAG = "PrecargaContexto";

    /** Lo más que se espera a la red. Con red mala se sigue con lo guardado. */
    public static final long TOPE_MS = 2500;

    private PrecargaContexto() {
    }

    /**
     * Sincroniza y llama a {@code continuar} con lo que pase PRIMERO: termina la sincronización
     * o se cumple el tope. Si se cumple el tope, la sincronización SIGUE en segundo plano y deja
     * todo en SQLite.
     *
     * <p>{@code continuar} corre UNA sola vez, en el hilo principal, y NO corre si el usuario ya
     * salió de la pantalla. Sin internet corre de inmediato.
     */
    public static void ejecutar(Activity pantalla, long usuarioId, Runnable continuar) {
        if (!NetworkUtils.hayConexion(pantalla)) {
            continuar.run();
            return;
        }
        Handler handler = new Handler(Looper.getMainLooper());
        boolean[] hecho = {false}; // dos caminos (red y tope): solo el primero cuenta
        Runnable unaVez = () -> {
            if (hecho[0]) return;
            hecho[0] = true;
            handler.removeCallbacksAndMessages(null);
            if (!pantalla.isFinishing() && !pantalla.isDestroyed()) continuar.run();
        };
        handler.postDelayed(unaVez, TOPE_MS);
        // Contexto de la APLICACIÓN: la pantalla se cierra antes de que la red termine.
        sincronizarYRevisar(pantalla.getApplicationContext(), usuarioId, unaVez);
    }

    /** Sincroniza sin que nadie espere (p. ej. al cambiar la ciudad en Editar preferencias). */
    public static void enSegundoPlano(Context context, long usuarioId) {
        sincronizarYRevisar(context.getApplicationContext(), usuarioId, null);
    }

    /**
     * sincronizar → si hubo cambios, reevaluar outfits → alTerminar.
     *
     * <p>La reevaluación se ENCOLA en DbExecutor antes de llamar a alTerminar. Como DbExecutor es
     * un solo hilo que ejecuta en orden, Inicio (que se abre en alTerminar) lee los outfits ya
     * revisados sin tener que esperar a nadie.
     */
    private static void sincronizarYRevisar(Context app, long usuarioId, Runnable alTerminar) {
        new ContextoRepository(app).sincronizar(usuarioId, new Callback<ResultadoSync>() {
            @Override
            public void onExito(ResultadoSync r) {
                if (r.hayCambios()) {
                    new OutfitRepository(app).reevaluarOutfitsDelDia(usuarioId,
                            r.isClimaCambio(), r.isAgendaCambio(), new Callback<Boolean>() {
                                @Override
                                public void onExito(Boolean algunoDesactualizado) {
                                }

                                @Override
                                public void onError(String mensaje) {
                                    Log.w(TAG, "No se pudieron revisar los outfits: " + mensaje);
                                }
                            });
                }
                if (alTerminar != null) alTerminar.run();
            }

            @Override
            public void onError(String mensaje) { // sincronizar nunca lo llama; por si acaso
                if (alTerminar != null) alTerminar.run();
            }
        });
    }
}
