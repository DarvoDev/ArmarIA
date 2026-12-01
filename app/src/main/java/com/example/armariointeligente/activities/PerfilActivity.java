package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Perfil del usuario y ajustes.
 * Layout: activity_perfil.xml
 *
 * Pendiente (lógica):
 * - Mostrar datos del usuario, estadísticas y preferencias.
 * - Mostrar lo aprendido de las decisiones del usuario.
 * - Estado de los servicios de clima y calendario; btnSincronizarAhora.
 * - btnEditarPreferencias -> EditarPreferenciasActivity; btnCerrarSesion.
 * - Navegación inferior (layout_bottom_nav).
 */
public class PerfilActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_perfil);
    }
}
