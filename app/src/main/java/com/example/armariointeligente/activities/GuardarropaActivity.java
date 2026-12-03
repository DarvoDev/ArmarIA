package com.example.armariointeligente.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.PrendaAdapter;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.fragments.FiltrosBottomSheet;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.EstadoView;
import com.example.armariointeligente.utils.FiltrosPrenda;
import com.example.armariointeligente.utils.NavegacionHelper;
import com.example.armariointeligente.utils.SessionManager;
import com.example.armariointeligente.utils.TarjetasContexto;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

/**
 * Catálogo del guardarropa digital. Dueño: Integrante 2.
 * Layout: activity_guardarropa.xml
 *
 * <p>Flujo: UI → PrendaDao (en DbExecutor) → UI. Cuadrícula de 2 columnas (definida en el XML),
 * contador, buscador, chips de categoría/favoritas y estados de carga, vacío y error.
 *
 * <p>Filtros: el buscador y los chips rápidos van en la consulta SQL (PrendaDao.buscar); los
 * filtros avanzados de {@link FiltrosBottomSheet} se aplican en memoria sobre ese resultado
 * ({@link FiltrosPrenda}). Las categorías del sheet y el chip rápido de categoría no se
 * combinan: elegir uno limpia el otro.
 */
public class GuardarropaActivity extends AppCompatActivity implements PrendaAdapter.Listener {

    private static final long ESPERA_BUSQUEDA_MS = 250;
    private static final String CLAVE_FILTROS = "filtros";

    private long usuarioId;
    private String categoria;          // null = todas
    private boolean soloFavoritas;
    private FiltrosPrenda filtros = new FiltrosPrenda();
    private boolean sincronizandoChips; // true mientras el código (no el usuario) cambia el chip rápido
    private ImageView btnFiltros;

