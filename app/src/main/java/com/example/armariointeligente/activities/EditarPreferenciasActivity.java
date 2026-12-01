package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Edición de perfil y preferencias.
 * Layout: activity_editar_preferencias.xml
 *
 * Pendiente (lógica):
 * - Cargar y guardar nombre, ciudad y sensibilidad térmica.
 * - Guardar colores, estilos y reglas a evitar (tabla preferencia).
 * - Guardar los switches del generador (clima, agenda, aprender, avisos).
 */
public class EditarPreferenciasActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_editar_preferencias);
    }
}
