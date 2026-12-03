package com.example.armariointeligente.fragments;

import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.example.armariointeligente.R;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.utils.Constantes;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Calendar;
import java.util.Locale;

/**
 * Formulario para crear o editar un evento (dialog_evento). Dueño: Integrante 3.
 *
 * <p>Es solo el FORMULARIO: valida y entrega un Evento a su Activity, que es quien llama al
 * repositorio. La Activity debe implementar {@link Listener}.
 *
 * <p>Es un DialogFragment (no un AlertDialog suelto) para que sobreviva a la rotación: Android lo
 * destruye y lo vuelve a crear solo. Por eso los datos de entrada van en un Bundle (argumentos)
 * y no en el constructor: al recrearlo, Android usa el constructor vacío y le devuelve el Bundle.
 *
 * <p>Uso: {@code EventoDialog.nuevo(dia).show(getSupportFragmentManager(), "evento");}
 */
public class EventoDialog extends DialogFragment {

    /** Lo implementa la Activity que abre el diálogo (AgendaActivity). */
    public interface Listener {
        void onGuardarEvento(Evento evento);

        void onEliminarEvento(Evento evento);
    }

    // Claves del Bundle de argumentos
    private static final String ARG_DIA = "dia";
    private static final String ARG_ID = "id";
    private static final String ARG_USUARIO = "usuario_id";
    private static final String ARG_ID_REMOTO = "id_remoto";
    private static final String ARG_TITULO = "titulo";
    private static final String ARG_INICIO = "inicio";
    private static final String ARG_FIN = "fin";
    private static final String ARG_UBICACION = "ubicacion";
    private static final String ARG_CODIGO = "codigo";
    private static final String ARG_AIRE_LIBRE = "aire_libre";
    private static final String ARG_ORIGEN = "origen";
    private static final String ARG_ACTUALIZADO = "actualizado";

    // Claves del estado que se guarda al rotar
    private static final String ESTADO_MIN_INICIO = "min_inicio";
    private static final String ESTADO_MIN_FIN = "min_fin";

    private static final int SIN_HORA = -1;

    private Listener listener;

    private EditText etTitulo, etHoraInicio, etHoraFin, etUbicacion;
    private ChipGroup chipGroupCodigo;
    private MaterialSwitch switchAireLibre;

    /** Horas elegidas como "minutos desde la medianoche" (18:30 → 1110). SIN_HORA = no elegida. */
    private int minInicio = SIN_HORA;
    private int minFin = SIN_HORA;

    // =====================================================================
    // Cómo se crea: los datos viajan en el Bundle
    // =====================================================================

    /** Diálogo vacío para crear un evento en el día {@code dia} (cualquier instante de ese día). */
    public static EventoDialog nuevo(long dia) {
        Bundle args = new Bundle();
        args.putLong(ARG_DIA, dia);
        return conArgumentos(args);
    }

    /** Diálogo precargado para editar {@code evento}. */
    public static EventoDialog editar(Evento evento) {
        Bundle args = new Bundle();
        args.putLong(ARG_DIA, evento.getInicio());
        args.putLong(ARG_ID, evento.getId());
        args.putLong(ARG_USUARIO, evento.getUsuarioId());
        args.putString(ARG_ID_REMOTO, evento.getIdRemoto());
        args.putString(ARG_TITULO, evento.getTitulo());
        args.putLong(ARG_INICIO, evento.getInicio());
        args.putLong(ARG_FIN, evento.getFin());
        args.putString(ARG_UBICACION, evento.getUbicacion());
        args.putString(ARG_CODIGO, evento.getCodigo());
        args.putBoolean(ARG_AIRE_LIBRE, evento.isAireLibre());
        args.putString(ARG_ORIGEN, evento.getOrigen());
        args.putLong(ARG_ACTUALIZADO, evento.getActualizado());
        return conArgumentos(args);
    }

    private static EventoDialog conArgumentos(Bundle args) {
        EventoDialog d = new EventoDialog();
        d.setArguments(args);
        return d;
    }

    private boolean esEdicion() {
        return requireArguments().getLong(ARG_ID, 0) > 0;
    }

