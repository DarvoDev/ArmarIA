package com.example.armariointeligente.activities;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.EventoAdapter;
import com.example.armariointeligente.database.EventoDao;
import com.example.armariointeligente.fragments.EventoDialog;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.repository.ContextoRepository;
import com.example.armariointeligente.repository.OutfitRepository;
import com.example.armariointeligente.repository.ResultadoSync;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.EstadoView;
import com.example.armariointeligente.utils.NetworkUtils;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Agenda de un día (activity_agenda). Dueño: Integrante 3.
 *
 * <p>Es la que DECIDE: el adapter solo pinta y el diálogo solo valida; los dos le avisan a esta
 * Activity, y ella habla con ContextoRepository.
 *
 * <p>Cache-first: al abrir muestra lo guardado en SQLite al instante y, la primera vez, sincroniza
 * con el calendario en segundo plano; si llegó algo nuevo, vuelve a cargar.
 */
public class AgendaActivity extends AppCompatActivity
        implements EventoAdapter.Listener, EventoDialog.Listener {

    private static final String TAG = "AgendaActivity";
    private static final String ESTADO_DIA = "dia";
    private static final String TAG_DIALOGO = "evento";
    private static final Locale ES = new Locale("es", "MX");

    private ContextoRepository repo;
    private long usuarioId;
    /** Medianoche del día que se está viendo. Se guarda al rotar. */
    private long dia;
    private boolean sincronizando;

    private EventoAdapter adapter;
    private EstadoView estado;
    private TextView txtDia, txtOrigen;
    private View btnSincronizar;
    private ExtendedFloatingActionButton fab;

    // =====================================================================
    // Ciclo de vida
    // =====================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agenda);
        repo = new ContextoRepository(this);
        usuarioId = new SessionManager(this).getUsuarioId();
        dia = savedInstanceState != null
                ? savedInstanceState.getLong(ESTADO_DIA)
                : EventoDao.inicioDelDia(System.currentTimeMillis());

        txtDia = findViewById(R.id.txtDiaSeleccionado);
        txtOrigen = findViewById(R.id.txtOrigenAgenda);
        btnSincronizar = findViewById(R.id.btnSincronizarAgenda);
        fab = findViewById(R.id.fabNuevoEvento);
        estado = new EstadoView(findViewById(R.id.estadoAgenda));

        adapter = new EventoAdapter(this);
        RecyclerView rv = findViewById(R.id.rvEventos);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        findViewById(R.id.btnAtras).setOnClickListener(v -> finish());
        findViewById(R.id.btnDiaAnterior).setOnClickListener(v -> moverDia(-1));
        findViewById(R.id.btnDiaSiguiente).setOnClickListener(v -> moverDia(+1));
        btnSincronizar.setOnClickListener(v -> sincronizar(true));
        fab.setOnClickListener(v -> abrirDialogo(EventoDialog.nuevo(dia)));

        // Solo al ABRIR la pantalla, no al rotarla (si no, cada giro haría una petición).
        if (savedInstanceState == null && NetworkUtils.hayConexion(this)) {
            sincronizar(false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(); // también al volver de otra pantalla: pudo cambiar algo
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(ESTADO_DIA, dia);
    }

    // =====================================================================
    // Cargar y mostrar (siempre desde SQLite)
    // =====================================================================

    private void cargar() {
        txtDia.setText(textoDia(dia));
        if (adapter.getItemCount() == 0) estado.mostrarCargando(); // si ya hay lista, no parpadea
        repo.eventosDeAgenda(usuarioId, dia, new Callback<List<Evento>>() {
            @Override
            public void onExito(List<Evento> eventos) {
                if (isDestroyed()) return;
                mostrar(eventos);
            }

            @Override
            public void onError(String mensaje) {
                if (isDestroyed()) return;
                adapter.setEventos(null);
                estado.mostrarError(mensaje, AgendaActivity.this::cargar);
            }
        });
    }

    private void mostrar(List<Evento> eventos) {
        adapter.setEventos(eventos);
        if (eventos.isEmpty()) {
            estado.mostrarVacio(getString(R.string.contexto_agenda_vacio_titulo),
                    getString(R.string.contexto_agenda_vacio_mensaje));
        } else {
            estado.ocultar();
        }

        int vigentes = 0;
        for (Evento e : eventos) {
            if (!Constantes.EVENTO_CANCELADO.equals(e.getEstado())) vigentes++;
        }
        String cuantos = getResources().getQuantityString(R.plurals.contexto_agenda_n_eventos, vigentes, vigentes);
        txtOrigen.setText(getString(R.string.contexto_agenda_origen, cuantos,
                repo.estadoServicios().getCalendario().getResumen()));
    }

    // =====================================================================
    // Selector de día
    // =====================================================================

    private void moverDia(int dias) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dia);
        c.add(Calendar.DAY_OF_YEAR, dias);
        dia = EventoDao.inicioDelDia(c.getTimeInMillis());
        adapter.setEventos(null); // que no se vean los eventos del día anterior mientras carga
        cargar();
    }

    /** "Hoy, miércoles 2 de diciembre" · "Mañana, …" · "Ayer, …" · "Viernes 4 de diciembre". */
    private String textoDia(long dia) {
        String fecha = new SimpleDateFormat("EEEE d 'de' MMMM", ES).format(new Date(dia));
        Calendar c = Calendar.getInstance();
        long hoy = EventoDao.inicioDelDia(c.getTimeInMillis());
        c.add(Calendar.DAY_OF_YEAR, 1);
        long manana = EventoDao.inicioDelDia(c.getTimeInMillis());
        c.add(Calendar.DAY_OF_YEAR, -2);
        long ayer = EventoDao.inicioDelDia(c.getTimeInMillis());

        if (dia == hoy) return getString(R.string.contexto_dia_hoy, fecha);
        if (dia == manana) return getString(R.string.contexto_dia_manana, fecha);
        if (dia == ayer) return getString(R.string.contexto_dia_ayer, fecha);
        return fecha.substring(0, 1).toUpperCase(ES) + fecha.substring(1);
    }

    // =====================================================================
    // Sincronizar con el calendario
    // =====================================================================

    /**
     * @param manual true = la pidió el usuario con el botón: siempre se le responde algo.
     *               false = automática al abrir: solo se avisa si hubo un cambio o un error.
     */
    private void sincronizar(boolean manual) {
        if (sincronizando) return; // un doble toque no lanza dos sincronizaciones
        ponerSincronizando(true);
        repo.sincronizar(usuarioId, new Callback<ResultadoSync>() {
            @Override
            public void onExito(ResultadoSync r) {
                if (isDestroyed()) return;
                ponerSincronizando(false);
                cargar();

                if (r.isSinConexion()) {
                    if (manual) avisar(R.string.contexto_sync_sin_conexion);
                } else if (r.getErrorCalendario() != null) {
                    avisar(r.getErrorCalendario()); // el mensaje de ErroresRed
                } else if (r.isAgendaCambio()) {
                    avisar(R.string.contexto_sync_cambio_hoy);
                } else if (manual) {
                    avisar(R.string.contexto_sync_listo);
                }
                // Igual que Perfil: si cambió algo de hoy, los outfits se revisan AQUÍ.
                // Si no, Inicio nunca se enteraría (el cambio ya quedó "consumido").
                revisarOutfits(r.isClimaCambio(), r.isAgendaCambio());
            }

            @Override
            public void onError(String mensaje) { // sincronizar nunca lo llama; por si acaso
                if (isDestroyed()) return;
                ponerSincronizando(false);
                avisar(mensaje);
            }
        });
    }

    private void ponerSincronizando(boolean si) {
        sincronizando = si;
        btnSincronizar.setEnabled(!si);
        btnSincronizar.setAlpha(si ? 0.4f : 1f);
    }

    // =====================================================================
    // Lo que avisan el adapter y el diálogo
    // =====================================================================

    @Override
    public void onEventoTocado(Evento evento) {
        if (Constantes.EVENTO_CANCELADO.equals(evento.getEstado())) {
            // Ya no existe en el calendario: no se edita. Se ofrece quitarlo de la lista.
            // (eliminarEvento hace DELETE: el servidor responde 404 y eso cuenta como éxito.)
            Snackbar.make(fab, R.string.contexto_evento_ya_cancelado, Snackbar.LENGTH_LONG)
                    .setAnchorView(fab)
                    .setAction(R.string.contexto_accion_quitar, v -> onEliminarEvento(evento))
                    .show();
            return;
        }
        abrirDialogo(EventoDialog.editar(evento));
    }

    @Override
    public void onGuardarEvento(Evento evento) {
        if (evento.getId() == 0) {
            repo.crearEvento(usuarioId, evento, new Callback<Evento>() {
                @Override
                public void onExito(Evento creado) {
                    if (isDestroyed()) return;
                    // Sin idRemoto = no se pudo subir. Se dice claro, no se esconde.
                    avisar(creado.getIdRemoto() != null
                            ? R.string.contexto_evento_guardado
                            : R.string.contexto_evento_guardado_local);
                    irAlDiaDe(creado);
                    revisarOutfits(false, esDeHoy(creado));
                }

                @Override
                public void onError(String mensaje) {
                    if (!isDestroyed()) avisar(mensaje);
                }
            });
        } else {
            repo.actualizarEvento(evento, new Callback<Evento>() {
                @Override
                public void onExito(Evento actualizado) {
                    if (isDestroyed()) return;
                    avisar(R.string.contexto_evento_actualizado);
                    irAlDiaDe(actualizado);
                    // El diálogo no cambia la FECHA (solo la hora), así que "antes" y "después"
                    // son el mismo día: basta revisar uno.
                    revisarOutfits(false, esDeHoy(actualizado));
                }

                @Override
                public void onError(String mensaje) {
                    if (!isDestroyed()) avisar(mensaje); // ej. "Necesitas conexión para modificar…"
                }
            });
        }
    }

    @Override
    public void onEliminarEvento(Evento evento) {
        repo.eliminarEvento(evento, new Callback<Void>() {
            @Override
            public void onExito(Void nada) {
                if (isDestroyed()) return;
                avisar(R.string.contexto_evento_eliminado);
                cargar();
                revisarOutfits(false, esDeHoy(evento));
            }

            @Override
            public void onError(String mensaje) {
                if (!isDestroyed()) avisar(mensaje);
            }
        });
    }

    // =====================================================================
    // Avisar a los outfits (contrato del Integrante 4)
    // =====================================================================

    /**
     * Pide a OutfitRepository que revise los outfits de HOY. Los que ya no encajan quedan
     * DESACTUALIZADO y, al volver a Inicio, aparece el aviso del Integrante 4.
     * Es lo mismo que hace Perfil después de sincronizar.
     */
    private void revisarOutfits(boolean climaCambio, boolean agendaCambio) {
        if (!climaCambio && !agendaCambio) return; // nada que revisar: ni se toca la BD
        new OutfitRepository(this).reevaluarOutfitsDelDia(usuarioId, climaCambio, agendaCambio,
                new Callback<Boolean>() {
                    @Override
                    public void onExito(Boolean algunoDesactualizado) {
                        if (!Boolean.TRUE.equals(algunoDesactualizado) || isDestroyed()) return;
                        // Reemplaza al Snackbar anterior ("Evento actualizado"): esto importa más.
                        // La Agenda se abre desde Inicio, así que volver = finish().
                        Snackbar.make(fab, R.string.contexto_outfit_desactualizado, Snackbar.LENGTH_LONG)
                                .setAnchorView(fab)
                                .setAction(R.string.contexto_accion_ver_inicio, v -> finish())
                                .show();
                    }

                    @Override
                    public void onError(String mensaje) {
                        // No es grave: los outfits se quedan como estaban (mismo criterio que Perfil)
                        Log.w(TAG, "No se pudieron revisar los outfits: " + mensaje);
                    }
                });
    }

    private static boolean esDeHoy(Evento e) {
        return EventoDao.inicioDelDia(e.getInicio()) == EventoDao.inicioDelDia(System.currentTimeMillis());
    }

    // =====================================================================
    // Ayudantes
    // =====================================================================

    /** Muestra el día del evento (por si se guardó en otro día) y recarga. */
    private void irAlDiaDe(Evento e) {
        dia = EventoDao.inicioDelDia(e.getInicio());
        cargar();
    }

    /** Abre el diálogo solo si no hay otro abierto (evita dos diálogos por un doble toque). */
    private void abrirDialogo(EventoDialog dialogo) {
        if (getSupportFragmentManager().findFragmentByTag(TAG_DIALOGO) == null) {
            dialogo.show(getSupportFragmentManager(), TAG_DIALOGO);
        }
    }

    private void avisar(@StringRes int mensaje) {
        avisar(getString(mensaje));
    }

    /** Snackbar encima del botón "Nuevo evento" (para que no lo tape). */
    private void avisar(String mensaje) {
        Snackbar.make(fab, mensaje, Snackbar.LENGTH_LONG).setAnchorView(fab).show();
    }
}
