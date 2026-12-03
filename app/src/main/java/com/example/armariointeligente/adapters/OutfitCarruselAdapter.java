package com.example.armariointeligente.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Adapter del carrusel horizontal de outfits en Inicio ({@code item_outfit_carrusel.xml}).
 * Dueño: Integrante 4.
 */
public class OutfitCarruselAdapter extends RecyclerView.Adapter<OutfitCarruselAdapter.VH> {

    public interface Listener {
        void onFavoritoClick(Outfit outfit);

        void onCambiarPiezaClick(Outfit outfit, String rol);

        default void onOutfitClick(Outfit outfit) {
        }
    }

    private final List<Outfit> outfits = new ArrayList<>();
    private final Listener listener;
    private Clima climaContexto;
    private Evento eventoContexto;

    public OutfitCarruselAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setOutfits(List<Outfit> nuevos) {
        outfits.clear();
        if (nuevos != null) {
            outfits.addAll(nuevos);
        }
        notifyDataSetChanged();
    }

    /** Contexto opcional del día para enriquecer las etiquetas de match y uso sugerido. */
    public void setContexto(Clima clima, Evento evento) {
        this.climaContexto = clima;
        this.eventoContexto = evento;
        notifyDataSetChanged();
    }

    /** Actualiza un outfit específico en la lista (p. ej. tras marcar favorito o cambiar pieza). */
    public void actualizarOutfit(Outfit actualizado) {
        if (actualizado == null) return;
        for (int i = 0; i < outfits.size(); i++) {
            if (outfits.get(i).getId() == actualizado.getId()) {
                outfits.set(i, actualizado);
                notifyItemChanged(i);
                return;
            }
        }
    }

    public Outfit getOutfitEn(int posicion) {
        if (posicion < 0 || posicion >= outfits.size()) {
            return null;
        }
        return outfits.get(posicion);
    }

