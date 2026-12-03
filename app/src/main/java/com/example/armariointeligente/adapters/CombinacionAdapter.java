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
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.PrendaFormato;

import java.util.ArrayList;
import java.util.List;

/**
 * Combinaciones recomendadas en el detalle de prenda (item_combinacion), en una fila horizontal.
 * Dueño: Integrante 2.
 */
public class CombinacionAdapter extends RecyclerView.Adapter<CombinacionAdapter.VH> {

    /** Una prenda combinable con su afinidad (0..1) respecto a la prenda del detalle. */
    public static class Item {
        public final Prenda prenda;
        public final double afinidad;

        public Item(Prenda prenda, double afinidad) {
            this.prenda = prenda;
            this.afinidad = afinidad;
        }
    }

    public interface Listener {
        void onAbrir(Prenda prenda);
    }

    private final Listener listener;
    private final List<Item> items = new ArrayList<>();

    public CombinacionAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Item> nuevos) {
        items.clear();
        items.addAll(nuevos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_combinacion, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        Context ctx = h.itemView.getContext();
        PrendaFormato.pintarImagen(h.img, item.prenda);
        h.txtCategoria.setText(PrendaFormato.categoria(ctx, item.prenda.getCategoria()));
        h.txtNombre.setText(item.prenda.getNombre());
        h.txtMatch.setText(ctx.getString(R.string.prendas_match, (int) Math.round(item.afinidad * 100)));
        h.itemView.setOnClickListener(v -> listener.onAbrir(item.prenda));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView img;
        final TextView txtCategoria, txtNombre, txtMatch;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.imgCombinacion);
            txtCategoria = v.findViewById(R.id.txtCategoriaCombinacion);
            txtNombre = v.findViewById(R.id.txtNombreCombinacion);
            txtMatch = v.findViewById(R.id.txtMatchCombinacion);
        }
    }
}
