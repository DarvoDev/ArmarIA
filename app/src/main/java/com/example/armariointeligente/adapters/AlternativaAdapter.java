package com.example.armariointeligente.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.logic.GeneradorOutfits;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter de alternativas compatibles para sustituir una pieza ({@code item_prenda_alternativa.xml}).
 * Marca la tarjeta seleccionada con {@code setSelected(true)} y muestra {@code imgSeleccionada}.
 * Dueño: Integrante 4.
 */
public class AlternativaAdapter extends RecyclerView.Adapter<AlternativaAdapter.VH> {

    public interface Listener {
        /** Notifica la prenda elegida, o {@code null} cuando se limpia la selección. */
        void onSeleccionCambio(Prenda prendaSeleccionada);
    }

    private final List<Prenda> alternativas = new ArrayList<>();
    private final Map<Long, Integer> matchPorPrenda = new HashMap<>();
    private final Listener listener;

    private int posicionSeleccionada = RecyclerView.NO_POSITION;
    private String criterioActual = Constantes.CRITERIO_MISMO_ESTILO;

    public AlternativaAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setAlternativas(List<Prenda> nuevas, String criterio) {
        setAlternativas(nuevas, criterio, null);
    }

    public void setAlternativas(List<Prenda> nuevas, String criterio, Map<Long, Integer> porcentajesMatch) {
        alternativas.clear();
        if (nuevas != null) {
            alternativas.addAll(nuevas);
        }
        matchPorPrenda.clear();
        if (porcentajesMatch != null) {
            matchPorPrenda.putAll(porcentajesMatch);
        }
        criterioActual = criterio != null ? criterio : Constantes.CRITERIO_MISMO_ESTILO;
        posicionSeleccionada = RecyclerView.NO_POSITION;
        notifyDataSetChanged();
        if (listener != null) {
            listener.onSeleccionCambio(null);
        }
    }

    public Prenda getPrendaSeleccionada() {
        if (posicionSeleccionada < 0 || posicionSeleccionada >= alternativas.size()) {
            return null;
        }
        return alternativas.get(posicionSeleccionada);
    }

    public void limpiarSeleccion() {
        int anterior = posicionSeleccionada;
        posicionSeleccionada = RecyclerView.NO_POSITION;
        if (anterior != RecyclerView.NO_POSITION) {
            notifyItemChanged(anterior);
        }
        if (listener != null) {
            listener.onSeleccionCambio(null);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_prenda_alternativa, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Prenda prenda = alternativas.get(position);
        Context ctx = h.itemView.getContext();
        boolean seleccionada = (position == posicionSeleccionada);

        h.itemView.setSelected(seleccionada);
        h.imgSeleccionada.setVisibility(seleccionada ? View.VISIBLE : View.INVISIBLE);

        Integer match = matchPorPrenda.get(prenda.getId());
        h.txtBeneficio.setText(textoBeneficio(ctx, criterioActual, match));

        OutfitCarruselAdapter.pintarPrenda(h.imgAlternativa, prenda, 28);

        h.txtEtiquetaAlternativa.setText(position == 0
                ? R.string.outfits_etiqueta_recomendada
                : R.string.outfits_etiqueta_compatible);

        String nombre = (prenda.getNombre() != null && !prenda.getNombre().trim().isEmpty())
                ? prenda.getNombre().trim()
                : ctx.getString(R.string.outfits_prenda_sin_datos, prenda.getId());
        h.txtNombreAlternativa.setText(nombre);
        h.txtDetalleAlternativa.setText(construirDetalle(ctx, prenda, match));

        h.itemView.setOnClickListener(v -> {
            int posActual = h.getBindingAdapterPosition();
            if (posActual == RecyclerView.NO_POSITION) return;

            int anterior = posicionSeleccionada;
            if (anterior == posActual) {
                // Ya está seleccionada: asegurar notificación consistente
                if (listener != null) {
                    listener.onSeleccionCambio(alternativas.get(posActual));
                }
                return;
            }
            posicionSeleccionada = posActual;
            if (anterior != RecyclerView.NO_POSITION) {
                notifyItemChanged(anterior);
            }
            notifyItemChanged(posActual);
            if (listener != null) {
                listener.onSeleccionCambio(alternativas.get(posActual));
            }
        });
    }

    @Override
    public int getItemCount() {
        return alternativas.size();
    }

    private static String textoBeneficio(Context ctx, String criterio, Integer match) {
        if (Constantes.CRITERIO_MAS_FRESCO.equals(criterio)) {
            return ctx.getString(R.string.outfits_beneficio_mas_fresco);
        }
        if (Constantes.CRITERIO_MAS_ABRIGADO.equals(criterio)) {
            return ctx.getString(R.string.outfits_beneficio_mas_abrigado);
        }
        if (GeneradorOutfits.CRITERIO_NEUTROS.equals(criterio)) {
            return ctx.getString(R.string.outfits_beneficio_neutro);
        }
        if (Constantes.CRITERIO_MAS_FORMAL.equals(criterio)) {
            return ctx.getString(R.string.outfits_beneficio_mas_formal);
        }
        if (match != null) {
            return ctx.getString(R.string.outfits_match_solo, match);
        }
        return ctx.getString(R.string.outfits_beneficio_mismo_estilo);
    }

    private static String construirDetalle(Context ctx, Prenda prenda, Integer match) {
        StringBuilder sb = new StringBuilder();
        if (prenda.getMaterial() != null && !prenda.getMaterial().trim().isEmpty()) {
            sb.append(prenda.getMaterial().trim());
        } else if (prenda.getColor() != null && !prenda.getColor().trim().isEmpty()) {
            sb.append(prenda.getColor().trim());
        }

        String usos;
        if (prenda.getVecesUsada() <= 0) {
            usos = ctx.getString(R.string.outfits_usos_nunca);
        } else if (prenda.getVecesUsada() == 1) {
            usos = ctx.getString(R.string.outfits_usos_uno);
        } else {
            usos = ctx.getString(R.string.outfits_usos_varios, prenda.getVecesUsada());
        }
        if (sb.length() > 0) sb.append(" · ");
        sb.append(usos);

        if (match != null) {
            sb.append(" · ").append(ctx.getString(R.string.outfits_match_solo, match));
        }
        return sb.toString();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView txtBeneficio;
        final ImageView imgSeleccionada;
        final ImageView imgAlternativa;
        final TextView txtEtiquetaAlternativa;
        final TextView txtNombreAlternativa;
        final TextView txtDetalleAlternativa;

        VH(@NonNull View v) {
            super(v);
            txtBeneficio = v.findViewById(R.id.txtBeneficio);
            imgSeleccionada = v.findViewById(R.id.imgSeleccionada);
            imgAlternativa = v.findViewById(R.id.imgAlternativa);
            txtEtiquetaAlternativa = v.findViewById(R.id.txtEtiquetaAlternativa);
            txtNombreAlternativa = v.findViewById(R.id.txtNombreAlternativa);
            txtDetalleAlternativa = v.findViewById(R.id.txtDetalleAlternativa);
        }
    }
}
