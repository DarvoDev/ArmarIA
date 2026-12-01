package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Alta y edición de una prenda.
 * Layout: activity_agregar_prenda.xml
 *
 * Pendiente (lógica):
 * - Tomar foto o elegir de galería (btnTomarFoto / btnGaleria).
 * - Eliminar el fondo de la imagen (layoutProcesando mientras tanto).
 * - Leer clasificación: categoría, color, temporada, abrigo, lluvia, ocasión, tags.
 * - Insertar o actualizar en la tabla prenda (btnGuardarPrenda).
 */
public class AgregarPrendaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agregar_prenda);
    }
}
