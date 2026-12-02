package com.example.armariointeligente.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.models.CambioOutfit;
import com.example.armariointeligente.utils.FechaUtils;

import java.util.ArrayList;
import java.util.List;

/** Línea de tiempo de cambios de un outfit (item_cambio_historial). Dueño: Integrante 1. */
public class CambioAdapter extends RecyclerView.Adapter<CambioAdapter.VH> {

    private final List<CambioOutfit> cambios = new ArrayList<>();

    public void setCambios(List<CambioOutfit> nuevos) {
        cambios.clear();
        cambios.addAll(nuevos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cambio_historial, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CambioOutfit c = cambios.get(position);
        h.txtTipo.setText(nombreTipo(c.getTipo()));
        h.txtFecha.setText(FechaUtils.fechaHora(c.getFecha()));
        h.txtDescripcion.setText(c.getDescripcion());

        // Pastillas "antes → después" solo cuando se sustituyó una prenda
        if (c.getNombreAntes() != null || c.getNombreDespues() != null) {
            h.layoutAntesDespues.setVisibility(View.VISIBLE);
            h.txtAntes.setText(c.getNombreAntes() != null ? c.getNombreAntes() : "—");
            h.txtDespues.setText(c.getNombreDespues() != null ? c.getNombreDespues() : "—");
        } else {
            h.layoutAntesDespues.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return cambios.size();
    }

    private static String nombreTipo(String tipo) {
        if (tipo == null) return "";
        switch (tipo) {
            case "GENERADO": return "Generado por IA";
            case "SUSTITUCION": return "Prenda sustituida";
            case "CLIMA_CAMBIO": return "Cambió el clima";
            case "AGENDA_CAMBIO": return "Cambió la agenda";
            case "ELEGIDO": return "Elegido";
            case "DESCARTADO": return "Descartado";
            default: return tipo;
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView txtTipo, txtFecha, txtDescripcion, txtAntes, txtDespues;
        final View layoutAntesDespues;

        VH(View v) {
            super(v);
            txtTipo = v.findViewById(R.id.txtTipoCambio);
            txtFecha = v.findViewById(R.id.txtFechaCambio);
            txtDescripcion = v.findViewById(R.id.txtDescripcionCambio);
            layoutAntesDespues = v.findViewById(R.id.layoutAntesDespues);
            txtAntes = v.findViewById(R.id.txtAntes);
            txtDespues = v.findViewById(R.id.txtDespues);
        }
    }
}
