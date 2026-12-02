package com.example.armariointeligente.adapters;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.models.CambioOutfit;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.FechaUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Lista del historial de outfits (item_historial_outfit). Dueño: Integrante 1.
 * Cada fila es un {@link Item} que la Activity arma en segundo plano.
 */
public class HistorialAdapter extends RecyclerView.Adapter<HistorialAdapter.VH> {

    /** Datos ya listos para una fila (se buscan en DbExecutor, no en el adapter). */
    public static class Item {
        public Outfit outfit;
        public Clima clima;          // puede ser null
        public Evento evento;        // puede ser null
        public CambioOutfit ultimoCambio; // puede ser null
        public List<Prenda> prendas = new ArrayList<>();
    }

    public interface Listener {
        void onAbrir(Item item);

        void onFavorito(Item item);

        void onRepetir(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    public HistorialAdapter(Listener listener) {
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_historial_outfit, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        Outfit o = item.outfit;

        h.txtNombre.setText(o.getNombre() != null ? o.getNombre() : "Outfit #" + o.getId());
        h.txtFecha.setText(FechaUtils.fecha(o.getFecha()));
        h.txtEstado.setText(textoEstado(h, o.getEstado()));

        if (item.clima != null) {
            h.txtClima.setVisibility(View.VISIBLE);
            h.txtClima.setText(Math.round(item.clima.getTemperatura()) + " °C");
        } else {
            h.txtClima.setVisibility(View.GONE);
        }

        if (item.evento != null) {
            h.txtEvento.setVisibility(View.VISIBLE);
            h.txtEvento.setText(item.evento.getTitulo());
        } else {
            h.txtEvento.setVisibility(View.GONE);
        }

        // La nota solo se muestra si el usuario cambió algo
        if (item.ultimoCambio != null && Constantes.CAMBIO_SUSTITUCION.equals(item.ultimoCambio.getTipo())) {
            h.txtNota.setVisibility(View.VISIBLE);
            h.txtNota.setText(item.ultimoCambio.getDescripcion());
        } else {
            h.txtNota.setVisibility(View.GONE);
        }

        for (int i = 0; i < h.miniaturas.length; i++) {
            Prenda p = i < item.prendas.size() ? item.prendas.get(i) : null;
            h.miniaturas[i].setVisibility(p != null || i == 0 ? View.VISIBLE : View.INVISIBLE);
            pintarPrenda(h.miniaturas[i], p);
        }

        h.btnFavorito.setText(o.isFavorito() ? R.string.cuenta_quitar_favorito : R.string.historial_favorito);
        h.btnFavorito.setCompoundDrawablesRelativeWithIntrinsicBounds(
                o.isFavorito() ? R.drawable.ic_favorito_chico : R.drawable.ic_favorito_borde_chico, 0, 0, 0);

        h.card.setOnClickListener(v -> listener.onAbrir(item));
        h.btnFavorito.setOnClickListener(v -> listener.onFavorito(item));
        h.btnRepetir.setOnClickListener(v -> listener.onRepetir(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String textoEstado(VH h, String estado) {
        int res;
        if (Constantes.OUTFIT_DESCARTADO.equals(estado)) res = R.string.cuenta_estado_descartado;
        else if (Constantes.OUTFIT_DESACTUALIZADO.equals(estado)) res = R.string.cuenta_estado_desactualizado;
        else if (Constantes.OUTFIT_USADO.equals(estado)) res = R.string.cuenta_estado_pasado;
        else res = R.string.cuenta_estado_actual;
        return h.itemView.getContext().getString(res);
    }

    /**
     * Muestra la foto de la prenda si existe; si no, el gancho pintado con el color de la prenda.
     * También lo usa DetalleOutfitActivity.
     */
    public static void pintarPrenda(ImageView img, Prenda p) {
        if (p == null) return;
        String ruta = p.getRutaImagen();
        if (ruta != null && new File(ruta).exists()) {
            img.setImageTintList(null);
            img.setImageURI(Uri.fromFile(new File(ruta)));
            return;
        }
        img.setImageResource(R.drawable.ic_gancho);
        try {
            img.setImageTintList(ColorStateList.valueOf(Color.parseColor(p.getColorHex())));
        } catch (Exception ignored) {
            // sin color válido: se queda el tinte por defecto
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        final View card;
        final TextView txtEstado, txtClima, txtNombre, txtFecha, txtEvento, txtNota, btnFavorito, btnRepetir;
        final ImageView[] miniaturas;

        VH(View v) {
            super(v);
            card = v.findViewById(R.id.cardHistorial);
            txtEstado = v.findViewById(R.id.txtEstadoOutfit);
            txtClima = v.findViewById(R.id.txtClimaOutfit);
            txtNombre = v.findViewById(R.id.txtNombreOutfit);
            txtFecha = v.findViewById(R.id.txtFechaOutfit);
            txtEvento = v.findViewById(R.id.txtEventoOutfit);
            txtNota = v.findViewById(R.id.txtNotaCambio);
            btnFavorito = v.findViewById(R.id.btnFavoritoHistorial);
            btnRepetir = v.findViewById(R.id.btnRepetirLook);
            miniaturas = new ImageView[]{v.findViewById(R.id.imgMiniatura1), v.findViewById(R.id.imgMiniatura2),
                    v.findViewById(R.id.imgMiniatura3), v.findViewById(R.id.imgMiniatura4)};
        }
    }
}
