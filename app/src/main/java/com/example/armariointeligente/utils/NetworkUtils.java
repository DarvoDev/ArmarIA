package com.example.armariointeligente.utils;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * ¿Hay internet? Dueño: Integrante 3.
 *
 * <p>Se pregunta ANTES de hacer una petición: si no hay red, el repositorio usa la caché al
 * instante, en vez de esperar ~24 s a que Volley agote sus reintentos para decir lo mismo.
 *
 * <p>Requiere el permiso ACCESS_NETWORK_STATE (ya está en el Manifest).
 */
public final class NetworkUtils {

    private NetworkUtils() {
    }

    /**
     * true si el teléfono tiene una red activa con acceso a internet (Wi-Fi, datos móviles…).
     * En modo avión o sin red devuelve false.
     *
     * <p>No garantiza que el servidor responda (puede estar caído): eso lo detecta Volley.
     */
    public static boolean hayConexion(Context context) {
        ConnectivityManager cm =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;

        Network red = cm.getActiveNetwork();          // la red que está usando el teléfono
        if (red == null) return false;                 // modo avión o sin Wi-Fi ni datos

        NetworkCapabilities capacidades = cm.getNetworkCapabilities(red);
        return capacidades != null
                && capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
