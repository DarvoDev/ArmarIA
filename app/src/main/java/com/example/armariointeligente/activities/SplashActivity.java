package com.example.armariointeligente.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.BuildConfig;
import com.example.armariointeligente.R;
import com.example.armariointeligente.database.DatosDemo;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.PrecargaContexto;
import com.example.armariointeligente.utils.SessionManager;

/**
 * Pantalla de arranque. Dueño: Integrante 1.
 * Layout: activity_splash.xml
 *
 * Revisa si hay sesión guardada y abre Inicio o Login.
 * Con sesión, antes de abrir Inicio precarga clima y agenda (PrecargaContexto, Integrante 3).
 */
public class SplashActivity extends AppCompatActivity {

    private static final long ESPERA_MINIMA = 800; // ms, para que se vea el logo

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
                if (sesionValida) {
                    PrecargaContexto.ejecutar(this, usuarioId, () -> abrir(MainActivity.class));
                } else {
                    abrir(LoginActivity.class);
                }
            });
        });
    }

    private void abrir(Class<?> destino) {
        startActivity(new Intent(this, destino));
        finish();
    }
}