    private PrendaAdapter adapter;
    private EstadoView estado;
    private TextView txtTotal;
    private EditText etBuscar;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable buscarDiferido = this::cargar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guardarropa);
        NavegacionHelper.configurar(this, Constantes.TAB_GUARDARROPA);
        usuarioId = new SessionManager(this).getUsuarioId();

        txtTotal = findViewById(R.id.txtTotalPrendas);
        etBuscar = findViewById(R.id.etBuscar);
        estado = new EstadoView(findViewById(R.id.estadoGuardarropa));

        adapter = new PrendaAdapter(this);
        RecyclerView rv = findViewById(R.id.rvPrendas); // GridLayoutManager de 2 columnas en el XML
        rv.setAdapter(adapter);

        if (savedInstanceState != null) {
            Object f = savedInstanceState.getSerializable(CLAVE_FILTROS);
            if (f instanceof FiltrosPrenda) filtros = (FiltrosPrenda) f;
        }

        ChipGroup chips = findViewById(R.id.chipGroupCategorias);
        aplicarChip(chips.getCheckedChipId()); // al rotar el chip se restaura solo
        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            aplicarChip(ids.get(0));
            // El usuario eligió una categoría rápida: manda sobre las categorías del sheet
            if (!sincronizandoChips && categoria != null) {
                filtros.categorias.clear();
                actualizarBotonFiltros();
            }
            cargar();
        });

        btnFiltros = findViewById(R.id.btnFiltros);
        btnFiltros.setOnClickListener(v -> abrirFiltros());
        getSupportFragmentManager().setFragmentResultListener(FiltrosBottomSheet.RESULTADO, this,
                (clave, resultado) -> {
                    Object f = resultado.getSerializable(FiltrosBottomSheet.ARG_FILTROS);
                    if (f instanceof FiltrosPrenda) aplicarFiltros((FiltrosPrenda) f);
                });
        actualizarBotonFiltros();

        etBuscar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Espera a que el usuario deje de escribir para no consultar en cada tecla
                handler.removeCallbacks(buscarDiferido);
                handler.postDelayed(buscarDiferido, ESPERA_BUSQUEDA_MS);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(); // al volver de agregar, editar o eliminar puede haber cambios
        TarjetasContexto.cargarHeader(this, usuarioId); // pastilla de clima del header (Integrante 3)
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(CLAVE_FILTROS, filtros);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(buscarDiferido);
        super.onDestroy();
    }

    // --- Filtros avanzados ---

    private void abrirFiltros() {
        // Evita abrir dos sheets con un doble toque
        if (getSupportFragmentManager().findFragmentByTag(FiltrosBottomSheet.TAG) != null) return;
        FiltrosBottomSheet.nuevaInstancia(filtros).show(getSupportFragmentManager(), FiltrosBottomSheet.TAG);
    }

    private void aplicarFiltros(FiltrosPrenda nuevos) {
        filtros = nuevos;
        // Si el sheet trae categorías, el chip rápido vuelve a "Todas" para no contradecirse
        if (!filtros.categorias.isEmpty() && categoria != null) {
            sincronizandoChips = true;
            ((ChipGroup) findViewById(R.id.chipGroupCategorias)).check(R.id.chipTodas);
            sincronizandoChips = false;
        }
        actualizarBotonFiltros();
        cargar();
    }

    /** El botón se pinta de verde cuando hay filtros avanzados activos. */
    private void actualizarBotonFiltros() {
        int activos = filtros.contarActivos();
        btnFiltros.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this,
                activos > 0 ? R.color.primario : R.color.texto_principal)));
        // Fondo verde claro: el ícono solo cambia de tono y no se distinguía bien
        btnFiltros.setBackgroundTintList(activos > 0
                ? ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primario_tag)) : null);
        btnFiltros.setContentDescription(activos > 0
                ? getResources().getQuantityString(R.plurals.prendas_filtros_activos, activos, activos)
                : getString(R.string.desc_filtros));
    }

    private void aplicarChip(int chipId) {
        soloFavoritas = chipId == R.id.chipFavoritas;
        if (chipId == R.id.chipSuperiores) categoria = Constantes.CAT_SUPERIOR;
        else if (chipId == R.id.chipInferiores) categoria = Constantes.CAT_INFERIOR;
        else if (chipId == R.id.chipAbrigos) categoria = Constantes.CAT_ABRIGO;
        else if (chipId == R.id.chipCalzado) categoria = Constantes.CAT_CALZADO;
        else if (chipId == R.id.chipAccesorios) categoria = Constantes.CAT_ACCESORIO;
        else categoria = null; // Todas o Favoritas
    }

    private void cargar() {
        if (adapter.getItemCount() == 0) estado.mostrarCargando();
        String texto = etBuscar.getText().toString();
        String cat = categoria;
        boolean favs = soloFavoritas;
        FiltrosPrenda avanzados = filtros.copia(); // el hilo de fondo no ve cambios a medias
        boolean conFiltro = cat != null || favs || !texto.trim().isEmpty() || !avanzados.estaVacio();

        DbExecutor.ejecutar(() -> {
            try {
                PrendaDao dao = new PrendaDao(this);
                int total = dao.contar(usuarioId);
                List<Prenda> lista = avanzados.aplicar(dao.buscar(usuarioId, texto, cat, favs));
                DbExecutor.enUi(() -> mostrar(lista, total, conFiltro));
            } catch (Exception e) {
                DbExecutor.enUi(() -> estado.mostrarError(getString(R.string.prendas_error_bd), this::cargar));
            }
        });
    }

    private void mostrar(List<Prenda> lista, int total, boolean conFiltro) {
        if (isFinishing() || isDestroyed()) return;
        adapter.setPrendas(lista);
        txtTotal.setText(getResources().getQuantityString(R.plurals.prendas_total, total, total));

        if (total == 0) {
            estado.mostrarVacio(getString(R.string.prendas_vacio_titulo), getString(R.string.prendas_vacio_msg));
        } else if (lista.isEmpty() && conFiltro) {
            estado.mostrarVacio(getString(R.string.prendas_sin_resultados_titulo),
                    getString(R.string.prendas_sin_resultados_msg));
        } else {
            estado.ocultar();
        }
    }

    // --- Acciones de cada tarjeta ---

    @Override
    public void onAbrir(Prenda prenda) {
        Intent intent = new Intent(this, DetallePrendaActivity.class);
        intent.putExtra(Constantes.EXTRA_PRENDA_ID, prenda.getId());
        startActivity(intent);
    }

    @Override
    public void onFavorito(Prenda prenda, int posicion) {
        boolean nuevo = !prenda.isFavorita();
        prenda.setFavorita(nuevo);
        adapter.actualizar(posicion); // respuesta inmediata en la UI
        long id = prenda.getId();
        DbExecutor.ejecutar(() -> {
            new PrendaDao(this).marcarFavorita(id, nuevo);
            // En el filtro "Favoritas" la prenda que se desmarca debe desaparecer
            if (soloFavoritas && !nuevo) DbExecutor.enUi(this::cargar);
        });
    }
}
