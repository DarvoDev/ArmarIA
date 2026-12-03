package com.example.armariointeligente.adapters;

import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.FechaUtils;
import com.example.armariointeligente.utils.TarjetasContexto;

import java.util.ArrayList;
import java.util.List;

/**
 * Lista de eventos de la Agenda (item_evento). Dueño: Integrante 3.
 *
 * <p>Solo PINTA y AVISA: no llama al repositorio. Al tocar una fila le dice a la Activity
 * qué evento fue, y ella decide (abrir el diálogo, avisar que está cancelado…).
 */
public class EventoAdapter extends RecyclerView.Adapter<EventoAdapter.VH> {

    /** Lo implementa AgendaActivity. */
    public interface Listener {
        void onEventoTocado(Evento evento);
    }

    private final List<Evento> eventos = new ArrayList<>();
    private final Listener listener;

    public EventoAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setEventos(List<Evento> nuevos) {
        eventos.clear();
        if (nuevos != null) eventos.addAll(nuevos);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return eventos.size();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_evento, parent, false);
        return new VH(v);
    }

    /**
     * Llena UNA fila. Ojo: RecyclerView REUSA las filas al hacer scroll, así que cada cosa que
     * se cambia en un caso (tachado, transparencia, visibilidad) se tiene que REGRESAR en el
     * caso contrario. Si no, una fila reciclada de un evento cancelado saldría tachada en otro.
     */
    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Evento e = eventos.get(position);
        boolean cancelado = Constantes.EVENTO_CANCELADO.equals(e.getEstado());
        boolean modificado = Constantes.EVENTO_MODIFICADO.equals(e.getEstado());

        // Horas: "12:00" y "13:00" (sin fin → se oculta)
        h.txtHoraInicio.setText(FechaUtils.hora(e.getInicio()));
        if (e.getFin() > 0) {
            h.txtHoraFin.setText(FechaUtils.hora(e.getFin()));
            h.txtHoraFin.setVisibility(View.VISIBLE);
        } else {
            h.txtHoraFin.setVisibility(View.GONE);
        }

        // Título, tachado si se canceló
        h.txtTitulo.setText(e.getTitulo());
        if (cancelado) {
            h.txtTitulo.setPaintFlags(h.txtTitulo.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            h.txtTitulo.setPaintFlags(h.txtTitulo.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        }

        // "Oficina centro · Al aire libre"
        String lugar = e.getUbicacion() != null ? e.getUbicacion().trim() : "";
        if (e.isAireLibre()) {
            String aireLibre = h.itemView.getContext().getString(R.string.contexto_evento_aire_libre);
            lugar = lugar.isEmpty() ? aireLibre : lugar + " · " + aireLibre;
        }
        h.txtUbicacion.setText(lugar);
        h.txtUbicacion.setVisibility(lugar.isEmpty() ? View.GONE : View.VISIBLE);

        // Código: pastilla con la misma etiqueta que la tarjeta de Inicio + barra de color
        h.txtCodigo.setText(TarjetasContexto.etiquetaCodigo(e.getCodigo()));
        int colorBarra = cancelado ? R.color.texto_deshabilitado : colorCodigo(e.getCodigo());
        h.barraCodigo.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(h.itemView.getContext(), colorBarra)));

        // Origen: ¿está respaldado en el calendario o solo en este teléfono?
        h.txtOrigen.setText(e.getIdRemoto() != null
                ? R.string.contexto_origen_calendario
                : R.string.contexto_origen_local);

        // Cambio detectado por la sincronización
        if (cancelado) {
            h.txtCambio.setText(R.string.contexto_evento_cancelado);
            h.txtCambio.setVisibility(View.VISIBLE);
        } else if (modificado) {
            h.txtCambio.setText(R.string.contexto_evento_modificado);
            h.txtCambio.setVisibility(View.VISIBLE);
        } else {
            h.txtCambio.setVisibility(View.GONE);
        }

        // Cancelado: la fila se ve atenuada
        h.itemView.setAlpha(cancelado ? 0.55f : 1f);

        h.itemView.setOnClickListener(v -> listener.onEventoTocado(e));
    }

    /** Barra de color por código: más formal = verde más oscuro; deporte y fiesta destacan. */
    @ColorRes
    private static int colorCodigo(String codigo) {
        if (codigo == null) return R.color.prenda_salvia;
        switch (codigo) {
            case Constantes.CODIGO_FORMAL:  return R.color.primario;
            case Constantes.CODIGO_SMART:   return R.color.primario_medio;
            case Constantes.CODIGO_DEPORTE: return R.color.prenda_celeste;
            case Constantes.CODIGO_FIESTA:  return R.color.coral_medio;
            default:                        return R.color.prenda_salvia; // CASUAL
        }
    }

    /** Guarda las vistas de una fila para no buscarlas con findViewById en cada scroll. */
    static class VH extends RecyclerView.ViewHolder {
        final TextView txtHoraInicio, txtHoraFin, txtTitulo, txtUbicacion;
        final TextView txtCodigo, txtOrigen, txtCambio;
        final View barraCodigo;

        VH(View v) {
            super(v);
            txtHoraInicio = v.findViewById(R.id.txtHoraInicio);
            txtHoraFin = v.findViewById(R.id.txtHoraFin);
            barraCodigo = v.findViewById(R.id.barraCodigo);
            txtTitulo = v.findViewById(R.id.txtTituloEvento);
            txtUbicacion = v.findViewById(R.id.txtUbicacionEvento);
            txtCodigo = v.findViewById(R.id.txtCodigoEvento);
            txtOrigen = v.findViewById(R.id.txtOrigenEvento);
            txtCambio = v.findViewById(R.id.txtCambioEvento);
        }
    }
}
