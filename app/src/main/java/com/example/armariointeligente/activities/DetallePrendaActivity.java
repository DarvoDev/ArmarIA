package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Detalle de una prenda.
 * Layout: activity_detalle_prenda.xml
 *
 * Pendiente (lógica):
 * - Recibir el id de la prenda por Intent y mostrar sus datos.
 * - Mostrar métricas de uso y combinaciones (rvCombinaciones).
 * - btnEditar -> AgregarPrendaActivity en modo edición.
 * - btnEliminarPrenda -> confirmar y borrar.
 * - btnCrearOutfit -> generar outfit a partir de esta prenda.
 */
public class DetallePrendaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_prenda);
    }
}
