package com.example.armariointeligente.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Menu;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.CombinacionAdapter;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.logic.GeneradorOutfits;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.FechaUtils;
import com.example.armariointeligente.utils.PrendaFormato;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Detalle de una prenda. Dueño: Integrante 2.
 * Layout: activity_detalle_prenda.xml · Recibe {@link Constantes#EXTRA_PRENDA_ID}.
 *
 * <p>Muestra atributos y métricas de uso, y permite: favorito, cambiar estado
 * (Disponible / Lavandería / Prestada), editar, eliminar (borrado lógico) y crear un outfit
 * con la prenda fija. Las combinaciones recomendadas salen de
 * {@link GeneradorOutfits#combinablesCon} (Integrante 4).
 */
public class DetallePrendaActivity extends AppCompatActivity implements CombinacionAdapter.Listener {

    /** Combinaciones visibles antes de tocar "Ver todas". */
    private static final int COMBINACIONES_INICIALES = 6;
    /** Afinidad mínima para contar una combinación como "buena" en la versatilidad. */
    private static final double AFINIDAD_BUENA = 0.6;

    private long prendaId;
    private Prenda prenda;
    private final List<CombinacionAdapter.Item> combinaciones = new ArrayList<>();
    private boolean verTodas;

    private CombinacionAdapter adapter;
    private ImageView imgPrenda, btnFavorito;
    private TextView txtTemperaturaIdeal, txtVersatilidad, txtMarca, txtEstado, txtNombre,
            txtOutfitsMes, txtUltimoUso, txtCombinables, txtTipo, txtColor, txtTemporada,
            txtNivelAbrigo, txtMaterial, txtOcasion, txtFechaRegistro, btnVerTodas;
    private View viewColor, btnEditar, btnCrearOutfit, btnEliminar, btnMasOpciones;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_prenda);

        prendaId = getIntent().getLongExtra(Constantes.EXTRA_PRENDA_ID, -1);
        if (prendaId == -1) {
            Toast.makeText(this, R.string.prendas_no_existe, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        imgPrenda = findViewById(R.id.imgPrenda);
        btnFavorito = findViewById(R.id.btnFavorito);
        btnMasOpciones = findViewById(R.id.btnMasOpciones);
        txtTemperaturaIdeal = findViewById(R.id.txtTemperaturaIdeal);
        txtVersatilidad = findViewById(R.id.txtVersatilidad);
        txtMarca = findViewById(R.id.txtMarca);
        txtEstado = findViewById(R.id.txtEstadoPrenda);
        txtNombre = findViewById(R.id.txtNombrePrenda);
        txtOutfitsMes = findViewById(R.id.txtOutfitsMes);
        txtUltimoUso = findViewById(R.id.txtUltimoUso);
        txtCombinables = findViewById(R.id.txtCombinables);
        txtTipo = findViewById(R.id.txtTipo);
        viewColor = findViewById(R.id.viewColor);
        txtColor = findViewById(R.id.txtColor);
        txtTemporada = findViewById(R.id.txtTemporada);
        txtNivelAbrigo = findViewById(R.id.txtNivelAbrigo);
        txtMaterial = findViewById(R.id.txtMaterial);
        txtOcasion = findViewById(R.id.txtOcasion);
        txtFechaRegistro = findViewById(R.id.txtFechaRegistro);
        btnVerTodas = findViewById(R.id.btnVerTodas);
        btnEditar = findViewById(R.id.btnEditar);
        btnCrearOutfit = findViewById(R.id.btnCrearOutfit);
        btnEliminar = findViewById(R.id.btnEliminarPrenda);

        adapter = new CombinacionAdapter(this);
        RecyclerView rv = findViewById(R.id.rvCombinaciones); // LinearLayoutManager horizontal en el XML
        rv.setAdapter(adapter);

        findViewById(R.id.btnAtras).setOnClickListener(v -> finish());
        btnFavorito.setOnClickListener(v -> alternarFavorito());
        btnMasOpciones.setOnClickListener(this::mostrarMasOpciones);
        btnVerTodas.setOnClickListener(v -> {
            verTodas = !verTodas;
            mostrarCombinaciones();
        });
        btnEditar.setOnClickListener(v -> editar());
        btnEliminar.setOnClickListener(v -> confirmarEliminar());
        btnCrearOutfit.setOnClickListener(v -> crearOutfit());
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(); // al volver de editar puede haber cambios
    }

    // =====================================================================
    // Carga (DbExecutor) y pintado
    // =====================================================================

    private void cargar() {
        DbExecutor.ejecutar(() -> {
            try {
                PrendaDao dao = new PrendaDao(this);
                Prenda p = dao.obtener(prendaId);
                if (p == null) {
                    DbExecutor.enUi(this::cerrarPorNoExistir);
                    return;
                }
                int outfitsMes = dao.contarOutfitsDesde(prendaId, inicioDelMes());

                // Combinaciones: lógica pura del Integrante 4 sobre las prendas disponibles
                GeneradorOutfits generador = new GeneradorOutfits();
                List<CombinacionAdapter.Item> items = new ArrayList<>();
                for (Prenda c : generador.combinablesCon(p, dao.listarDisponibles(p.getUsuarioId()))) {
                    items.add(new CombinacionAdapter.Item(c, generador.calcularAfinidad(p, c)));
                }

                DbExecutor.enUi(() -> mostrar(p, outfitsMes, items));
            } catch (Exception e) {
                DbExecutor.enUi(() -> Toast.makeText(this, R.string.prendas_error_bd, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void mostrar(Prenda p, int outfitsMes, List<CombinacionAdapter.Item> items) {
        if (isFinishing() || isDestroyed()) return;
        prenda = p;
        combinaciones.clear();
        combinaciones.addAll(items);

        PrendaFormato.pintarImagen(imgPrenda, p);
        pintarFavorito();
        txtNombre.setText(p.getNombre());
        txtMarca.setText(vacioOGuion(p.getMarca(), getString(R.string.prendas_sin_marca)));
        pintarEstado(p.getEstado());
        txtTemperaturaIdeal.setText(getString(R.string.prendas_ideal,
                PrendaFormato.temperatura(this, p.getNivelAbrigo())));
        txtVersatilidad.setText(getString(R.string.prendas_versatil, versatilidad(items)));

        // Métricas
        txtOutfitsMes.setText(String.valueOf(outfitsMes));
        txtUltimoUso.setText(p.getUltimoUso() > 0 ? FechaUtils.haceCuanto(p.getUltimoUso())
                : getString(R.string.prendas_nunca));
        txtCombinables.setText(String.valueOf(items.size()));

        // Atributos
        String categoria = PrendaFormato.categoria(this, p.getCategoria());
        txtTipo.setText(p.getTipo() == null || p.getTipo().isEmpty() ? categoria : categoria + " / " + p.getTipo());
        viewColor.setBackgroundTintList(ColorStateList.valueOf(PrendaFormato.colorDe(p)));
        txtColor.setText(vacioOGuion(p.getColor(), getString(R.string.prendas_sin_dato)));
        txtTemporada.setText(PrendaFormato.temporadas(this, p));
        txtNivelAbrigo.setText(PrendaFormato.abrigoYLluvia(this, p));
        txtMaterial.setText(vacioOGuion(p.getMaterial(), getString(R.string.prendas_sin_dato)));
        txtOcasion.setText(PrendaFormato.ocasiones(this, p));
        txtFechaRegistro.setText(FechaUtils.fecha(p.getFechaRegistro()));

        // Una prenda eliminada (abierta desde un enlace viejo) solo se consulta
        boolean eliminada = PrendaDao.ESTADO_ELIMINADA.equals(p.getEstado());
        int acciones = eliminada ? View.GONE : View.VISIBLE;
        btnEditar.setVisibility(acciones);
        btnCrearOutfit.setVisibility(acciones);
        btnEliminar.setVisibility(acciones);
        btnMasOpciones.setVisibility(acciones);
        btnFavorito.setVisibility(acciones);
        btnCrearOutfit.setAlpha(p.isDisponible() ? 1f : 0.5f);

        mostrarCombinaciones();
    }

    private void mostrarCombinaciones() {
        int limite = verTodas ? combinaciones.size() : Math.min(COMBINACIONES_INICIALES, combinaciones.size());
        adapter.setItems(combinaciones.subList(0, limite));
        btnVerTodas.setVisibility(combinaciones.size() > COMBINACIONES_INICIALES ? View.VISIBLE : View.GONE);
        btnVerTodas.setText(verTodas ? R.string.prendas_ver_menos : R.string.btn_ver_todas);
    }

    /** % de las prendas combinables que combinan bien (afinidad ≥ 60 %). */
    private int versatilidad(List<CombinacionAdapter.Item> items) {
        if (items.isEmpty()) return 0;
        int buenas = 0;
        for (CombinacionAdapter.Item i : items) {
            if (i.afinidad >= AFINIDAD_BUENA) buenas++;
        }
        return Math.round(100f * buenas / items.size());
    }

    private void pintarEstado(String estado) {
        int texto;
        @ColorRes int color;
        if (Constantes.PRENDA_LAVANDERIA.equals(estado)) {
            texto = R.string.prendas_detalle_lavanderia;
            color = R.color.texto_secundario;
        } else if (Constantes.PRENDA_PRESTADA.equals(estado)) {
            texto = R.string.prendas_detalle_prestada;
            color = R.color.coral;
        } else if (PrendaDao.ESTADO_ELIMINADA.equals(estado)) {
            texto = R.string.prendas_detalle_eliminada;
            color = R.color.error;
        } else {
            texto = R.string.prendas_detalle_disponible;
            color = R.color.primario;
        }
        txtEstado.setText(texto);
        txtEstado.setTextColor(ContextCompat.getColor(this, color));
        txtEstado.setCompoundDrawablesRelativeWithIntrinsicBounds(
                Constantes.PRENDA_DISPONIBLE.equals(estado) ? R.drawable.bg_punto_primario : R.drawable.bg_punto_gris,
                0, 0, 0);
    }

    private void pintarFavorito() {
        boolean fav = prenda != null && prenda.isFavorita();
        btnFavorito.setImageResource(fav ? R.drawable.ic_favorito : R.drawable.ic_favorito_borde);
        btnFavorito.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this,
                fav ? R.color.coral : R.color.texto_secundario)));
    }

    // =====================================================================
    // Acciones
    // =====================================================================

    private void alternarFavorito() {
        if (prenda == null) return;
        boolean nuevo = !prenda.isFavorita();
        prenda.setFavorita(nuevo);
        pintarFavorito();
        DbExecutor.ejecutar(() -> new PrendaDao(this).marcarFavorita(prendaId, nuevo));
    }

    private static final int MENU_DISPONIBLE = 1;
    private static final int MENU_LAVANDERIA = 2;
    private static final int MENU_PRESTADA = 3;
    private static final int MENU_EDITAR = 4;
    private static final int MENU_ELIMINAR = 5;

    private void mostrarMasOpciones(View ancla) {
        if (prenda == null) return;
        PopupMenu popup = new PopupMenu(this, ancla);
        Menu menu = popup.getMenu();
        String estado = prenda.getEstado();
        if (!Constantes.PRENDA_DISPONIBLE.equals(estado)) {
            menu.add(Menu.NONE, MENU_DISPONIBLE, 0, R.string.prendas_menu_disponible);
        }
        if (!Constantes.PRENDA_LAVANDERIA.equals(estado)) {
            menu.add(Menu.NONE, MENU_LAVANDERIA, 1, R.string.prendas_menu_lavanderia);
        }
        if (!Constantes.PRENDA_PRESTADA.equals(estado)) {
            menu.add(Menu.NONE, MENU_PRESTADA, 2, R.string.prendas_menu_prestada);
        }
        menu.add(Menu.NONE, MENU_EDITAR, 3, R.string.prendas_menu_editar);
        menu.add(Menu.NONE, MENU_ELIMINAR, 4, R.string.prendas_menu_eliminar);

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == MENU_DISPONIBLE) cambiarEstado(Constantes.PRENDA_DISPONIBLE);
            else if (id == MENU_LAVANDERIA) cambiarEstado(Constantes.PRENDA_LAVANDERIA);
            else if (id == MENU_PRESTADA) cambiarEstado(Constantes.PRENDA_PRESTADA);
            else if (id == MENU_EDITAR) editar();
            else if (id == MENU_ELIMINAR) confirmarEliminar();
            return true;
        });
        popup.show();
    }

    /** Si deja de estar disponible, PrendaDao marca como desactualizados sus outfits del día. */
    private void cambiarEstado(String estado) {
        DbExecutor.ejecutar(() -> {
            try {
                new PrendaDao(this).cambiarEstado(prendaId, estado);
                DbExecutor.enUi(() -> {
                    Toast.makeText(this, getString(R.string.prendas_estado_cambiado,
                            PrendaFormato.estado(this, estado)), Toast.LENGTH_SHORT).show();
                    cargar();
                });
            } catch (Exception e) {
                DbExecutor.enUi(() -> Toast.makeText(this, R.string.prendas_error_guardar, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void editar() {
        Intent intent = new Intent(this, AgregarPrendaActivity.class);
        intent.putExtra(Constantes.EXTRA_PRENDA_ID, prendaId);
        startActivity(intent);
    }

    private void confirmarEliminar() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.prendas_eliminar_titulo)
                .setMessage(R.string.prendas_eliminar_msg)
                .setNegativeButton(R.string.prendas_cancelar, null)
                .setPositiveButton(R.string.prendas_eliminar_ok, (d, w) -> eliminar())
                .show();
    }

    /** Borrado lógico: los outfits del historial conservan la prenda. */
    private void eliminar() {
        DbExecutor.ejecutar(() -> {
            try {
                new PrendaDao(this).eliminar(prendaId);
                DbExecutor.enUi(() -> {
                    Toast.makeText(this, R.string.prendas_eliminada_toast, Toast.LENGTH_SHORT).show();
                    finish();
                });
            } catch (Exception e) {
                DbExecutor.enUi(() -> Toast.makeText(this, R.string.prendas_error_guardar, Toast.LENGTH_SHORT).show());
            }
        });
    }

    /** Abre Inicio generando outfits con esta prenda fija (Integrante 4 lee el extra). */
    private void crearOutfit() {
        if (prenda == null) return;
        if (!prenda.isDisponible()) {
            Toast.makeText(this, R.string.prendas_no_disponible_outfit, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(Constantes.EXTRA_PRENDA_FIJA_ID, prendaId);
        // Reutiliza Inicio si ya está abierto (MainActivity lee el extra en onNewIntent)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    @Override
    public void onAbrir(Prenda combinable) {
        Intent intent = new Intent(this, DetallePrendaActivity.class);
        intent.putExtra(Constantes.EXTRA_PRENDA_ID, combinable.getId());
        startActivity(intent);
    }

    // ---------------------------------------------------------------------

    private void cerrarPorNoExistir() {
        Toast.makeText(this, R.string.prendas_no_existe, Toast.LENGTH_SHORT).show();
        finish();
    }

    private static String vacioOGuion(String valor, String porDefecto) {
        return valor == null || valor.trim().isEmpty() ? porDefecto : valor;
    }

    private static long inicioDelMes() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