    // =====================================================================
    // Ciclo de vida
    // =====================================================================

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (!(context instanceof Listener)) {
            throw new IllegalStateException("La Activity debe implementar EventoDialog.Listener");
        }
        listener = (Listener) context;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle estado) {
        View v = requireActivity().getLayoutInflater().inflate(R.layout.dialog_evento, null);
        TextView txtTitulo = v.findViewById(R.id.txtTituloDialogo);
        etTitulo = v.findViewById(R.id.etTituloEvento);
        etHoraInicio = v.findViewById(R.id.etHoraInicio);
        etHoraFin = v.findViewById(R.id.etHoraFin);
        etUbicacion = v.findViewById(R.id.etUbicacionEvento);
        chipGroupCodigo = v.findViewById(R.id.chipGroupCodigo);
        switchAireLibre = v.findViewById(R.id.switchAireLibre);
        Button btnCancelar = v.findViewById(R.id.btnCancelarEvento);
        Button btnGuardar = v.findViewById(R.id.btnGuardarEvento);
        Button btnEliminar = v.findViewById(R.id.btnEliminarEvento);

        txtTitulo.setText(esEdicion() ? R.string.contexto_evento_editar : R.string.evento_nuevo);
        btnEliminar.setVisibility(esEdicion() ? View.VISIBLE : View.GONE);

        if (estado == null) {
            precargar(); // primera vez: datos del evento (o vacío si es nuevo)
        } else {
            // Rotación: Android restaura SOLO el texto de los campos, los chips y el switch.
            // Las horas son variables nuestras: hay que recuperarlas a mano.
            minInicio = estado.getInt(ESTADO_MIN_INICIO, SIN_HORA);
            minFin = estado.getInt(ESTADO_MIN_FIN, SIN_HORA);
        }

        etHoraInicio.setOnClickListener(x -> elegirHora(true));
        etHoraFin.setOnClickListener(x -> elegirHora(false));
        etHoraFin.setOnLongClickListener(x -> { // mantener presionado = quitar la hora de fin
            minFin = SIN_HORA;
            etHoraFin.setText("");
            Toast.makeText(requireContext(), R.string.contexto_hora_fin_borrada, Toast.LENGTH_SHORT).show();
            return true;
        });
        btnCancelar.setOnClickListener(x -> dismiss());
        btnGuardar.setOnClickListener(x -> guardar());
        btnEliminar.setOnClickListener(x -> confirmarEliminar());

        return new AlertDialog.Builder(requireContext()).setView(v).create();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putInt(ESTADO_MIN_INICIO, minInicio);
        estado.putInt(ESTADO_MIN_FIN, minFin);
    }

    // =====================================================================
    // Llenar el formulario
    // =====================================================================

    private void precargar() {
        Bundle a = requireArguments();
        if (!esEdicion()) {
            chipGroupCodigo.check(R.id.chipCodigoCasual);
            return;
        }
        etTitulo.setText(a.getString(ARG_TITULO));
        etUbicacion.setText(a.getString(ARG_UBICACION));
        switchAireLibre.setChecked(a.getBoolean(ARG_AIRE_LIBRE));
        chipGroupCodigo.check(chipDeCodigo(a.getString(ARG_CODIGO)));

        minInicio = minutosDelDia(a.getLong(ARG_INICIO));
        etHoraInicio.setText(textoHora(minInicio));
        long fin = a.getLong(ARG_FIN);
        if (fin > 0) {
            minFin = minutosDelDia(fin);
            etHoraFin.setText(textoHora(minFin));
        }
    }

    /** Abre el reloj de Android; al elegir, guarda la hora y la escribe en el campo. */
    private void elegirHora(boolean esInicio) {
        int actual = esInicio ? minInicio : minFin;
        if (actual == SIN_HORA) {
            // Propuesta: para el inicio, la próxima hora en punto; para el fin, una hora después del inicio.
            actual = esInicio
                    ? (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1) % 24 * 60
                    : (minInicio != SIN_HORA ? Math.min(minInicio + 60, 23 * 60 + 59) : 12 * 60);
        }
        new TimePickerDialog(requireContext(), (picker, hora, minuto) -> {
            int minutos = hora * 60 + minuto;
            if (esInicio) {
                minInicio = minutos;
                etHoraInicio.setText(textoHora(minutos));
                etHoraInicio.setError(null);
            } else {
                minFin = minutos;
                etHoraFin.setText(textoHora(minutos));
                etHoraFin.setError(null);
            }
        }, actual / 60, actual % 60, DateFormat.is24HourFormat(requireContext())).show();
    }

    // =====================================================================
    // Guardar y eliminar
    // =====================================================================

    /** Valida; si todo está bien entrega el Evento a la Activity y cierra. Si no, marca el campo. */
    private void guardar() {
        String titulo = etTitulo.getText().toString().trim();
        if (titulo.isEmpty()) {
            etTitulo.setError(getString(R.string.contexto_error_titulo_evento));
            etTitulo.requestFocus();
            return;
        }
        if (minInicio == SIN_HORA) {
            marcarErrorHora(etHoraInicio, R.string.contexto_error_hora_inicio);
            return;
        }
        if (minFin != SIN_HORA && minFin <= minInicio) {
            marcarErrorHora(etHoraFin, R.string.contexto_error_hora_fin);
            return;
        }

        listener.onGuardarEvento(construirEvento(titulo));
        dismiss();
    }

    /**
     * Arma el Evento con lo del formulario. Lo que el usuario no edita (id, dueño, id remoto,
     * origen, updatedAt) se copia del original para no perderlo al actualizar.
     */
    private Evento construirEvento(String titulo) {
        Bundle a = requireArguments();
        long dia = a.getLong(ARG_DIA);

        Evento e = new Evento();
        e.setId(a.getLong(ARG_ID, 0));
        e.setUsuarioId(a.getLong(ARG_USUARIO, 0));
        e.setIdRemoto(a.getString(ARG_ID_REMOTO));
        e.setOrigen(a.getString(ARG_ORIGEN)); // nuevo: null (crearEvento pone MANUAL)
        e.setActualizado(a.getLong(ARG_ACTUALIZADO, 0));
        // El usuario ya vio y editó el evento: deja de estar "Horario cambiado".
        e.setEstado(Constantes.EVENTO_ACTIVO);

        e.setTitulo(titulo);
        String ubicacion = etUbicacion.getText().toString().trim();
        e.setUbicacion(ubicacion.isEmpty() ? null : ubicacion);
        e.setInicio(instante(dia, minInicio));
        e.setFin(minFin != SIN_HORA ? instante(dia, minFin) : 0);
        e.setCodigo(codigoDeChip(chipGroupCodigo.getCheckedChipId()));
        e.setAireLibre(switchAireLibre.isChecked());
        return e;
    }

    private void confirmarEliminar() {
        Bundle a = requireArguments();
        boolean remoto = a.getString(ARG_ID_REMOTO) != null;
        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.contexto_eliminar_titulo, a.getString(ARG_TITULO)))
                .setMessage(remoto ? R.string.contexto_eliminar_remoto : R.string.contexto_eliminar_local)
                .setNegativeButton(R.string.btn_cancelar, null)
                .setPositiveButton(R.string.btn_eliminar_evento, (d, w) -> {
                    listener.onEliminarEvento(construirEventoOriginal());
                    dismiss();
                })
                .show();
    }

    /** El evento tal como llegó (para eliminar no importa lo que se haya editado). */
    private Evento construirEventoOriginal() {
        Bundle a = requireArguments();
        Evento e = new Evento();
        e.setId(a.getLong(ARG_ID));
        e.setUsuarioId(a.getLong(ARG_USUARIO));
        e.setIdRemoto(a.getString(ARG_ID_REMOTO));
        e.setTitulo(a.getString(ARG_TITULO));
        e.setInicio(a.getLong(ARG_INICIO));
        return e;
    }

    /**
     * Los campos de hora no reciben foco (se tocan para abrir el reloj), así que el mensaje de
     * setError no se despliega solo: se marca el icono de error y se muestra el texto en un Toast.
     */
    private void marcarErrorHora(EditText campo, int mensaje) {
        campo.setError(getString(mensaje));
        Toast.makeText(requireContext(), mensaje, Toast.LENGTH_SHORT).show();
    }

    // =====================================================================
    // Conversión de horas y códigos
    // =====================================================================

    /** Día + "minutos desde la medianoche" → instante en milisegundos. */
    static long instante(long dia, int minutos) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dia);
        c.set(Calendar.HOUR_OF_DAY, minutos / 60);
        c.set(Calendar.MINUTE, minutos % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Instante → "minutos desde la medianoche" de ese día. */
    static int minutosDelDia(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    static String textoHora(int minutos) {
        return String.format(Locale.US, "%02d:%02d", minutos / 60, minutos % 60);
    }

    private static int chipDeCodigo(String codigo) {
        if (Constantes.CODIGO_SMART.equals(codigo)) return R.id.chipCodigoSmart;
        if (Constantes.CODIGO_FORMAL.equals(codigo)) return R.id.chipCodigoFormal;
        if (Constantes.CODIGO_DEPORTE.equals(codigo)) return R.id.chipCodigoDeporte;
        if (Constantes.CODIGO_FIESTA.equals(codigo)) return R.id.chipCodigoFiesta;
        return R.id.chipCodigoCasual;
    }

    /** Chip marcado → código. Ninguno marcado (se puede desmarcar) → CASUAL. */
    private static String codigoDeChip(int chipId) {
        if (chipId == R.id.chipCodigoSmart) return Constantes.CODIGO_SMART;
        if (chipId == R.id.chipCodigoFormal) return Constantes.CODIGO_FORMAL;
        if (chipId == R.id.chipCodigoDeporte) return Constantes.CODIGO_DEPORTE;
        if (chipId == R.id.chipCodigoFiesta) return Constantes.CODIGO_FIESTA;
        return Constantes.CODIGO_CASUAL;
    }
}
