package com.example.armariointeligente.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.BuildConfig;
import com.example.armariointeligente.R;
import com.example.armariointeligente.database.DatosDemo;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.repository.ContextoRepository;
import com.example.armariointeligente.repository.OutfitRepository;
import com.example.armariointeligente.repository.ResultadoSync;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.NetworkUtils;
import com.example.armariointeligente.utils.SessionManager;

/**
 * Pantalla de arranque. Dueño: Integrante 1.
 * Layout: activity_splash.xml
 *
 * Revisa si hay sesión guardada y abre Inicio o Login.
 * Con sesión, antes de abrir Inicio precarga clima y agenda (sección "Precarga", Integrante 3).
 */
public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "SplashActivity";
    private static final long ESPERA_MINIMA = 800; // ms, para que se vea el logo

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean abierto; // Inicio se abre UNA vez: por la red o por el tope, lo que llegue primero

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        long inicio = System.currentTimeMillis();
        DbExecutor.ejecutar(() -> {
            // Los datos de prueba solo existen en la versión debug
            if (BuildConfig.DEBUG) DatosDemo.cargarSiHaceFalta(this);

            SessionManager sesion = new SessionManager(this);
            long usuarioId = sesion.getUsuarioId();
            boolean sesionValida = sesion.haySesion()
                    && new UsuarioDao(this).obtener(usuarioId) != null;
            if (!sesionValida) sesion.cerrarSesion();

            long faltante = Math.max(0, ESPERA_MINIMA - (System.currentTimeMillis() - inicio));
            try {
                Thread.sleep(faltante);
            } catch (InterruptedException ignored) {
            }
            DbExecutor.enUi(() -> {
                if (sesionValida) precargarYAbrirInicio(usuarioId);
                else abrir(LoginActivity.class);
            });
        });
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void abrir(Class<?> destino) {
        if (abierto || isFinishing() || isDestroyed()) return; // ya se abrió, o el usuario salió
        abierto = true;
        handler.removeCallbacksAndMessages(null);
        startActivity(new Intent(this, destino));
        finish();
    }

    // =====================================================================
    // Precarga de clima y agenda. Integrante 3.
    // =====================================================================

    /** Lo más que se espera a la red DESPUÉS del logo. Con red mala, Inicio abre con lo guardado. */
    private static final long TOPE_PRECARGA = 2500;

    /**
     * Sincroniza clima y calendario y abre Inicio con lo que llegue primero: el fin de la
     * sincronización o el tope de espera. Si se acaba el tiempo, la sincronización SIGUE en
     * segundo plano y deja todo guardado en SQLite para la próxima vez que Inicio cargue.
     */
    private void precargarYAbrirInicio(long usuarioId) {
        if (!NetworkUtils.hayConexion(this)) { // sin red no hay nada que esperar
            abrir(MainActivity.class);
            return;
        }
        handler.postDelayed(() -> abrir(MainActivity.class), TOPE_PRECARGA);

        // Contexto de la APLICACIÓN: esta pantalla se cierra antes de que la red termine.
        Context app = getApplicationContext();
        new ContextoRepository(app).sincronizar(usuarioId, new Callback<ResultadoSync>() {
            @Override
            public void onExito(ResultadoSync r) {
                if (r.hayCambios()) {
                    // Se encola en DbExecutor ANTES de que Inicio pida sus datos (es un solo
                    // hilo, en orden), así que Inicio ya ve los outfits revisados.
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
                abrir(MainActivity.class); // si ya se abrió por el tope, no hace nada
            }

            @Override
            public void onError(String mensaje) { // sincronizar nunca lo llama; por si acaso
                abrir(MainActivity.class);
            }
        });
    }
}
