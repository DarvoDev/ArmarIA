package com.example.armariointeligente.activities;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Alta y edición de una prenda. Dueño: Integrante 2.
 * Layout: activity_agregar_prenda.xml
 *
 * <p>Sin {@link Constantes#EXTRA_PRENDA_ID}: alta. Con el extra: edición (precarga los datos y
 * actualiza la misma fila). Flujo: formulario → validación → PrendaDao (en DbExecutor) → cerrar.
 *
 * <p>Valores que se guardan (los mismos que DatosDemo y que entiende GeneradorOutfits):
 * temporadas PRIMAVERA, VERANO, OTOÑO, INVIERNO, TODO_EL_AÑO · ocasiones CASUAL, TRABAJO,
 * FORMAL, DEPORTE, FIESTA · color con su nombre ("Beige") y hex · etiquetas "#lino,#fresco".
 *
 * <p>Pendiente (paso 5 y 6): foto con cámara / galería y remoción de fondo.
 */
public class AgregarPrendaActivity extends AppCompatActivity {

    private static final String CLAVE_COLOR_NOMBRE = "color_nombre";
    private static final String CLAVE_COLOR_HEX = "color_hex";
    private static final String CLAVE_TAGS = "tags";

    private static final String TODO_EL_ANIO = "TODO_EL_AÑO";

    /** Una opción de color: nombre que se guarda y su color. */
    private static class OpcionColor {
        final String nombre;
        final int color;

        OpcionColor(String nombre, int color) {
            this.nombre = nombre;
            this.color = color;
        }
    }

    private long prendaId = -1;            // -1 = alta de una nueva prenda
    private Prenda prendaEditada;          // fila original en modo edición (conserva fotos, estado, usos)
    private String tipoOriginal;           // para no marcar "Playera" con "Camisa" si no lo desmarco de la casilla (chip component)
    private int chipCategoriaOriginal = View.NO_ID;     // Guardado de categoria inicial para comparar y guardar si cambió

    private String colorNombre;            // null = sin elegir
    private String colorHex;
    private final ArrayList<String> tags = new ArrayList<>();

    private EditText etNombre, etMarca, etMaterial;
    private ChipGroup chipGroupCategoria, chipGroupTemporada, chipGroupOcasion, chipGroupTags;
    private RadioGroup rgNivelAbrigo;
    private MaterialSwitch switchLluvia;
    private TextView txtColorDetectado;
    private ImageView imgPrendaProcesada;
    private MaterialButton btnGuardar;

