package com.example.armariointeligente.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.BuildConfig;
import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.OutfitCarruselAdapter;
import com.example.armariointeligente.database.DatosDemo;
import com.example.armariointeligente.fragments.CambiarPrendaBottomSheet;
import com.example.armariointeligente.logic.ReglasClima;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.repository.ContextoRepository;
import com.example.armariointeligente.repository.OutfitRepository;
import com.example.armariointeligente.repository.ResultadoSync;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.EstadoView;
import com.example.armariointeligente.utils.FechaUtils;
import com.example.armariointeligente.utils.NavegacionHelper;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Inicio: clima, agenda del día, carrusel de outfits y sustitución de prendas.
 * Dueño: Integrante 4.
 * Layout: {@code activity_main.xml}
 *
 * <p>Extras opcionales:
 * <ul>
 *   <li>{@link Constantes#EXTRA_OUTFIT_ID}: repetir un outfit desde el historial.</li>
 *   <li>{@link Constantes#EXTRA_PRENDA_FIJA_ID}: generar outfits fijando una prenda.</li>
 * </ul>
 */
public class MainActivity extends AppCompatActivity implements OutfitCarruselAdapter.Listener {

    private OutfitRepository repository;
    private ContextoRepository contextoRepository;
    private OutfitCarruselAdapter adapter;
    private LinearLayoutManager layoutManager;
    private PagerSnapHelper snapHelper;
    private EstadoView estadoOutfits;

    // Encabezado
    private TextView txtSaludo;
    private TextView txtEstadoSync;
    private TextView txtClima;

    // Banners
    private View layoutAvisoCambio;
    private TextView txtAvisoCambio;
    private View layoutAvisoSinConexion;
    private TextView txtAvisoSinConexion;

    // Tarjeta agenda
    private TextView txtEventoTitulo;
    private TextView txtEventoDetalle;
    private TextView txtEventoCodigo;

    // Tarjeta clima
    private ImageView imgClima;
    private TextView txtClimaResumen;
    private TextView txtClimaDetalle;
    private TextView txtImpactoClima;
    private TextView txtClimaActualizado;

    // Carrusel y acciones
    private TextView txtCantidadOutfits;
    private RecyclerView rvOutfits;
    private LinearLayout layoutIndicadores;
    private View btnRegenerar;
    private MaterialButton btnElegirOutfit;
    private MaterialButton btnPersonalizar;

    // Estado en memoria
    private long usuarioId = -1;
    private long extraOutfitId = -1;
    private long extraPrendaFijaId = -1;
    private OutfitRepository.EstadoInicio estadoActual;
    private int posicionVisible = 0;
    private boolean cargaInicialRealizada = false;
    private boolean syncInicialDisparada = false;
    private boolean sincronizando = false;
    private boolean hayAvisoSinConexion = false;
    private String mensajeAvisoSinConexion;
    private boolean syncExitosa = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        repository = new OutfitRepository(this);
        contextoRepository = new ContextoRepository(this);
        NavegacionHelper.configurar(this, Constantes.TAB_INICIO);

        enlazarVistas();
        configurarCarrusel();
        configurarAcciones();
        leerExtras(getIntent());

        inicializarYCargar();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        leerExtras(intent);
        if (usuarioId > 0) {
            cargarInicio();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (cargaInicialRealizada && usuarioId > 0) {
            // Refrescar al volver de Guardarropa, Agenda, Historial o Perfil
            cargarInicio();
        }
    }

    // =====================================================================
    // Configuración de vistas
    // =====================================================================

    private void enlazarVistas() {
        txtSaludo = findViewById(R.id.txtSaludo);
        txtEstadoSync = findViewById(R.id.txtEstadoSync);
        txtClima = findViewById(R.id.txtClima);

        layoutAvisoCambio = findViewById(R.id.layoutAvisoCambio);
        txtAvisoCambio = findViewById(R.id.txtAvisoCambio);
        layoutAvisoSinConexion = findViewById(R.id.layoutAvisoSinConexion);
        txtAvisoSinConexion = findViewById(R.id.txtAvisoSinConexion);

        txtEventoTitulo = findViewById(R.id.txtEventoTitulo);
        txtEventoDetalle = findViewById(R.id.txtEventoDetalle);
        txtEventoCodigo = findViewById(R.id.txtEventoCodigo);

        imgClima = findViewById(R.id.imgClima);
        txtClimaResumen = findViewById(R.id.txtClimaResumen);
        txtClimaDetalle = findViewById(R.id.txtClimaDetalle);
        txtImpactoClima = findViewById(R.id.txtImpactoClima);
        txtClimaActualizado = findViewById(R.id.txtClimaActualizado);

        txtCantidadOutfits = findViewById(R.id.txtCantidadOutfits);
        rvOutfits = findViewById(R.id.rvOutfits);
        layoutIndicadores = findViewById(R.id.layoutIndicadores);
        estadoOutfits = new EstadoView(findViewById(R.id.estadoOutfits));

        btnRegenerar = findViewById(R.id.btnRegenerar);
        btnElegirOutfit = findViewById(R.id.btnElegirOutfit);
        btnPersonalizar = findViewById(R.id.btnPersonalizar);
    }

    private void configurarCarrusel() {
        adapter = new OutfitCarruselAdapter(this);
        layoutManager = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        rvOutfits.setLayoutManager(layoutManager);
        rvOutfits.setAdapter(adapter);

        snapHelper = new PagerSnapHelper();
        snapHelper.attachToRecyclerView(rvOutfits);

        rvOutfits.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    actualizarPosicionVisible();
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                actualizarPosicionVisible();
            }
        });
    }

    private void configurarAcciones() {
        findViewById(R.id.imgAvatar).setOnClickListener(v ->
                startActivity(new Intent(this, PerfilActivity.class)));

        findViewById(R.id.cardAgenda).setOnClickListener(v ->
                startActivity(new Intent(this, AgendaActivity.class)));

        findViewById(R.id.btnActualizarOutfit).setOnClickListener(v -> regenerarOutfits());

        findViewById(R.id.btnReintentarConexion).setOnClickListener(v -> sincronizarContexto());

        btnRegenerar.setOnClickListener(v -> regenerarOutfits());
        btnElegirOutfit.setOnClickListener(v -> elegirOutfitVisible());
        btnPersonalizar.setOnClickListener(v -> personalizarOutfitVisible());
    }

    private void leerExtras(Intent intent) {
        if (intent == null) return;
        extraOutfitId = intent.getLongExtra(Constantes.EXTRA_OUTFIT_ID, -1);
        extraPrendaFijaId = intent.getLongExtra(Constantes.EXTRA_PRENDA_FIJA_ID, -1);
    }

    // =====================================================================
    // Carga y operaciones con OutfitRepository
    // =====================================================================

    private void inicializarYCargar() {
        mostrarCargandoOutfits();
        DbExecutor.ejecutar(() -> {
            if (BuildConfig.DEBUG) {
                DatosDemo.cargarSiHaceFalta(this);
            }
            long idSesion = new SessionManager(this).getUsuarioId();
            DbExecutor.enUi(() -> {
                if (isFinishing() || isDestroyed()) return;
                usuarioId = idSesion;
                if (usuarioId <= 0) {
                    startActivity(new Intent(this, LoginActivity.class));
                    finish();
                    return;
                }
                cargarInicio();
            });
        });
    }

    private void cargarInicio() {
        mostrarCargandoOutfits();

        final long repetirId = extraOutfitId;
        final long fijaId = extraPrendaFijaId;
        // Consumir el extra de repetir look para no duplicarlo en futuros onResume
        extraOutfitId = -1;

        repository.cargarEstadoInicial(usuarioId, repetirId, fijaId, new Callback<OutfitRepository.EstadoInicio>() {
            @Override
            public void onExito(OutfitRepository.EstadoInicio estado) {
                if (isFinishing() || isDestroyed()) return;
                cargaInicialRealizada = true;
                estadoActual = estado;
                pintarEstadoInicio(estado);

                if (repetirId > 0) {
                    Toast.makeText(MainActivity.this, R.string.outfits_repetir_ok, Toast.LENGTH_SHORT).show();
                } else if (fijaId > 0 && !estado.outfits.isEmpty()) {
                    Toast.makeText(MainActivity.this, R.string.outfits_prenda_fija_ok, Toast.LENGTH_SHORT).show();
                }

                if (!syncInicialDisparada) {
                    syncInicialDisparada = true;
                    sincronizarContexto();
                }
            }

            @Override
            public void onError(String mensaje) {
                if (isFinishing() || isDestroyed()) return;
                cargaInicialRealizada = true;
                mostrarErrorOutfits(mensaje);
            }
        });
    }

    /** Sincroniza clima y agenda vía ContextoRepository, actualiza UI y reevalúa outfits si hubo cambios. */
    private void sincronizarContexto() {
        if (usuarioId <= 0 || sincronizando) return;
        sincronizando = true;
        txtEstadoSync.setText(R.string.outfits_sincronizando);

        contextoRepository.sincronizar(usuarioId, new Callback<ResultadoSync>() {
            @Override
            public void onExito(ResultadoSync r) {
                sincronizando = false;
                if (isFinishing() || isDestroyed()) return;

                if (r.isSinConexion()) {
                    mostrarAvisoSinConexion(getString(R.string.inicio_sin_conexion));
                    return;
                }

                if (r.huboErrores()) {
                    mostrarAvisoSinConexion(construirMensajeErrorSync(r));
                } else {
                    ocultarAvisoSinConexion();
                }

                if (r.hayCambios()) {
                    repository.reevaluarOutfitsDelDia(
                            usuarioId, r.isClimaCambio(), r.isAgendaCambio(),
                            new Callback<Boolean>() {
                                @Override
                                public void onExito(Boolean hayDesactualizados) {
                                    if (isFinishing() || isDestroyed()) return;
                                    recargarTrasSincronizacion(Boolean.TRUE.equals(hayDesactualizados));
                                }

                                @Override
                                public void onError(String mensaje) {
                                    if (isFinishing() || isDestroyed()) return;
                                    recargarTrasSincronizacion(false);
                                }
                            });
                } else {
                    recargarTrasSincronizacion(false);
                }
            }

            @Override
            public void onError(String mensaje) {
                sincronizando = false;
                if (isFinishing() || isDestroyed()) return;
                String texto = (mensaje != null && !mensaje.trim().isEmpty())
                        ? mensaje
                        : getString(R.string.inicio_sin_conexion);
                mostrarAvisoSinConexion(texto);
            }
        });
    }

    private void recargarTrasSincronizacion(boolean forzarAvisoCambio) {
        final int posGuardada = posicionVisible;
        repository.cargarEstadoInicial(usuarioId, -1, -1, new Callback<OutfitRepository.EstadoInicio>() {
            @Override
            public void onExito(OutfitRepository.EstadoInicio estado) {
                if (isFinishing() || isDestroyed()) return;
                estadoActual = estado;
                if (forzarAvisoCambio) {
                    estado.hayOutfitsDesactualizados = true;
                }
                pintarEstadoInicio(estado);
                if (posGuardada >= 0 && posGuardada < adapter.getItemCount()) {
                    rvOutfits.scrollToPosition(posGuardada);
                    posicionVisible = posGuardada;
                    pintarIndicadores(adapter.getItemCount(), posicionVisible);
                    actualizarBotonElegir(adapter.getOutfitEn(posicionVisible));
                }
            }

            @Override
            public void onError(String mensaje) {
                // Conservar lo que ya está pintado en pantalla
            }
        });
    }

    private void mostrarAvisoSinConexion(String mensaje) {
        hayAvisoSinConexion = true;
        syncExitosa = false;
        mensajeAvisoSinConexion = mensaje;
        txtAvisoSinConexion.setText(mensaje);
        layoutAvisoSinConexion.setVisibility(View.VISIBLE);
        txtEstadoSync.setText(R.string.outfits_sync_sin_conexion);
    }

    private void ocultarAvisoSinConexion() {
        hayAvisoSinConexion = false;
        syncExitosa = true;
        mensajeAvisoSinConexion = null;
        layoutAvisoSinConexion.setVisibility(View.GONE);
        txtEstadoSync.setText(R.string.inicio_sincronizado);
    }

    private String construirMensajeErrorSync(ResultadoSync r) {
        String detalle;
        if (r.getErrorClima() != null && r.getErrorCalendario() != null) {
            detalle = r.getErrorClima();
        } else if (r.getErrorClima() != null) {
            detalle = r.getErrorClima();
        } else if (r.getErrorCalendario() != null) {
            detalle = r.getErrorCalendario();
        } else {
            return getString(R.string.inicio_sin_conexion);
        }
        return getString(R.string.outfits_sync_error_parcial, detalle);
    }

    private void regenerarOutfits() {
        if (usuarioId <= 0) return;
        boolean teniaOutfits = adapter != null && adapter.getItemCount() > 0;
        btnRegenerar.setEnabled(false);
        btnRegenerar.setAlpha(0.5f);
        if (!teniaOutfits) {
            mostrarCargandoOutfits();
        }
        repository.regenerarOutfits(usuarioId, extraPrendaFijaId, new Callback<List<Outfit>>() {
            @Override
            public void onExito(List<Outfit> nuevos) {
                if (isFinishing() || isDestroyed()) return;
                btnRegenerar.setEnabled(true);
                btnRegenerar.setAlpha(1.0f);
                if (estadoActual != null) {
                    estadoActual.outfits = new ArrayList<>(nuevos);
                    estadoActual.hayOutfitsDesactualizados = false;
                }
                layoutAvisoCambio.setVisibility(View.GONE);
                posicionVisible = 0;
                pintarOutfits(nuevos);
                if (!nuevos.isEmpty()) {
                    rvOutfits.scrollToPosition(0);
                    Toast.makeText(MainActivity.this, R.string.outfits_regenerados_ok, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(String mensaje) {
                if (isFinishing() || isDestroyed()) return;
                btnRegenerar.setEnabled(true);
                btnRegenerar.setAlpha(1.0f);
                if (teniaOutfits) {
                    String aviso = (mensaje != null && !mensaje.trim().isEmpty())
                            ? mensaje
                            : getString(R.string.outfits_regenerar_sin_nuevos);
                    Toast.makeText(MainActivity.this, aviso, Toast.LENGTH_LONG).show();
                } else {
                    mostrarErrorOutfits(mensaje);
                }
            }
        });
    }

    private void elegirOutfitVisible() {
        Outfit visible = obtenerOutfitVisible();
        if (visible == null || usuarioId <= 0) return;

        btnElegirOutfit.setEnabled(false);
        repository.elegirOutfit(usuarioId, visible.getId(), new Callback<Outfit>() {
            @Override
            public void onExito(Outfit elegido) {
                if (isFinishing() || isDestroyed()) return;
                btnElegirOutfit.setEnabled(true);
                reemplazarOutfitEnMemoria(elegido);
                adapter.actualizarOutfit(elegido);
                actualizarBotonElegir(elegido);
                Toast.makeText(MainActivity.this, R.string.outfits_elegido_ok, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String mensaje) {
                if (isFinishing() || isDestroyed()) return;
                btnElegirOutfit.setEnabled(true);
                Toast.makeText(MainActivity.this, mensaje, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void personalizarOutfitVisible() {
        Outfit visible = obtenerOutfitVisible();
        if (visible == null) return;

        String rolPrincipal = elegirRolPrincipal(visible);
        if (rolPrincipal != null) {
            abrirCambiarPrenda(visible, rolPrincipal);
        }
    }

    // =====================================================================
    // OutfitCarruselAdapter.Listener
    // =====================================================================

    @Override
    public void onFavoritoClick(Outfit outfit) {
        if (outfit == null || usuarioId <= 0) return;
        boolean nuevoValor = !outfit.isFavorito();
        outfit.setFavorito(nuevoValor);
        adapter.actualizarOutfit(outfit);

        repository.alternarFavorito(usuarioId, outfit.getId(), nuevoValor, new Callback<Boolean>() {
            @Override
            public void onExito(Boolean resultado) {
                // Ya reflejado en UI
            }

            @Override
            public void onError(String mensaje) {
                if (isFinishing() || isDestroyed()) return;
                outfit.setFavorito(!nuevoValor);
                adapter.actualizarOutfit(outfit);
                Toast.makeText(MainActivity.this, mensaje, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onCambiarPiezaClick(Outfit outfit, String rol) {
        if (outfit == null || rol == null) return;
        abrirCambiarPrenda(outfit, rol);
    }

    @Override
    public void onOutfitClick(Outfit outfit) {
        if (outfit == null || outfit.getId() <= 0) return;
        Intent intent = new Intent(this, DetalleOutfitActivity.class);
        intent.putExtra(Constantes.EXTRA_OUTFIT_ID, outfit.getId());
        startActivity(intent);
    }

    private void abrirCambiarPrenda(Outfit outfit, String rol) {
        List<Prenda> catalogo = estadoActual != null ? estadoActual.prendasDisponibles : new ArrayList<>();
        Clima clima = estadoActual != null ? estadoActual.clima : null;
        Evento evento = estadoActual != null ? estadoActual.eventoPrincipal : null;
        Usuario usuario = estadoActual != null ? estadoActual.usuario : null;

        CambiarPrendaBottomSheet sheet = CambiarPrendaBottomSheet.nuevaInstancia(
                outfit,
                rol,
                catalogo,
                clima,
                evento,
                estadoActual != null ? estadoActual.preferencias : null,
                usuario,
                (rolCambiado, nuevaPrenda, criterio) -> aplicarSustitucion(outfit, rolCambiado, nuevaPrenda, criterio));

        sheet.show(getSupportFragmentManager(), CambiarPrendaBottomSheet.TAG);
    }

    private void aplicarSustitucion(Outfit outfit, String rol, Prenda nuevaPrenda, String criterio) {
        final int posGuardada = posicionVisible;
        repository.sustituirPieza(usuarioId, outfit.getId(), rol, nuevaPrenda, criterio, new Callback<Outfit>() {
            @Override
            public void onExito(Outfit actualizado) {
                if (isFinishing() || isDestroyed()) return;
                if (actualizado == null) return;
                reemplazarOutfitEnMemoria(actualizado);
                adapter.actualizarOutfit(actualizado);
                if (posGuardada >= 0 && posGuardada < adapter.getItemCount()) {
                    rvOutfits.scrollToPosition(posGuardada);
                    posicionVisible = posGuardada;
                    pintarIndicadores(adapter.getItemCount(), posicionVisible);
                }
                actualizarBotonElegir(obtenerOutfitVisible());
                Toast.makeText(MainActivity.this, R.string.outfits_cambio_aplicado, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String mensaje) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(MainActivity.this, mensaje, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // =====================================================================
    // Pintado de UI
    // =====================================================================

    private void pintarEstadoInicio(OutfitRepository.EstadoInicio estado) {
        pintarSaludo(estado.usuario);
        if (sincronizando) {
            txtEstadoSync.setText(R.string.outfits_sincronizando);
        } else if (hayAvisoSinConexion) {
            txtEstadoSync.setText(R.string.outfits_sync_sin_conexion);
        } else if (syncExitosa || estado.clima != null) {
            txtEstadoSync.setText(R.string.inicio_sincronizado);
        } else {
            txtEstadoSync.setText(R.string.outfits_sync_cache);
        }

        String sensibilidad = (estado.usuario != null && estado.usuario.getSensibilidad() != null)
                ? estado.usuario.getSensibilidad()
                : Constantes.SENS_NORMAL;

        pintarClimaLocal(estado.clima, sensibilidad);
        pintarAgendaLocal(estado.eventosHoy, estado.eventoPrincipal);

        if (estado.hayOutfitsDesactualizados) {
            txtAvisoCambio.setText(R.string.outfits_aviso_desactualizado);
            layoutAvisoCambio.setVisibility(View.VISIBLE);
        } else {
            layoutAvisoCambio.setVisibility(View.GONE);
        }

        if (hayAvisoSinConexion || estado.sinConexion) {
            txtAvisoSinConexion.setText(mensajeAvisoSinConexion != null
                    ? mensajeAvisoSinConexion
                    : getString(R.string.inicio_sin_conexion));
            layoutAvisoSinConexion.setVisibility(View.VISIBLE);
        } else {
            layoutAvisoSinConexion.setVisibility(View.GONE);
        }

        adapter.setContexto(estado.clima, estado.eventoPrincipal);
        pintarOutfits(estado.outfits);
    }

    private void pintarSaludo(Usuario usuario) {
        if (usuario != null && usuario.getNombre() != null && !usuario.getNombre().trim().isEmpty()) {
            String primerNombre = usuario.getNombre().trim().split("\\s+")[0];
            txtSaludo.setText(getString(R.string.outfits_saludo_nombre, primerNombre));
        } else {
            txtSaludo.setText(R.string.outfits_saludo_generico);
        }
    }

    // TODO integración: delegar a TarjetasContexto cuando Integrante 3 lo suba
    private void pintarClimaLocal(Clima clima, String sensibilidad) {
        if (clima == null) {
            txtClima.setText(R.string.outfits_clima_sin_datos);
            imgClima.setImageResource(R.drawable.ic_nube);
            txtClimaResumen.setText(R.string.outfits_clima_sin_datos_titulo);
            txtClimaDetalle.setText(R.string.outfits_clima_sin_datos_detalle);
            txtImpactoClima.setText(R.string.outfits_clima_sin_datos_impacto);
            txtClimaActualizado.setVisibility(View.GONE);
            return;
        }

        int temp = (int) Math.round(clima.getTemperatura());
        int lluviaPct = (int) Math.round(clima.getProbLluvia() * 100.0);
        int min = (int) Math.round(clima.getTempMin());
        int max = (int) Math.round(clima.getTempMax());
        int vientoKmH = (int) Math.round(clima.getViento() * 3.6);

        txtClima.setText(getString(R.string.outfits_clima_pill, temp, lluviaPct));
        imgClima.setImageResource(iconoClima(clima));
        txtClimaResumen.setText(getString(R.string.outfits_clima_resumen, temp, textoCondicion(clima.getCondicion())));
        txtClimaDetalle.setText(getString(R.string.outfits_clima_detalle, min, max, lluviaPct, vientoKmH));
        txtImpactoClima.setText(ReglasClima.explicar(clima.getTemperatura(), clima.getProbLluvia(), sensibilidad));

        txtClimaActualizado.setVisibility(View.VISIBLE);
        String ciudad = clima.getCiudad() != null ? clima.getCiudad() : "";
        String tiempo = clima.getFechaConsulta() > 0 ? FechaUtils.haceCuanto(clima.getFechaConsulta()) : "";
        txtClimaActualizado.setText(getString(R.string.outfits_clima_actualizado, tiempo, ciudad));
    }

    // TODO integración: delegar a TarjetasContexto cuando Integrante 3 lo suba
    private void pintarAgendaLocal(List<Evento> eventosHoy, Evento principal) {
        int activos = 0;
        if (eventosHoy != null) {
            for (Evento e : eventosHoy) {
                if (e != null && !Constantes.EVENTO_CANCELADO.equalsIgnoreCase(e.getEstado())) {
                    activos++;
                }
            }
        }

        if (principal == null) {
            txtEventoTitulo.setText(R.string.outfits_agenda_vacia_titulo);
            txtEventoDetalle.setText(R.string.outfits_agenda_vacia_detalle);
            txtEventoCodigo.setText(R.string.outfits_agenda_codigo_libre);
            return;
        }

        String hora = principal.getInicio() > 0 ? FechaUtils.hora(principal.getInicio()) + " · " : "";
        txtEventoTitulo.setText(hora + principal.getTitulo());

        String ubicacion = principal.getUbicacion() != null ? principal.getUbicacion().trim() : "";
        int extras = Math.max(0, activos - 1);
        if (!ubicacion.isEmpty() && extras > 0) {
            txtEventoDetalle.setText(getString(R.string.outfits_agenda_mas_eventos, ubicacion, extras));
        } else if (!ubicacion.isEmpty()) {
            txtEventoDetalle.setText(ubicacion);
        } else if (extras > 0) {
            txtEventoDetalle.setText(getString(R.string.outfits_agenda_solo_mas_eventos, extras));
        } else {
            txtEventoDetalle.setText(R.string.inicio_agenda_del_dia);
        }

        txtEventoCodigo.setText(etiquetaCodigoEvento(principal.getCodigo()));
    }

    private void pintarOutfits(List<Outfit> outfits) {
        int total = outfits != null ? outfits.size() : 0;
        txtCantidadOutfits.setText(total == 1
                ? getString(R.string.outfits_una_propuesta)
                : getString(R.string.outfits_cantidad_propuestas, total));

        if (total == 0) {
            adapter.setOutfits(new ArrayList<>());
            rvOutfits.setVisibility(View.GONE);
            layoutIndicadores.setVisibility(View.GONE);
            estadoOutfits.mostrarVacio(
                    getString(R.string.outfits_vacio_titulo),
                    getString(R.string.outfits_vacio_mensaje));
            habilitarAccionesOutfit(false);
            return;
        }

        estadoOutfits.ocultar();
        rvOutfits.setVisibility(View.VISIBLE);
        adapter.setOutfits(outfits);

        if (posicionVisible >= total) {
            posicionVisible = 0;
        }
        pintarIndicadores(total, posicionVisible);
        habilitarAccionesOutfit(true);
        actualizarBotonElegir(adapter.getOutfitEn(posicionVisible));
    }

    private void mostrarCargandoOutfits() {
        rvOutfits.setVisibility(View.GONE);
        layoutIndicadores.setVisibility(View.GONE);
        estadoOutfits.mostrarCargando();
        habilitarAccionesOutfit(false);
    }

    private void mostrarErrorOutfits(String mensaje) {
        rvOutfits.setVisibility(View.GONE);
        layoutIndicadores.setVisibility(View.GONE);
        String texto = (mensaje != null && !mensaje.trim().isEmpty())
                ? mensaje
                : getString(R.string.outfits_error_carga);
        estadoOutfits.mostrarError(texto, this::cargarInicio);
        habilitarAccionesOutfit(false);
    }

    private void habilitarAccionesOutfit(boolean habilitado) {
        btnElegirOutfit.setEnabled(habilitado);
        btnElegirOutfit.setAlpha(habilitado ? 1.0f : 0.5f);
        btnPersonalizar.setEnabled(habilitado);
        btnPersonalizar.setAlpha(habilitado ? 1.0f : 0.5f);
    }

    private void actualizarPosicionVisible() {
        if (adapter == null || adapter.getItemCount() == 0) return;
        View snapView = snapHelper.findSnapView(layoutManager);
        int pos = snapView != null
                ? layoutManager.getPosition(snapView)
                : layoutManager.findFirstVisibleItemPosition();
        if (pos == RecyclerView.NO_POSITION || pos == posicionVisible) return;

        posicionVisible = pos;
        pintarIndicadores(adapter.getItemCount(), posicionVisible);
        actualizarBotonElegir(adapter.getOutfitEn(posicionVisible));
    }

    private void pintarIndicadores(int total, int activo) {
        layoutIndicadores.removeAllViews();
        if (total <= 1) {
            layoutIndicadores.setVisibility(View.GONE);
            return;
        }
        layoutIndicadores.setVisibility(View.VISIBLE);

        float densidad = getResources().getDisplayMetrics().density;
        int alto = Math.round(6 * densidad);
        int anchoActivo = Math.round(20 * densidad);
        int anchoInactivo = Math.round(6 * densidad);
        int margen = Math.round(6 * densidad);
        int colorPrimario = ContextCompat.getColor(this, R.color.primario);

        for (int i = 0; i < total; i++) {
            View punto = new View(this);
            boolean esActivo = (i == activo);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    esActivo ? anchoActivo : anchoInactivo, alto);
            if (i > 0) {
                lp.setMarginStart(margen);
            }
            punto.setLayoutParams(lp);
            if (esActivo) {
                punto.setBackgroundResource(R.drawable.bg_pill_tag);
                punto.setBackgroundTintList(ColorStateList.valueOf(colorPrimario));
            } else {
                punto.setBackgroundResource(R.drawable.bg_punto_gris);
                punto.setBackgroundTintList(null);
            }
            layoutIndicadores.addView(punto);
        }
    }

    private void actualizarBotonElegir(Outfit outfit) {
        if (outfit != null && Constantes.OUTFIT_ELEGIDO.equals(outfit.getEstado())) {
            btnElegirOutfit.setText(R.string.outfits_ya_elegido);
        } else {
            btnElegirOutfit.setText(R.string.btn_elegir_outfit);
        }
    }

    // =====================================================================
    // Helpers internos
    // =====================================================================

    private Outfit obtenerOutfitVisible() {
        return adapter != null ? adapter.getOutfitEn(posicionVisible) : null;
    }

    private void reemplazarOutfitEnMemoria(Outfit actualizado) {
        if (estadoActual == null || estadoActual.outfits == null || actualizado == null) return;
        for (int i = 0; i < estadoActual.outfits.size(); i++) {
            if (estadoActual.outfits.get(i).getId() == actualizado.getId()) {
                estadoActual.outfits.set(i, actualizado);
                return;
            }
        }
    }

    private static String elegirRolPrincipal(Outfit outfit) {
        if (outfit.getPieza(Constantes.ROL_SUPERIOR) != null) return Constantes.ROL_SUPERIOR;
        if (outfit.getPieza(Constantes.ROL_INFERIOR) != null) return Constantes.ROL_INFERIOR;
        if (outfit.getPieza(Constantes.ROL_CALZADO) != null) return Constantes.ROL_CALZADO;
        if (outfit.getPieza(Constantes.ROL_CAPA) != null) return Constantes.ROL_CAPA;
        List<PiezaOutfit> piezas = outfit.getPiezas();
        return (piezas != null && !piezas.isEmpty()) ? piezas.get(0).getRol() : null;
    }

    private static int iconoClima(Clima clima) {
        String cond = clima.getCondicion() != null ? clima.getCondicion().toLowerCase(Locale.ROOT) : "";
        if (ReglasClima.hayLluvia(clima.getProbLluvia()) || cond.contains("rain") || cond.contains("drizzle")) {
            return R.drawable.ic_gota;
        }
        if (cond.contains("snow") || clima.getTemperatura() < 8.0) {
            return R.drawable.ic_copo;
        }
        if (cond.contains("cloud") || cond.contains("mist") || cond.contains("fog")) {
            return R.drawable.ic_nube;
        }
        return R.drawable.ic_sol;
    }

    private static String textoCondicion(String condicion) {
        if (condicion == null || condicion.trim().isEmpty()) return "Templado";
        String c = condicion.trim().toLowerCase(Locale.ROOT);
        if (c.contains("clear")) return "Despejado";
        if (c.contains("cloud")) return "Nublado";
        if (c.contains("rain") || c.contains("drizzle")) return "Lluvia";
        if (c.contains("thunder")) return "Tormenta";
        if (c.contains("snow")) return "Nieve";
        return condicion.trim();
    }

    private String etiquetaCodigoEvento(String codigo) {
        if (codigo == null) return getString(R.string.ocasion_casual);
        String c = codigo.trim().toUpperCase(Locale.ROOT);
        if (Constantes.CODIGO_FORMAL.equals(c)) return getString(R.string.ocasion_formal);
        if (Constantes.CODIGO_SMART.equals(c)) return getString(R.string.estilo_smart_casual);
        if (Constantes.CODIGO_DEPORTE.equals(c)) return getString(R.string.ocasion_deporte);
        if (Constantes.CODIGO_FIESTA.equals(c)) return getString(R.string.ocasion_fiesta);
        return getString(R.string.ocasion_casual);
    }
}
