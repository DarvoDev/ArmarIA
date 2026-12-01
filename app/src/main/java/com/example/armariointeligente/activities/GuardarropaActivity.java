package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Catálogo del guardarropa digital.
 * Layout: activity_guardarropa.xml
 *
 * Pendiente (lógica):
 * - Cargar prendas del usuario en rvPrendas (PrendaAdapter).
 * - Buscar (etBuscar) y filtrar por categoría (chipGroupCategorias).
 * - btnFiltros -> bottom sheet de filtros.
 * - Abrir DetallePrendaActivity al tocar una prenda.
 */
public class GuardarropaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guardarropa);
    }
}
