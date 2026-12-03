package com.example.armariointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.CambioAdapter;
import com.example.armariointeligente.adapters.HistorialAdapter;
import com.example.armariointeligente.database.CambioDao;
import com.example.armariointeligente.database.ClimaDao;
import com.example.armariointeligente.database.EventoDao;
import com.example.armariointeligente.database.OutfitDao;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.logic.MotorAprendizaje;
import com.example.armariointeligente.logic.ReglasClima;
import com.example.armariointeligente.models.CambioOutfit;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.FechaUtils;
import com.example.armariointeligente.utils.SessionManager;

import java.util.List;

/**
 * Detalle de un outfit del historial. Dueño: Integrante 1.
 * Layout: activity_detalle_outfit.xml
 * Recibe: Constantes.EXTRA_OUTFIT_ID (long).
 */
public class DetalleOutfitActivity extends AppCompatActivity {

    private long outfitId;
    private long usuarioId;
    private Outfit outfit;

    private ImageView btnFavorito;
    private final CambioAdapter cambioAdapter = new CambioAdapter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_outfit);
        outfitId = getIntent().getLongExtra(Constantes.EXTRA_OUTFIT_ID, -1);
        usuarioId = new SessionManager(this).getUsuarioId();

        btnFavorito = findViewById(R.id.btnFavorito);
        RecyclerView rv = findViewById(R.id.rvCambios);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setNestedScrollingEnabled(false);
        rv.setAdapter(cambioAdapter);

        findViewById(R.id.btnAtras).setOnClickListener(v -> finish());
        btnFavorito.setOnClickListener(v -> alternarFavorito());
        findViewById(R.id.btnEliminarOutfit).setOnClickListener(v -> confirmarEliminar());
        findViewById(R.id.btnRepetirOutfit).setOnClickListener(v -> repetir());

        cargar();
    }

    private void cargar() {
        DbExecutor.ejecutar(() -> {
            Outfit o = new OutfitDao(this).obtenerConPiezas(outfitId);
            if (o == null) {
                DbExecutor.enUi(() -> {
                    Toast.makeText(this, R.string.cuenta_outfit_no_existe, Toast.LENGTH_SHORT).show();
                    finish();
                });
                return;
            }
            PrendaDao prendaDao = new PrendaDao(this);
            for (PiezaOutfit p : o.getPiezas()) {
                p.setPrenda(prendaDao.obtener(p.getPrendaId()));
            }
            Clima clima = o.getClimaId() > 0 ? new ClimaDao(this).obtener(o.getClimaId()) : null;
            Evento evento = o.getEventoId() > 0 ? new EventoDao(this).obtener(o.getEventoId()) : null;
            List<CambioOutfit> cambios = new CambioDao(this).listarPorOutfit(outfitId);

            DbExecutor.enUi(() -> mostrar(o, clima, evento, cambios));
        });
    }

    private void mostrar(Outfit o, Clima clima, Evento evento, List<CambioOutfit> cambios) {
        outfit = o;
        boolean modificado = Constantes.ORIGEN_MODIFICADO.equals(o.getOrigen());
        texto(R.id.txtOrigenOutfit, getString(modificado ? R.string.cuenta_origen_modificado : R.string.cuenta_origen_ia));
        texto(R.id.txtVersionOutfit, getString(R.string.cuenta_version, o.getVersion()));
        texto(R.id.txtNombreOutfit, o.getNombre() != null ? o.getNombre() : "Outfit #" + o.getId());
        texto(R.id.txtFechaOutfit, FechaUtils.fecha(o.getFecha()));
        texto(R.id.txtRazonOutfit, o.getRazon());
        pintarFavorito();

        mostrarPieza(R.id.piezaSuperior, o.getPieza(Constantes.ROL_SUPERIOR));
        mostrarPieza(R.id.piezaCapa, o.getPieza(Constantes.ROL_CAPA));
        mostrarPieza(R.id.piezaInferior, o.getPieza(Constantes.ROL_INFERIOR));
        mostrarPieza(R.id.piezaCalzado, o.getPieza(Constantes.ROL_CALZADO));
        mostrarPieza(R.id.piezaAccesorio, o.getPieza(Constantes.ROL_ACCESORIO));

        // Contexto con el que se generó (usa las mismas reglas que el generador)
        texto(R.id.txtContextoClima, clima == null ? getString(R.string.cuenta_sin_clima)
                : clima.getCiudad() + " · " + ReglasClima.explicar(clima.getTemperatura(), clima.getProbLluvia(), null));
        texto(R.id.txtContextoEvento, evento == null ? getString(R.string.cuenta_sin_evento)
                : evento.getTitulo() + " · " + FechaUtils.hora(evento.getInicio()) + " · " + evento.getCodigo());

        texto(R.id.txtTotalCambios, getResources().getQuantityString(
                R.plurals.cuenta_total_cambios, cambios.size(), cambios.size()));
        cambioAdapter.setCambios(cambios);
    }

    /** Llena un include de item_pieza_outfit; si el outfit no tiene ese rol, lo oculta. */
    private void mostrarPieza(int includeId, PiezaOutfit pieza) {
        View v = findViewById(includeId);
        if (pieza == null) {
            v.setVisibility(View.GONE);
            return;
        }
        v.setVisibility(View.VISIBLE);
        v.findViewById(R.id.btnCambiarPieza).setVisibility(View.GONE); // en el historial no se cambia
        ((TextView) v.findViewById(R.id.txtCategoriaPieza)).setText(pieza.getRol());

        Prenda p = pieza.getPrenda();
        TextView nombre = v.findViewById(R.id.txtNombrePieza);
        TextView detalle = v.findViewById(R.id.txtDetallePieza);
        if (p != null) {
            nombre.setText(p.getNombre());
            detalle.setText(p.getColor() + (p.getTipo() != null ? " · " + p.getTipo() : ""));
            HistorialAdapter.pintarPrenda(v.findViewById(R.id.imgPieza), p);
        } else {
            nombre.setText(getString(R.string.cuenta_prenda_no_disponible, pieza.getPrendaId()));
            detalle.setText("");
        }
    }

    private void alternarFavorito() {
        if (outfit == null) return;
        boolean nuevo = !outfit.isFavorito();
        outfit.setFavorito(nuevo);
        pintarFavorito();
        Outfit copia = outfit;
        DbExecutor.ejecutar(() -> {
            new OutfitDao(this).marcarFavorito(outfitId, nuevo);
            if (nuevo) new MotorAprendizaje(this).registrarEleccion(usuarioId, copia);
        });
    }

    private void pintarFavorito() {
        btnFavorito.setImageResource(outfit != null && outfit.isFavorito()
                ? R.drawable.ic_favorito : R.drawable.ic_favorito_borde);
    }

    private void confirmarEliminar() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.cuenta_eliminar_titulo)
                .setMessage(R.string.cuenta_eliminar_mensaje)
                .setNegativeButton(R.string.cuenta_cancelar, null)
                .setPositiveButton(R.string.cuenta_eliminar, (d, w) ->
                        DbExecutor.ejecutar(() -> {
                            new OutfitDao(this).eliminar(outfitId);
                            DbExecutor.enUi(() -> {
                                Toast.makeText(this, R.string.cuenta_eliminado, Toast.LENGTH_SHORT).show();
                                finish();
                            });
                        }))
                .show();
    }

    private void repetir() {
        // MainActivity (Integrante 4) recibe el extra y vuelve a proponer este outfit
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(Constantes.EXTRA_OUTFIT_ID, outfitId);
        startActivity(intent);
    }

    private void texto(int id, String valor) {
        ((TextView) findViewById(id)).setText(valor);
    }
}
