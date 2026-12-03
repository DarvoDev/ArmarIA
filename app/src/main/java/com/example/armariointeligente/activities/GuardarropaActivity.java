package com.example.armariointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.PrendaAdapter;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.EstadoView;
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
 * Pendiente (paso 7, recortable): btnFiltros → FiltrosBottomSheet.
 */
public class GuardarropaActivity extends AppCompatActivity implements PrendaAdapter.Listener {

    private static final long ESPERA_BUSQUEDA_MS = 250;

    private long usuarioId;
    private String categoria;          // null = todas
    private boolean soloFavoritas;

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

        ChipGroup chips = findViewById(R.id.chipGroupCategorias);
        aplicarChip(chips.getCheckedChipId()); // al rotar el chip se restaura solo
        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            aplicarChip(ids.get(0));
            cargar();
        });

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
    protected void onDestroy() {
        handler.removeCallbacks(buscarDiferido);
        super.onDestroy();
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
        boolean conFiltro = cat != null || favs || !texto.trim().isEmpty();

        DbExecutor.ejecutar(() -> {
            try {
                PrendaDao dao = new PrendaDao(this);
                int total = dao.contar(usuarioId);
                List<Prenda> lista = dao.buscar(usuarioId, texto, cat, favs);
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
