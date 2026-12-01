package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.armariointeligente.R;

/**
 * Inicio: clima, agenda del día y carrusel de outfits.
 * Layout: activity_main.xml
 *
 * Pendiente (lógica):
 * - Mostrar clima (cardClima) y próximo evento (cardAgenda).
 * - Generar outfits y llenar rvOutfits (OutfitCarruselAdapter).
 * - Abrir el bottom sheet de cambiar prenda desde btnCambiarPieza.
 * - Mostrar layoutAvisoCambio / layoutAvisoSinConexion cuando aplique.
 * - Navegación inferior (layout_bottom_nav).
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        // Respeta las barras del sistema (este layout no usa fitsSystemWindows)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }
}
