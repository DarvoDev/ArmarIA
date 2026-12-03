package com.example.armariointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.HistorialAdapter;
import com.example.armariointeligente.database.CambioDao;
import com.example.armariointeligente.database.ClimaDao;
import com.example.armariointeligente.database.EventoDao;
import com.example.armariointeligente.database.OutfitDao;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.logic.MotorAprendizaje;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.EstadoView;
import com.example.armariointeligente.utils.FechaUtils;
import com.example.armariointeligente.utils.NavegacionHelper;
import com.example.armariointeligente.utils.SessionManager;
import com.example.armariointeligente.utils.TarjetasContexto;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Historial de outfits (línea de tiempo). Dueño: Integrante 1.
 * Layout: activity_historial.xml
 */
public class HistorialActivity extends AppCompatActivity implements HistorialAdapter.Listener {

    private static final String CLAVE_MES = "mes";

    private long usuarioId;
    private String filtro = Constantes.FILTRO_RECIENTES;
    private int mes = 0;       // 0 = todos los meses
    private int anio;

    private HistorialAdapter adapter;
    private EstadoView estado;
    private TextView txtTotal, btnMes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial);
        NavegacionHelper.configurar(this, Constantes.TAB_HISTORIAL);
        usuarioId = new SessionManager(this).getUsuarioId();
        anio = Calendar.getInstance().get(Calendar.YEAR);

        txtTotal = findViewById(R.id.txtTotalHistorial);
        btnMes = findViewById(R.id.btnSeleccionarMes);
        estado = new EstadoView(findViewById(R.id.estadoHistorial));

        adapter = new HistorialAdapter(this);
        RecyclerView rv = findViewById(R.id.rvHistorial);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        ChipGroup chips = findViewById(R.id.chipGroupHistorial);
        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            filtro = filtroDeChip(ids.get(0));
            cargar();
        });

        if (savedInstanceState != null) mes = savedInstanceState.getInt(CLAVE_MES);
        btnMes.setText(textoMes(mes));
        btnMes.setOnClickListener(v -> elegirMes());
    }

    /** Al rotar se conserva el mes elegido (los chips se guardan solos). */
    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(CLAVE_MES, mes);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(); // al volver del detalle puede haber cambios
        TarjetasContexto.cargarHeader(this, usuarioId); // clima del encabezado
    }

    private void cargar() {
        if (adapter.getItemCount() == 0) estado.mostrarCargando(); // al recargar no mueve la lista
        DbExecutor.ejecutar(() -> {
            try {
                List<HistorialAdapter.Item> items = armarItems();
                DbExecutor.enUi(() -> mostrar(items));
            } catch (Exception e) {
                DbExecutor.enUi(() -> estado.mostrarError(getString(R.string.cuenta_error_bd), this::cargar));
            }
        });
    }

    /** Corre en DbExecutor: junta outfit + clima + evento + último cambio + prendas. */
    private List<HistorialAdapter.Item> armarItems() {
        OutfitDao outfitDao = new OutfitDao(this);
        ClimaDao climaDao = new ClimaDao(this);
        EventoDao eventoDao = new EventoDao(this);
        CambioDao cambioDao = new CambioDao(this);
        PrendaDao prendaDao = new PrendaDao(this);

        List<HistorialAdapter.Item> items = new ArrayList<>();
        for (Outfit o : outfitDao.listarHistorial(usuarioId, filtro, mes, anio)) {
            HistorialAdapter.Item item = new HistorialAdapter.Item();
            item.outfit = o;
            if (o.getClimaId() > 0) item.clima = climaDao.obtener(o.getClimaId());
            if (o.getEventoId() > 0) item.evento = eventoDao.obtener(o.getEventoId());
            item.ultimoCambio = cambioDao.ultimo(o.getId());

            Outfit conPiezas = outfitDao.obtenerConPiezas(o.getId());
            if (conPiezas != null) {
                for (PiezaOutfit pieza : conPiezas.getPiezas()) {
                    Prenda p = prendaDao.obtener(pieza.getPrendaId());
                    if (p != null) item.prendas.add(p);
                }
            }
            items.add(item);
        }
        return items;
    }

    private void mostrar(List<HistorialAdapter.Item> items) {
        adapter.setItems(items);
        txtTotal.setText(getResources().getQuantityString(
                R.plurals.cuenta_total_historial, items.size(), items.size()));
        if (items.isEmpty()) {
            estado.mostrarVacio(getString(R.string.cuenta_historial_vacio),
                    getString(R.string.cuenta_historial_vacio_msg));
        } else {
            estado.ocultar();
        }
    }

    private String filtroDeChip(int chipId) {
        if (chipId == R.id.chipFavoritos) return Constantes.FILTRO_FAVORITOS;
        if (chipId == R.id.chipModificados) return Constantes.FILTRO_MODIFICADOS;
        if (chipId == R.id.chipGeneradosIa) return Constantes.FILTRO_GENERADOS_IA;
        if (chipId == R.id.chipDescartados) return Constantes.FILTRO_DESCARTADOS;
        return Constantes.FILTRO_RECIENTES;
    }

    /** Lista simple: "Todos los meses" + los 12 meses del año actual. */
    private void elegirMes() {
        String[] opciones = new String[13];
        for (int i = 0; i <= 12; i++) {
            opciones[i] = textoMes(i);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.cuenta_elegir_mes)
                .setItems(opciones, (d, which) -> {
                    mes = which;
                    btnMes.setText(opciones[which]);
                    cargar();
                })
                .show();
    }

    /** @param m 1..12, o 0 para todos los meses */
    private String textoMes(int m) {
        return m == 0 ? getString(R.string.cuenta_todos_meses) : FechaUtils.nombreMes(m) + " " + anio;
    }

    // --- Acciones de cada fila ---

    @Override
    public void onAbrir(HistorialAdapter.Item item) {
        Intent intent = new Intent(this, DetalleOutfitActivity.class);
        intent.putExtra(Constantes.EXTRA_OUTFIT_ID, item.outfit.getId());
        startActivity(intent);
    }

    @Override
    public void onFavorito(HistorialAdapter.Item item) {
        boolean nuevo = !item.outfit.isFavorito();
        long outfitId = item.outfit.getId();
        DbExecutor.ejecutar(() -> {
            OutfitDao dao = new OutfitDao(this);
            dao.marcarFavorito(outfitId, nuevo);
            if (nuevo) {
                new MotorAprendizaje(this).registrarEleccion(usuarioId, dao.obtenerConPiezas(outfitId));
            }
            DbExecutor.enUi(this::cargar);
        });
    }

    @Override
    public void onRepetir(HistorialAdapter.Item item) {
        // MainActivity (Integrante 4) recibe el extra y vuelve a proponer este outfit
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(Constantes.EXTRA_OUTFIT_ID, item.outfit.getId());
        startActivity(intent);
    }
}
