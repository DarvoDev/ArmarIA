package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Registro de una cuenta nueva.
 * Layout: activity_registro.xml
 *
 * Pendiente (lógica):
 * - Validar nombre, correo, contraseñas iguales y ciudad.
 * - Insertar en la tabla usuario (contraseña con hash).
 * - Guardar sensibilidad térmica (rgSensibilidad).
 * - Abrir MainActivity o volver a LoginActivity.
 */
public class RegistroActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registro);
    }
}
