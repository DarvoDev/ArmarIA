package com.example.armariointeligente.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.models.Prenda;

import java.io.File;

/**
 * Textos y vistas de una prenda que se repiten en el guardarropa y en el detalle.
 * Dueño: Integrante 2.
 */
public final class PrendaFormato {

    private PrendaFormato() {
    }

    /** Nombre corto de la categoría para la pastilla de la tarjeta. */
    public static String categoria(Context ctx, String categoria) {
        if (Constantes.CAT_SUPERIOR.equals(categoria)) return ctx.getString(R.string.prendas_cat_superior);
        if (Constantes.CAT_INFERIOR.equals(categoria)) return ctx.getString(R.string.prendas_cat_inferior);
        if (Constantes.CAT_VESTIDO.equals(categoria)) return ctx.getString(R.string.prendas_cat_vestido);
        if (Constantes.CAT_ABRIGO.equals(categoria)) return ctx.getString(R.string.prendas_cat_abrigo);
        if (Constantes.CAT_CALZADO.equals(categoria)) return ctx.getString(R.string.prendas_cat_calzado);
        if (Constantes.CAT_ACCESORIO.equals(categoria)) return ctx.getString(R.string.prendas_cat_accesorio);
        return categoria == null ? "" : categoria;
    }

    public static String estado(Context ctx, String estado) {
        if (Constantes.PRENDA_LAVANDERIA.equals(estado)) return ctx.getString(R.string.prendas_estado_lavanderia);
        if (Constantes.PRENDA_PRESTADA.equals(estado)) return ctx.getString(R.string.prendas_estado_prestada);
        if (PrendaDao.ESTADO_ELIMINADA.equals(estado)) return ctx.getString(R.string.prendas_estado_eliminada);
        return ctx.getString(R.string.prendas_estado_disponible);
    }

    /** Pinta la pastilla de estado: verde disponible, gris lavandería, coral prestada. */
    public static void pintarEstado(TextView pill, String estado) {
        pill.setText(estado(pill.getContext(), estado));
        int fondo;
        int punto;
        if (Constantes.PRENDA_LAVANDERIA.equals(estado)) {
            fondo = R.drawable.bg_pill_gris;
            punto = R.drawable.bg_punto_gris;
        } else if (Constantes.PRENDA_PRESTADA.equals(estado) || PrendaDao.ESTADO_ELIMINADA.equals(estado)) {
            fondo = R.drawable.bg_pill_coral;
            punto = R.drawable.bg_punto_gris;
        } else {
            fondo = R.drawable.bg_pill_primario;
            punto = R.drawable.bg_punto_primario;
        }
        pill.setBackgroundResource(fondo);
        pill.setCompoundDrawablesRelativeWithIntrinsicBounds(punto, 0, 0, 0);
    }

    /**
     * Temperatura ideal según el nivel de abrigo y los umbrales de ReglasClima
     * (15 °C y 22 °C): ligero sirve de templado a calor, abrigador para frío.
     */
    public static String temperatura(Context ctx, int nivelAbrigo) {
        if (nivelAbrigo >= 3) return ctx.getString(R.string.prendas_temp_abrigador);
        if (nivelAbrigo == 2) return ctx.getString(R.string.prendas_temp_medio);
        return ctx.getString(R.string.prendas_temp_ligero);
    }

    public static String usos(Context ctx, int veces) {
        if (veces <= 0) return ctx.getString(R.string.prendas_nunca_usada);
        return ctx.getResources().getQuantityString(R.plurals.prendas_usada_veces, veces, veces);
    }

    /** "Color · material" (o lo que haya de los dos). */
    public static String detalle(Prenda p) {
        StringBuilder sb = new StringBuilder();
        if (p.getColor() != null && !p.getColor().isEmpty()) sb.append(p.getColor());
        String extra = p.getMaterial() != null && !p.getMaterial().isEmpty() ? p.getMaterial() : p.getMarca();
        if (extra != null && !extra.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(extra);
        }
        return sb.toString();
    }

    /**
     * Muestra la foto (sin fondo si existe). Si no hay foto, el gancho pintado con el color
     * de la prenda.
     */
    public static void pintarImagen(ImageView img, Prenda p) {
        String ruta = p.getRutaImagen();
        if (ruta != null && new File(ruta).exists()) {
            img.setImageTintList(null);
            img.setImageURI(Uri.fromFile(new File(ruta)));
            return;
        }
        img.setImageResource(R.drawable.ic_gancho);
        int tinte = Color.GRAY;
        try {
            if (p.getColorHex() != null) tinte = Color.parseColor(p.getColorHex());
        } catch (IllegalArgumentException ignored) {
            // hex inválido: gris
        }
        img.setImageTintList(ColorStateList.valueOf(tinte));
    }
}
