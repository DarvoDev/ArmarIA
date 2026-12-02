package com.example.armariointeligente.network;

import android.content.Context;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.Volley;

/** Una sola cola de Volley para toda la app. */
public class VolleySingleton {

    private static VolleySingleton instancia;
    private final RequestQueue cola;

    private VolleySingleton(Context context) {
        cola = Volley.newRequestQueue(context.getApplicationContext());
    }

    public static synchronized VolleySingleton getInstance(Context context) {
        if (instancia == null) {
            instancia = new VolleySingleton(context);
        }
        return instancia;
    }

    public RequestQueue getCola() {
        return cola;
    }

    public <T> void agregar(Request<T> request) {
        cola.add(request);
    }
}
