package com.example.armariointeligente.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.text.TextUtils;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.models.Prenda;

import java.io.File;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    /** "Abrigo / Blazer"; si el tipo dice lo mismo que la categoría ("Calzado"), solo una vez. */
    public static String tipoCompleto(Context ctx, Prenda p) {
        String categoria = categoria(ctx, p.getCategoria());
        String tipo = p.getTipo();
        if (tipo == null || tipo.trim().isEmpty() || sinAcentos(tipo).equals(sinAcentos(categoria))) {
            return categoria;
        }
        return categoria + " / " + tipo;
    }

    /** Círculo de color de 14 dp para poner junto a un texto (setCompoundDrawables…). */
    public static android.graphics.drawable.Drawable muestraColor(Context ctx, int color) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density)),
                androidx.core.content.ContextCompat.getColor(ctx, R.color.divisor));
        int tam = Math.round(14 * ctx.getResources().getDisplayMetrics().density);
        d.setSize(tam, tam);
        d.setBounds(0, 0, tam, tam);
        return d;
    }

    /** "Primavera / Verano" a partir de "PRIMAVERA,VERANO". Acepta valores con o sin ñ. */
    public static String temporadas(Context ctx, Prenda p) {
        List<String> textos = new ArrayList<>();
        for (String t : p.getTemporadasLista()) {
            String clave = sinAcentos(t);
            if (clave.equals("PRIMAVERA")) textos.add(ctx.getString(R.string.temporada_primavera));
            else if (clave.equals("VERANO")) textos.add(ctx.getString(R.string.temporada_verano));
            else if (clave.equals("OTONO")) textos.add(ctx.getString(R.string.temporada_otono));
            else if (clave.equals("INVIERNO")) textos.add(ctx.getString(R.string.temporada_invierno));
            else if (clave.startsWith("TODO")) textos.add(ctx.getString(R.string.temporada_todo_anio));
            else textos.add(t);
        }
        return textos.isEmpty() ? ctx.getString(R.string.prendas_sin_dato) : TextUtils.join(" / ", textos);
    }

    /** "Casual · Formal" a partir de "CASUAL,FORMAL". */
    public static String ocasiones(Context ctx, Prenda p) {
        List<String> textos = new ArrayList<>();
        for (String o : p.getOcasionesLista()) {
            String clave = sinAcentos(o);
            if (clave.equals("CASUAL")) textos.add(ctx.getString(R.string.ocasion_casual));
            else if (clave.equals("TRABAJO") || clave.equals(Constantes.CODIGO_SMART)) textos.add(ctx.getString(R.string.ocasion_trabajo));
            else if (clave.equals("FORMAL")) textos.add(ctx.getString(R.string.ocasion_formal));
            else if (clave.equals("DEPORTE")) textos.add(ctx.getString(R.string.ocasion_deporte));
            else if (clave.equals("FIESTA")) textos.add(ctx.getString(R.string.ocasion_fiesta));
            else textos.add(o);
        }
        return textos.isEmpty() ? ctx.getString(R.string.prendas_sin_dato) : TextUtils.join(" · ", textos);
    }

    /** "Medio · No apta para lluvia". */
    public static String abrigoYLluvia(Context ctx, Prenda p) {
        int nivel;
        if (p.getNivelAbrigo() >= 3) nivel = R.string.abrigo_alto;
        else if (p.getNivelAbrigo() == 2) nivel = R.string.abrigo_medio;
        else nivel = R.string.abrigo_ligero;
        return ctx.getString(nivel) + " · " + ctx.getString(
                p.isAptaLluvia() ? R.string.prendas_apta_lluvia : R.string.prendas_no_apta_lluvia);
    }

    /** Color de la prenda (o gris si el hex no es válido). */
    public static int colorDe(Prenda p) {
        try {
            if (p.getColorHex() != null) return Color.parseColor(p.getColorHex());
        } catch (IllegalArgumentException ignored) {
            // hex inválido
        }
        return Color.GRAY;
    }

    private static String sinAcentos(String texto) {
        return Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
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
        img.setImageTintList(ColorStateList.valueOf(colorDe(p)));
    }
}
