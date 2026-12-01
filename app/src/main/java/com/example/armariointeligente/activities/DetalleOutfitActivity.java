package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Detalle de un outfit del historial.
 * Layout: activity_detalle_outfit.xml
 *
 * Pendiente (lógica):
 * - Recibir el id del outfit por Intent.
 * - Mostrar piezas, clima y evento con los que se generó y la razón.
 * - Llenar rvCambios con el historial de cambios (CambioAdapter).
 * - Repetir outfit (btnRepetirOutfit) o eliminarlo (btnEliminarOutfit).
 */
public class DetalleOutfitActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_outfit);
    }
}
