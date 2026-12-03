package com.example.armariointeligente.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.PrendaFormato;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarjetas del guardarropa (item_prenda) en la cuadrícula de 2 columnas. Dueño: Integrante 2.
 */
public class PrendaAdapter extends RecyclerView.Adapter<PrendaAdapter.VH> {

    public interface Listener {
        void onAbrir(Prenda prenda);

        void onFavorito(Prenda prenda, int posicion);
    }

    private final Listener listener;
    private final List<Prenda> prendas = new ArrayList<>();

    public PrendaAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setPrendas(List<Prenda> nuevas) {
        prendas.clear();
        prendas.addAll(nuevas);
        notifyDataSetChanged();
    }

    /** Refresca una sola tarjeta (p. ej. al cambiar el favorito). */
    public void actualizar(int posicion) {
        if (posicion >= 0 && posicion < prendas.size()) notifyItemChanged(posicion);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_prenda, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Prenda p = prendas.get(position);
        Context ctx = h.itemView.getContext();

        PrendaFormato.pintarImagen(h.img, p);
        h.txtCategoria.setText(PrendaFormato.categoria(ctx, p.getCategoria()));
        PrendaFormato.pintarEstado(h.txtEstado, p.getEstado());
        h.txtNombre.setText(p.getNombre());
        h.txtDetalle.setText(PrendaFormato.detalle(p));
        h.txtUsos.setText(PrendaFormato.usos(ctx, p.getVecesUsada()));
        h.txtTemporada.setText(PrendaFormato.temperatura(ctx, p.getNivelAbrigo()));

        h.btnFavorito.setImageResource(p.isFavorita() ? R.drawable.ic_favorito : R.drawable.ic_favorito_borde);
        h.btnFavorito.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx,
                p.isFavorita() ? R.color.coral : R.color.texto_secundario)));

        h.itemView.setOnClickListener(v -> listener.onAbrir(p));
        h.btnFavorito.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onFavorito(prendas.get(pos), pos);
        });
    }

    @Override
    public int getItemCount() {
        return prendas.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView img, btnFavorito;
        final TextView txtCategoria, txtEstado, txtNombre, txtDetalle, txtUsos, txtTemporada;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.imgPrenda);
            btnFavorito = v.findViewById(R.id.btnFavoritoPrenda);
            txtCategoria = v.findViewById(R.id.txtCategoriaPrenda);
            txtEstado = v.findViewById(R.id.txtEstadoPrenda);
            txtNombre = v.findViewById(R.id.txtNombrePrenda);
            txtDetalle = v.findViewById(R.id.txtDetallePrenda);
            txtUsos = v.findViewById(R.id.txtUsosPrenda);
            txtTemporada = v.findViewById(R.id.txtTemporadaPrenda);
        }
    }
}
