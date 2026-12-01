package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Historial de outfits (línea de tiempo).
 * Layout: activity_historial.xml
 *
 * Pendiente (lógica):
 * - Cargar outfits por mes en rvHistorial (HistorialAdapter).
 * - Filtrar por chipGroupHistorial (recientes, favoritos, modificados...).
 * - Abrir DetalleOutfitActivity al tocar un outfit.
 * - Navegación inferior (layout_bottom_nav).
 */
public class HistorialActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial);
    }
}
