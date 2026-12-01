package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Inicio de sesión con correo y contraseña.
 * Layout: activity_login.xml
 *
 * Pendiente (lógica):
 * - Validar campos etCorreo y etContrasena.
 * - Comparar con la tabla usuario (hash de contraseña).
 * - Guardar sesión y abrir MainActivity; mostrar txtErrorLogin si falla.
 * - txtIrRegistro -> RegistroActivity.
 */
public class LoginActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
    }
}