    // Paleta fija del layout: id de la muestra → (nombre, color)
    private final int[] idsMuestra = {R.id.colorMarfil, R.id.colorBeige, R.id.colorSalvia,
            R.id.colorGris, R.id.colorNegro};
    private final int[] idsCheck = {R.id.checkMarfil, R.id.checkBeige, R.id.checkSalvia,
            R.id.checkGris, R.id.checkNegro, R.id.checkOtro};
    private final int[] idsTexto = {R.id.txtColorMarfil, R.id.txtColorBeige, R.id.txtColorSalvia,
            R.id.txtColorGris, R.id.txtColorNegro, R.id.txtColorOtro};
    private OpcionColor[] paleta;
    private OpcionColor[] otrosColores;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agregar_prenda);

        prendaId = getIntent().getLongExtra(Constantes.EXTRA_PRENDA_ID, -1);

        etNombre = findViewById(R.id.etNombrePrenda);
        etMarca = findViewById(R.id.etMarca);
        etMaterial = findViewById(R.id.etMaterial);
        chipGroupCategoria = findViewById(R.id.chipGroupCategoria);
        chipGroupTemporada = findViewById(R.id.chipGroupTemporada);
        chipGroupOcasion = findViewById(R.id.chipGroupOcasion);
        chipGroupTags = findViewById(R.id.chipGroupTags);
        rgNivelAbrigo = findViewById(R.id.rgNivelAbrigo);
        switchLluvia = findViewById(R.id.switchLluvia);
        txtColorDetectado = findViewById(R.id.txtColorDetectado);
        imgPrendaProcesada = findViewById(R.id.imgPrendaProcesada);
        btnGuardar = findViewById(R.id.btnGuardarPrenda);

        crearPaletas();
        configurarColores();
        configurarTemporadas();
        ocultarResultadoFoto(); // paso 5: se muestra cuando haya foto

        findViewById(R.id.btnAtras).setOnClickListener(v -> finish());
        findViewById(R.id.btnAyuda).setOnClickListener(v -> mostrarAyuda());
        findViewById(R.id.btnAgregarTag).setOnClickListener(v -> pedirTag());
        btnGuardar.setOnClickListener(v -> guardar());

        if (prendaId != -1) {
            ((TextView) findViewById(R.id.txtTituloAgregar)).setText(R.string.prendas_titulo_editar);
            btnGuardar.setText(R.string.prendas_guardar_cambios);
        }

        if (savedInstanceState != null) {
            // Al rotar: los EditText, chips, radio y switch se restauran solos (tienen id).
            colorNombre = savedInstanceState.getString(CLAVE_COLOR_NOMBRE);
            colorHex = savedInstanceState.getString(CLAVE_COLOR_HEX);
            ArrayList<String> guardados = savedInstanceState.getStringArrayList(CLAVE_TAGS);
            if (guardados != null) tags.addAll(guardados);
        }
        pintarColorSeleccionado();
        pintarTags();

        if (prendaId != -1) {
            cargarPrenda(savedInstanceState == null);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(CLAVE_COLOR_NOMBRE, colorNombre);
        outState.putString(CLAVE_COLOR_HEX, colorHex);
        outState.putStringArrayList(CLAVE_TAGS, tags);
    }

    // =====================================================================
    // Modo edición
    // =====================================================================

    /** @param llenarFormulario false al rotar: el formulario ya tiene lo que el usuario cambió. */
    private void cargarPrenda(boolean llenarFormulario) {
        btnGuardar.setEnabled(false);
        DbExecutor.ejecutar(() -> {
            Prenda p = new PrendaDao(this).obtener(prendaId);
            DbExecutor.enUi(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (p == null || PrendaDao.ESTADO_ELIMINADA.equals(p.getEstado())) {
                    Toast.makeText(this, R.string.prendas_no_existe, Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                prendaEditada = p;
                tipoOriginal = p.getTipo();
                chipCategoriaOriginal = chipDeCategoria(p);
                if (llenarFormulario) llenarFormulario(p);
                btnGuardar.setEnabled(true);
            });
        });
    }

    private void llenarFormulario(Prenda p) {
        etNombre.setText(p.getNombre());
        etMarca.setText(p.getMarca());
        etMaterial.setText(p.getMaterial());
        chipGroupCategoria.check(chipCategoriaOriginal);

        colorNombre = p.getColor();
        colorHex = p.getColorHex();
        pintarColorSeleccionado();

        chipGroupTemporada.clearCheck();
        for (String t : p.getTemporadasLista()) {
            String c = clave(t);
            if (c.equals("PRIMAVERA")) chipGroupTemporada.check(R.id.chipPrimavera);
            else if (c.equals("VERANO")) chipGroupTemporada.check(R.id.chipVerano);
            else if (c.equals("OTONO")) chipGroupTemporada.check(R.id.chipOtono);
            else if (c.equals("INVIERNO")) chipGroupTemporada.check(R.id.chipInvierno);
            else if (c.startsWith("TODO")) chipGroupTemporada.check(R.id.chipTodoAnio);
        }

        if (p.getNivelAbrigo() >= 3) rgNivelAbrigo.check(R.id.rbAbrigoAlto);
        else if (p.getNivelAbrigo() == 2) rgNivelAbrigo.check(R.id.rbAbrigoMedio);
        else rgNivelAbrigo.check(R.id.rbAbrigoLigero);
        switchLluvia.setChecked(p.isAptaLluvia());

        chipGroupOcasion.clearCheck();
        for (String o : p.getOcasionesLista()) {
            String c = clave(o);
            if (c.equals("CASUAL")) chipGroupOcasion.check(R.id.chipOcasionCasual);
            else if (c.equals("TRABAJO") || c.equals(Constantes.CODIGO_SMART)) chipGroupOcasion.check(R.id.chipOcasionTrabajo);
            else if (c.equals("FORMAL")) chipGroupOcasion.check(R.id.chipOcasionFormal);
            else if (c.equals("DEPORTE")) chipGroupOcasion.check(R.id.chipOcasionDeporte);
            else if (c.equals("FIESTA")) chipGroupOcasion.check(R.id.chipOcasionFiesta);
        }

        tags.clear();
        tags.addAll(p.getEtiquetasLista());
        pintarTags();
    }

    /** Chip de categoría que corresponde a la prenda guardada. */
    private int chipDeCategoria(Prenda p) {
        String cat = p.getCategoria();
        String tipo = clave(p.getTipo() == null ? "" : p.getTipo());
        if (Constantes.CAT_VESTIDO.equals(cat)) return R.id.chipVestido;
        if (Constantes.CAT_ABRIGO.equals(cat)) return R.id.chipAbrigo;
        if (Constantes.CAT_CALZADO.equals(cat)) return R.id.chipCalzado;
        if (Constantes.CAT_ACCESORIO.equals(cat)) return R.id.chipAccesorio;
        if (Constantes.CAT_INFERIOR.equals(cat)) {
            return tipo.contains("FALDA") ? R.id.chipFalda : R.id.chipPantalon;
        }
        if (tipo.contains("SUETER") || tipo.contains("SWEATER") || tipo.contains("SUDADERA") || tipo.contains("TOP")) {
            return R.id.chipSweater;
        }
        return R.id.chipCamisa;
    }

    // =====================================================================
    // Guardar
    // =====================================================================

    private void guardar() {
        int chipCategoria = chipGroupCategoria.getCheckedChipId();
        if (chipCategoria == View.NO_ID) {
            aviso(R.string.prendas_falta_categoria);
            return;
        }
        if (colorNombre == null) {
            aviso(R.string.prendas_falta_color);
            return;
        }
        List<String> temporadas = temporadasElegidas();
        if (temporadas.isEmpty()) {
            aviso(R.string.prendas_falta_temporada);
            return;
        }

        String[] catYTipo = categoriaYTipo(chipCategoria);
        // En edición se conserva el tipo original ("Playera", "Blazer"…) si no se cambió el chip
        String tipo = (prendaEditada != null && chipCategoria == chipCategoriaOriginal && tipoOriginal != null)
                ? tipoOriginal : catYTipo[1];

        Prenda p = prendaEditada != null ? prendaEditada : new Prenda();
        String nombre = texto(etNombre);
        p.setNombre(nombre.isEmpty() ? tipo + " " + colorNombre.toLowerCase(Locale.ROOT) : nombre);
        p.setCategoria(catYTipo[0]);
        p.setTipo(tipo);
        p.setColor(colorNombre);
        p.setColorHex(colorHex);
        p.setTemporadas(Prenda.unir(temporadas));
        p.setNivelAbrigo(nivelAbrigo());
        p.setAptaLluvia(switchLluvia.isChecked());
        p.setOcasiones(Prenda.unir(ocasionesElegidas()));
        p.setMarca(nuloSiVacio(texto(etMarca)));
        p.setMaterial(nuloSiVacio(texto(etMaterial)));
        p.setEtiquetas(Prenda.unir(tags));

        boolean esAlta = prendaEditada == null;
        if (esAlta) {
            p.setUsuarioId(new SessionManager(this).getUsuarioId());
            p.setEstado(Constantes.PRENDA_DISPONIBLE);
        }

        btnGuardar.setEnabled(false);
        DbExecutor.ejecutar(() -> {
            PrendaDao dao = new PrendaDao(this);
            boolean ok;
            try {
                ok = esAlta ? dao.insertar(p) != -1 : dao.actualizar(p) > 0;
            } catch (Exception e) {
                ok = false;
            }
            boolean exito = ok;
            DbExecutor.enUi(() -> {
                if (exito) {
                    aviso(esAlta ? R.string.prendas_guardada : R.string.prendas_actualizada);
                    finish();
                } else {
                    btnGuardar.setEnabled(true);
                    aviso(R.string.prendas_error_guardar);
                }
            });
        });
    }

    /** [categoría, tipo] según el chip. */
    private String[] categoriaYTipo(int chipId) {
        if (chipId == R.id.chipSweater) return new String[]{Constantes.CAT_SUPERIOR, "Suéter"};
        if (chipId == R.id.chipPantalon) return new String[]{Constantes.CAT_INFERIOR, "Pantalón"};
        if (chipId == R.id.chipFalda) return new String[]{Constantes.CAT_INFERIOR, "Falda"};
        if (chipId == R.id.chipVestido) return new String[]{Constantes.CAT_VESTIDO, "Vestido"};
        if (chipId == R.id.chipAbrigo) return new String[]{Constantes.CAT_ABRIGO, "Abrigo"};
        if (chipId == R.id.chipCalzado) return new String[]{Constantes.CAT_CALZADO, "Calzado"};
        if (chipId == R.id.chipAccesorio) return new String[]{Constantes.CAT_ACCESORIO, "Accesorio"};
        return new String[]{Constantes.CAT_SUPERIOR, "Camisa"};
    }

    private List<String> temporadasElegidas() {
        List<String> lista = new ArrayList<>();
        if (marcado(R.id.chipTodoAnio)) {
            lista.add(TODO_EL_ANIO);
            return lista;
        }
        if (marcado(R.id.chipPrimavera)) lista.add("PRIMAVERA");
        if (marcado(R.id.chipVerano)) lista.add("VERANO");
        if (marcado(R.id.chipOtono)) lista.add("OTOÑO");
        if (marcado(R.id.chipInvierno)) lista.add("INVIERNO");
        return lista;
    }

    private List<String> ocasionesElegidas() {
        List<String> lista = new ArrayList<>();
        if (marcado(R.id.chipOcasionCasual)) lista.add(Constantes.CODIGO_CASUAL);
        if (marcado(R.id.chipOcasionTrabajo)) lista.add("TRABAJO");
        if (marcado(R.id.chipOcasionFormal)) lista.add(Constantes.CODIGO_FORMAL);
        if (marcado(R.id.chipOcasionDeporte)) lista.add(Constantes.CODIGO_DEPORTE);
        if (marcado(R.id.chipOcasionFiesta)) lista.add(Constantes.CODIGO_FIESTA);
        return lista;
    }

    private int nivelAbrigo() {
        int id = rgNivelAbrigo.getCheckedRadioButtonId();
        if (id == R.id.rbAbrigoAlto) return 3;
        if (id == R.id.rbAbrigoMedio) return 2;
        return 1;
    }

    // =====================================================================
    // Temporadas: "Todo el año" excluye a las demás
    // =====================================================================

    private void configurarTemporadas() {
        int[] estaciones = {R.id.chipPrimavera, R.id.chipVerano, R.id.chipOtono, R.id.chipInvierno};
        Chip todoAnio = findViewById(R.id.chipTodoAnio);
        todoAnio.setOnCheckedChangeListener((b, marcado) -> {
            if (!marcado) return;
            for (int id : estaciones) ((Chip) findViewById(id)).setChecked(false);
        });
        for (int id : estaciones) {
            ((Chip) findViewById(id)).setOnCheckedChangeListener((b, marcado) -> {
                if (marcado) todoAnio.setChecked(false);
            });
        }
    }

    // =====================================================================
    // Colores
    // =====================================================================

    private void crearPaletas() {
        paleta = new OpcionColor[]{
                opcion(R.string.color_marfil, R.color.prenda_marfil),
                opcion(R.string.color_beige, R.color.prenda_beige),
                opcion(R.string.color_salvia, R.color.prenda_salvia),
                opcion(R.string.color_gris, R.color.prenda_gris),
                opcion(R.string.color_negro, R.color.prenda_negro),
        };
        otrosColores = new OpcionColor[]{
                opcion(R.string.color_blanco, R.color.prenda_blanco),
                opcion(R.string.color_marino, R.color.prenda_marino),
                opcion(R.string.color_terracota, R.color.prenda_terracota),
                opcion(R.string.prendas_color_celeste, R.color.prenda_celeste),
                opcion(R.string.prendas_color_verde, R.color.prenda_verde),
                new OpcionColor(getString(R.string.prendas_color_azul), Color.parseColor("#3A6EA5")),
                new OpcionColor(getString(R.string.prendas_color_cafe), Color.parseColor("#6F4E37")),
                new OpcionColor(getString(R.string.prendas_color_rojo), Color.parseColor("#B23A3A")),
                new OpcionColor(getString(R.string.prendas_color_rosa), Color.parseColor("#E8A0B4")),
                new OpcionColor(getString(R.string.prendas_color_amarillo), Color.parseColor("#E9C46A")),
                new OpcionColor(getString(R.string.prendas_color_morado), Color.parseColor("#7B5EA7")),
        };
    }

    private OpcionColor opcion(@StringRes int nombre, @ColorRes int color) {
        return new OpcionColor(getString(nombre), ContextCompat.getColor(this, color));
    }

    private void configurarColores() {
        for (int i = 0; i < idsMuestra.length; i++) {
            OpcionColor op = paleta[i];
            findViewById(idsMuestra[i]).setOnClickListener(v -> elegirColor(op));
        }
        findViewById(R.id.colorOtro).setOnClickListener(v -> elegirOtroColor());
    }

    private void elegirColor(OpcionColor op) {
        colorNombre = op.nombre;
        colorHex = String.format("#%06X", 0xFFFFFF & op.color);
        pintarColorSeleccionado();
    }

    private void elegirOtroColor() {
        String[] nombres = new String[otrosColores.length];
        for (int i = 0; i < otrosColores.length; i++) nombres[i] = otrosColores[i].nombre;
        new AlertDialog.Builder(this)
                .setTitle(R.string.prendas_otro_color_titulo)
                .setItems(nombres, (d, i) -> elegirColor(otrosColores[i]))
                .show();
    }

    /** Marca la muestra elegida (check + texto en verde). Si no es de la paleta fija, marca "Otro". */
    private void pintarColorSeleccionado() {
        int indice = -1; // posición en idsCheck / idsTexto
        if (colorNombre != null) {
            indice = idsCheck.length - 1; // "Otro" por defecto
            for (int i = 0; i < paleta.length; i++) {
                if (clave(paleta[i].nombre).equals(clave(colorNombre))) indice = i;
            }
        }
        for (int i = 0; i < idsCheck.length; i++) {
            boolean sel = i == indice;
            findViewById(idsCheck[i]).setVisibility(sel ? View.VISIBLE : View.GONE);
            TextView txt = findViewById(idsTexto[i]);
            txt.setTextColor(ContextCompat.getColor(this, sel ? R.color.primario : R.color.texto_secundario));
            txt.setTypeface(null, sel ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }

        // "Otro" muestra el nombre y el color elegido
        ImageView otro = findViewById(R.id.colorOtro);
        TextView txtOtro = findViewById(R.id.txtColorOtro);
        int color = colorActual();
        if (indice == idsCheck.length - 1) {
            txtOtro.setText(colorNombre);
            otro.setBackgroundTintList(ColorStateList.valueOf(color));
            otro.setImageAlpha(0); // se ve solo el círculo de color con el check encima
        } else {
            txtOtro.setText(R.string.color_otro);
            otro.setBackgroundTintList(null);
            otro.setImageAlpha(255);
        }

        txtColorDetectado.setText(colorNombre != null ? colorNombre : getString(R.string.prendas_color_sin_elegir));
        // Vista previa sin foto: el gancho del color elegido
        imgPrendaProcesada.setImageTintList(ColorStateList.valueOf(colorNombre != null
                ? color : ContextCompat.getColor(this, R.color.texto_deshabilitado)));
    }

    private int colorActual() {
        try {
            if (colorHex != null) return Color.parseColor(colorHex);
        } catch (IllegalArgumentException ignored) {
            // hex inválido
        }
        return Color.GRAY;
    }

    // =====================================================================
    // Etiquetas
    // =====================================================================

    private void pedirTag() {
        EditText input = new EditText(this);
        input.setHint(R.string.prendas_tag_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);
        FrameLayout contenedor = new FrameLayout(this);
        int margen = getResources().getDimensionPixelSize(R.dimen.margen_pantalla);
        contenedor.setPadding(margen, margen / 2, margen, 0);
        contenedor.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(R.string.prendas_tag_titulo)
                .setView(contenedor)
                .setNegativeButton(R.string.prendas_cancelar, null)
                .setPositiveButton(R.string.prendas_tag_agregar, (d, w) -> agregarTags(input.getText().toString()))
                .show();
    }

    /** Acepta varias separadas por coma o espacio. Se guardan con '#', sin repetir. */
    private void agregarTags(String entrada) {
        for (String parte : entrada.split("[,\\s]+")) {
            String limpio = parte.trim().replace("#", "");
            if (limpio.isEmpty()) continue;
            String tag = "#" + limpio.toLowerCase(Locale.ROOT);
            if (!tags.contains(tag)) tags.add(tag);
        }
        pintarTags();
    }

    private void pintarTags() {
        chipGroupTags.removeAllViews();
        for (String tag : tags) {
            Chip chip = new Chip(this); // mismo aspecto que el estilo ChipEtiqueta del layout
            chip.setText(tag);
            chip.setChipBackgroundColorResource(R.color.superficie_variante);
            chip.setChipStrokeWidth(0f);
            chip.setTextColor(ContextCompat.getColor(this, R.color.texto_principal));
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> {
                tags.remove(tag);
                pintarTags();
            });
            chipGroupTags.addView(chip);
        }
    }

    // =====================================================================
    // Varios
    // =====================================================================

    /** Sin foto todavía: se ocultan el resultado de la remoción de fondo y la precisión. */
    private void ocultarResultadoFoto() {
        findViewById(R.id.layoutResultadoFondo).setVisibility(View.GONE);
        findViewById(R.id.txtPrecisionIa).setVisibility(View.GONE);
        ((View) findViewById(R.id.imgOriginal).getParent()).setVisibility(View.GONE);
    }

    private void mostrarAyuda() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.prendas_ayuda_titulo)
                .setMessage(R.string.prendas_ayuda_msg)
                .setPositiveButton(R.string.prendas_entendido, null)
                .show();
    }

    private boolean marcado(int chipId) {
        return ((Chip) findViewById(chipId)).isChecked();
    }

    private void aviso(@StringRes int mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }

    private static String texto(EditText et) {
        return et.getText().toString().trim();
    }

    private static String nuloSiVacio(String s) {
        return s.isEmpty() ? null : s;
    }

    /** Mayúsculas y sin acentos, para comparar ("Otoño" == "OTONO"). */
    private static String clave(String s) {
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
    }
}
