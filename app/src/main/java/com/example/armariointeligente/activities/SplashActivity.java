package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Pantalla de arranque.
 * Layout: activity_splash.xml
 *
 * Pendiente (lógica):
 * - Revisar si hay una sesión guardada (SessionManager).
 * - Precargar clima y agenda (Volley -> SQLite).
 * - Ir a LoginActivity o a MainActivity.
 */
public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
    }
}
