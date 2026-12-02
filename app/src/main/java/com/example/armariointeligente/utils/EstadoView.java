package com.example.armariointeligente.utils;

import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.armariointeligente.R;

/**
 * Controla el include layout_estado (cargando, vacío o error).
 * Uso: {@code EstadoView estado = new EstadoView(findViewById(R.id.estadoHistorial));}
 */
public class EstadoView {

    private final View raiz;
    private final ProgressBar progress;
    private final ImageView imagen;
    private final TextView titulo;
    private final TextView mensaje;
    private final Button accion;

    public EstadoView(View raiz) {
        this.raiz = raiz;
        progress = raiz.findViewById(R.id.progressEstado);
        imagen = raiz.findViewById(R.id.imgEstado);
        titulo = raiz.findViewById(R.id.txtEstadoTitulo);
        mensaje = raiz.findViewById(R.id.txtEstadoMensaje);
        accion = raiz.findViewById(R.id.btnEstadoAccion);
    }

    public void mostrarCargando() {
        raiz.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        imagen.setVisibility(View.GONE);
        titulo.setVisibility(View.GONE);
        mensaje.setVisibility(View.GONE);
        accion.setVisibility(View.GONE);
    }

    public void mostrarVacio(String tituloTxt, String mensajeTxt) {
        mostrarTextos(tituloTxt, mensajeTxt);
        accion.setVisibility(View.GONE);
    }

    /** @param reintentar acción del botón; si es null el botón se oculta. */
    public void mostrarError(String mensajeTxt, Runnable reintentar) {
        mostrarTextos(raiz.getContext().getString(R.string.cuenta_error_titulo), mensajeTxt);
        if (reintentar != null) {
            accion.setVisibility(View.VISIBLE);
            accion.setOnClickListener(v -> reintentar.run());
        } else {
            accion.setVisibility(View.GONE);
        }
    }

    public void ocultar() {
        raiz.setVisibility(View.GONE);
    }

    private void mostrarTextos(String tituloTxt, String mensajeTxt) {
        raiz.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        imagen.setVisibility(View.VISIBLE);
        titulo.setVisibility(View.VISIBLE);
        mensaje.setVisibility(View.VISIBLE);
        titulo.setText(tituloTxt);
        mensaje.setText(mensajeTxt);
    }
}
