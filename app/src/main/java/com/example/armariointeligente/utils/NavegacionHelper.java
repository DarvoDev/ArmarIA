package com.example.armariointeligente.utils;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import com.example.armariointeligente.R;
import com.example.armariointeligente.activities.AgregarPrendaActivity;
import com.example.armariointeligente.activities.GuardarropaActivity;
import com.example.armariointeligente.activities.HistorialActivity;
import com.example.armariointeligente.activities.MainActivity;
import com.example.armariointeligente.activities.PerfilActivity;

/**
 * Barra de navegación inferior (layout_bottom_nav).
 * Uso en onCreate: {@code NavegacionHelper.configurar(this, Constantes.TAB_PERFIL);}
 */
public final class NavegacionHelper {

    private NavegacionHelper() {
    }

    public static void configurar(Activity activity, int tabActiva) {
        int[] ids = {R.id.navInicio, R.id.navGuardarropa, R.id.navAgregar,
                R.id.navHistorial, R.id.navPerfil};
        Class<?>[] destinos = {MainActivity.class, GuardarropaActivity.class,
                AgregarPrendaActivity.class, HistorialActivity.class, PerfilActivity.class};

        for (int i = 0; i < ids.length; i++) {
            View item = activity.findViewById(ids[i]);
            if (item == null) continue;

            item.setSelected(i == tabActiva);
            final int tab = i;
            item.setOnClickListener(v -> {
                if (tab == tabActiva) return;
                Intent intent = new Intent(activity, destinos[tab]);
                if (tab != Constantes.TAB_AGREGAR) {
                    // Las pestañas principales no se apilan: se reutiliza la que ya exista
                    intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                }
                activity.startActivity(intent);
                activity.overridePendingTransition(0, 0);
            });
        }
    }
}
