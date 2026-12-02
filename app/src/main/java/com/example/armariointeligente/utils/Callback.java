package com.example.armariointeligente.utils;

/**
 * Respuesta de una operación en segundo plano (SQLite o Volley).
 * Siempre se llama en el hilo principal.
 */
public interface Callback<T> {

    void onExito(T resultado);

    void onError(String mensaje);
}