    public List<Outfit> getOutfits() {
        return Collections.unmodifiableList(outfits);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_outfit_carrusel, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Outfit outfit = outfits.get(position);
        Context ctx = h.itemView.getContext();

        String etiqueta = etiquetaEstado(ctx, outfit);
        h.txtNumeroLook.setText(ctx.getString(
                R.string.outfits_numero_look, position + 1, outfits.size(), etiqueta));

        String nombre = (outfit.getNombre() != null && !outfit.getNombre().trim().isEmpty())
                ? outfit.getNombre().trim()
                : ctx.getString(R.string.outfits_nombre_defecto, position + 1);
        h.txtNombreOutfit.setText(nombre);

        h.btnFavoritoOutfit.setImageResource(
                outfit.isFavorito() ? R.drawable.ic_favorito : R.drawable.ic_favorito_borde);

        int match = (int) Math.max(0, Math.min(100, Math.round(outfit.getPuntuacion())));
        String resumenCtx = construirResumenContexto();
        if (resumenCtx.isEmpty()) {
            h.txtMatch.setText(ctx.getString(R.string.outfits_match_solo, match));
        } else {
            h.txtMatch.setText(ctx.getString(R.string.outfits_match_con_contexto, match, resumenCtx));
        }

        // Piezas del outfit (2x2)
        vincularPieza(h.piezaSuperior, outfit.getPieza(Constantes.ROL_SUPERIOR), outfit, Constantes.ROL_SUPERIOR);
        vincularPieza(h.piezaCapa, outfit.getPieza(Constantes.ROL_CAPA), outfit, Constantes.ROL_CAPA);
        vincularPieza(h.piezaInferior, outfit.getPieza(Constantes.ROL_INFERIOR), outfit, Constantes.ROL_INFERIOR);
        vincularPieza(h.piezaCalzado, outfit.getPieza(Constantes.ROL_CALZADO), outfit, Constantes.ROL_CALZADO);

        // Explicación generada
        if (outfit.getRazon() != null && !outfit.getRazon().trim().isEmpty()) {
            h.txtRazonOutfit.setVisibility(View.VISIBLE);
            h.txtRazonOutfit.setText(outfit.getRazon().trim());
        } else {
            h.txtRazonOutfit.setVisibility(View.GONE);
        }

        // Pie de tarjeta: cantidad de prendas y uso sugerido
        int totalPiezas = outfit.getPiezas() != null ? outfit.getPiezas().size() : 0;
        if (totalPiezas == 1) {
            h.txtCantidadPrendas.setText(R.string.outfits_una_prenda);
        } else {
            h.txtCantidadPrendas.setText(ctx.getString(R.string.outfits_cantidad_prendas, totalPiezas));
        }

        if (eventoContexto != null && eventoContexto.getTitulo() != null
                && !eventoContexto.getTitulo().trim().isEmpty()) {
            h.txtUsoSugerido.setText(ctx.getString(
                    R.string.outfits_uso_sugerido_evento, eventoContexto.getTitulo().trim()));
        } else if (climaContexto != null) {
            h.txtUsoSugerido.setText(R.string.outfits_uso_sugerido_clima);
        } else {
            h.txtUsoSugerido.setText(R.string.outfits_uso_sugerido_dia);
        }

        // Listeners
        h.btnFavoritoOutfit.setOnClickListener(v -> {
            if (listener != null) {
                listener.onFavoritoClick(outfit);
            }
        });
        h.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onOutfitClick(outfit);
            }
        });
    }

    @Override
    public int getItemCount() {
        return outfits.size();
    }

    private void vincularPieza(View contenedor, PiezaOutfit pieza, Outfit outfit, String rol) {
        if (pieza == null) {
            contenedor.setVisibility(View.GONE);
            return;
        }
        contenedor.setVisibility(View.VISIBLE);

        Context ctx = contenedor.getContext();
        ImageView imgPieza = contenedor.findViewById(R.id.imgPieza);
        TextView txtCategoria = contenedor.findViewById(R.id.txtCategoriaPieza);
        ImageView btnCambiar = contenedor.findViewById(R.id.btnCambiarPieza);
        TextView txtNombre = contenedor.findViewById(R.id.txtNombrePieza);
        TextView txtDetalle = contenedor.findViewById(R.id.txtDetallePieza);

        Prenda prenda = pieza.getPrenda();
        txtCategoria.setText(etiquetaRol(ctx, rol, prenda));

        if (prenda != null) {
            String nombre = (prenda.getNombre() != null && !prenda.getNombre().trim().isEmpty())
                    ? prenda.getNombre().trim()
                    : ctx.getString(R.string.outfits_prenda_sin_datos, pieza.getPrendaId());
            txtNombre.setText(nombre);
            txtDetalle.setText(construirDetallePrenda(prenda));
        } else {
            txtNombre.setText(ctx.getString(R.string.outfits_prenda_sin_datos, pieza.getPrendaId()));
            txtDetalle.setText("");
        }

        pintarPrenda(imgPieza, prenda, 20);

        btnCambiar.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCambiarPiezaClick(outfit, rol);
            }
        });
    }

    private String construirResumenContexto() {
        StringBuilder sb = new StringBuilder();
        if (eventoContexto != null && eventoContexto.getTitulo() != null
                && !eventoContexto.getTitulo().trim().isEmpty()) {
            sb.append(eventoContexto.getTitulo().trim());
        }
        if (climaContexto != null) {
            if (sb.length() > 0) sb.append(" + ");
            sb.append(Math.round(climaContexto.getTemperatura())).append("°C");
        }
        return sb.toString();
    }

    private static String etiquetaEstado(Context ctx, Outfit outfit) {
        if (Constantes.OUTFIT_ELEGIDO.equals(outfit.getEstado())) {
            return ctx.getString(R.string.outfits_etiqueta_elegido);
        }
        if (Constantes.OUTFIT_DESACTUALIZADO.equals(outfit.getEstado())) {
            return ctx.getString(R.string.outfits_etiqueta_desactualizado);
        }
        if (Constantes.ORIGEN_MODIFICADO.equals(outfit.getOrigen())) {
            return ctx.getString(R.string.outfits_etiqueta_modificado);
        }
        return ctx.getString(R.string.outfits_etiqueta_recomendado);
    }

    private static String etiquetaRol(Context ctx, String rol, Prenda prenda) {
        if (Constantes.ROL_SUPERIOR.equals(rol)) {
            if (prenda != null && Constantes.CAT_VESTIDO.equalsIgnoreCase(prenda.getCategoria())) {
                return ctx.getString(R.string.outfits_rol_vestido);
            }
            return ctx.getString(R.string.outfits_rol_superior);
        }
        if (Constantes.ROL_CAPA.equals(rol)) return ctx.getString(R.string.outfits_rol_capa);
        if (Constantes.ROL_INFERIOR.equals(rol)) return ctx.getString(R.string.outfits_rol_inferior);
        if (Constantes.ROL_CALZADO.equals(rol)) return ctx.getString(R.string.outfits_rol_calzado);
        if (Constantes.ROL_ACCESORIO.equals(rol)) return ctx.getString(R.string.outfits_rol_accesorio);
        return rol;
    }

    private static String construirDetallePrenda(Prenda prenda) {
        StringBuilder sb = new StringBuilder();
        if (prenda.getColor() != null && !prenda.getColor().trim().isEmpty()) {
            sb.append(prenda.getColor().trim());
        }
        if (prenda.getTipo() != null && !prenda.getTipo().trim().isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(prenda.getTipo().trim());
        }
        return sb.toString();
    }

    /**
     * Carga la foto de la prenda (sin fondo o original) si existe en disco; si no,
     * muestra el placeholder {@code ic_gancho} tintado con su color sin lanzar excepciones.
     */
    public static void pintarPrenda(ImageView img, Prenda prenda, int paddingPlaceholderDp) {
        Context ctx = img.getContext();
        float densidad = ctx.getResources().getDisplayMetrics().density;

        if (prenda != null) {
            String ruta = prenda.getRutaImagen();
            if (ruta != null && !ruta.trim().isEmpty()) {
                try {
                    File archivo = new File(ruta);
                    if (archivo.exists() && archivo.isFile()) {
                        int padFoto = Math.round(4 * densidad);
                        img.setPadding(padFoto, padFoto, padFoto, padFoto);
                        img.setImageTintList(null);
                        img.setImageURI(null);
                        img.setImageURI(Uri.fromFile(archivo));
                        if (img.getDrawable() != null) {
                            return;
                        }
                    }
                } catch (Exception ignored) {
                    // Si la ruta es inválida o corrupta, caer al placeholder seguro
                }
            }
        }

        int padPlaceholder = Math.round(paddingPlaceholderDp * densidad);
        img.setPadding(padPlaceholder, padPlaceholder, padPlaceholder, padPlaceholder);
        img.setImageResource(R.drawable.ic_gancho);

        int colorTint = ContextCompat.getColor(ctx, R.color.texto_deshabilitado);
        if (prenda != null && prenda.getColorHex() != null) {
            String hex = prenda.getColorHex().trim();
            if (!hex.isEmpty() && !"#FFFFFF".equalsIgnoreCase(hex) && !"#FFF".equalsIgnoreCase(hex)) {
                try {
                    colorTint = Color.parseColor(hex);
                } catch (IllegalArgumentException ignored) {
                    // Mantener tinte por defecto si el hex no es válido
                }
            }
        }
        img.setImageTintList(ColorStateList.valueOf(colorTint));
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView txtNumeroLook;
        final TextView txtNombreOutfit;
        final ImageView btnFavoritoOutfit;
        final TextView txtMatch;
        final View piezaSuperior;
        final View piezaCapa;
        final View piezaInferior;
        final View piezaCalzado;
        final TextView txtRazonOutfit;
        final TextView txtCantidadPrendas;
        final TextView txtUsoSugerido;

        VH(@NonNull View v) {
            super(v);
            txtNumeroLook = v.findViewById(R.id.txtNumeroLook);
            txtNombreOutfit = v.findViewById(R.id.txtNombreOutfit);
            btnFavoritoOutfit = v.findViewById(R.id.btnFavoritoOutfit);
            txtMatch = v.findViewById(R.id.txtMatch);
            piezaSuperior = v.findViewById(R.id.piezaSuperior);
            piezaCapa = v.findViewById(R.id.piezaCapa);
            piezaInferior = v.findViewById(R.id.piezaInferior);
            piezaCalzado = v.findViewById(R.id.piezaCalzado);
            txtRazonOutfit = v.findViewById(R.id.txtRazonOutfit);
            txtCantidadPrendas = v.findViewById(R.id.txtCantidadPrendas);
            txtUsoSugerido = v.findViewById(R.id.txtUsoSugerido);
        }
    }
}
