package com.example.armariointeligente.activities;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.example.armariointeligente.utils.ImagenUtils;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.File;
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
 * <p>Foto: cámara ({@code TakePicture} + FileProvider, con permiso CAMERA en tiempo de ejecución)
 * o galería ({@code GetContent}). La imagen se escala y se guarda en files/prendas/ con
 * {@link ImagenUtils}; si el usuario sale sin guardar, el archivo nuevo se borra.
 *
 * <p>Pendiente (paso 6): remoción de fondo.
 */
public class AgregarPrendaActivity extends AppCompatActivity {

    private static final String CLAVE_COLOR_NOMBRE = "color_nombre";
    private static final String CLAVE_COLOR_HEX = "color_hex";
    private static final String CLAVE_TAGS = "tags";
    private static final String CLAVE_FOTO_NUEVA = "foto_nueva";
    private static final String CLAVE_ARCHIVO_CAMARA = "archivo_camara";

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

    // Foto
    private String fotoNueva;              // foto tomada en esta pantalla y aún no guardada en la BD
    private File archivoCamara;            // temporal en cache/fotos/ donde escribe la app de cámara
    private boolean guardado;              // true tras guardar: la foto nueva ya pertenece a la prenda
    private ActivityResultLauncher<Uri> lanzadorCamara;
    private ActivityResultLauncher<String> lanzadorGaleria;
    private ActivityResultLauncher<String> lanzadorPermiso;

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
        registrarLanzadores(); // deben registrarse antes de que la Activity arranque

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
        findViewById(R.id.btnTomarFoto).setOnClickListener(v -> tomarFoto());
        findViewById(R.id.btnGaleria).setOnClickListener(v -> lanzadorGaleria.launch("image/*"));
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
            fotoNueva = savedInstanceState.getString(CLAVE_FOTO_NUEVA);
            String camara = savedInstanceState.getString(CLAVE_ARCHIVO_CAMARA);
            if (camara != null) archivoCamara = new File(camara);
        }
        if (fotoNueva != null) mostrarFoto(fotoNueva, fotoNueva);
        pintarColorSeleccionado();
        pintarTags();
        actualizarPasos();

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
        // La app de cámara puede cerrar nuestro proceso: hay que recordar dónde iba a escribir
        outState.putString(CLAVE_FOTO_NUEVA, fotoNueva);
        outState.putString(CLAVE_ARCHIVO_CAMARA, archivoCamara == null ? null : archivoCamara.getAbsolutePath());
    }

    @Override
    protected void onDestroy() {
        // Salir sin guardar: la foto nueva quedaría huérfana en files/prendas/
        if (isFinishing()) {
            if (!guardado) ImagenUtils.borrar(fotoNueva);
            if (archivoCamara != null) ImagenUtils.borrar(archivoCamara.getAbsolutePath());
        }
        super.onDestroy();
    }

    // =====================================================================
    // Foto: cámara y galería
    // =====================================================================

    private void registrarLanzadores() {
        lanzadorCamara = registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
            if (archivoCamara == null) return;
            if (Boolean.TRUE.equals(ok) && archivoCamara.length() > 0) {
                procesarImagen(Uri.fromFile(archivoCamara));
            } else {
                ImagenUtils.borrar(archivoCamara.getAbsolutePath()); // el usuario canceló
                archivoCamara = null;
            }
        });
        lanzadorGaleria = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) procesarImagen(uri);
        });
        lanzadorPermiso = registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
            if (Boolean.TRUE.equals(concedido)) abrirCamara();
            else aviso(R.string.prendas_permiso_camara);
        });
    }

    /**
     * El manifiesto declara CAMERA, así que Android exige pedirlo en tiempo de ejecución
     * incluso para abrir la app de cámara del sistema.
     */
    private void tomarFoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            abrirCamara();
        } else {
            lanzadorPermiso.launch(Manifest.permission.CAMERA);
        }
    }

    private void abrirCamara() {
        try {
            archivoCamara = ImagenUtils.crearArchivoCamara(this);
            lanzadorCamara.launch(ImagenUtils.uriParaCamara(this, archivoCamara));
        } catch (ActivityNotFoundException e) {
            aviso(R.string.prendas_sin_camara);
        } catch (Exception e) {
            aviso(R.string.prendas_error_foto);
        }
    }

    /** Escala y guarda la imagen en segundo plano; luego la muestra. */
    private void procesarImagen(Uri origen) {
        File temporal = archivoCamara;
        mostrarProcesando(true);
        DbExecutor.ejecutar(() -> {
            String ruta = null;
            try {
                ruta = ImagenUtils.guardarOriginal(this, origen);
            } catch (Exception ignored) {
                // se avisa abajo
            }
            if (temporal != null) ImagenUtils.borrar(temporal.getAbsolutePath());
            String resultado = ruta;
            DbExecutor.enUi(() -> {
                archivoCamara = null;
                if (isDestroyed()) {
                    ImagenUtils.borrar(resultado);
                    return;
                }
                mostrarProcesando(false);
                if (resultado == null) {
                    aviso(R.string.prendas_error_foto);
                    return;
                }
                ImagenUtils.borrar(fotoNueva); // si ya había tomado otra sin guardar
                fotoNueva = resultado;
                mostrarFoto(resultado, resultado);
                pintarColorSeleccionado();
                actualizarPasos();
            });
        });
    }

    /**
     * @param principal la imagen grande (sin fondo si existe)
     * @param original  la miniatura "ORIGINAL"
     */
    private void mostrarFoto(String principal, String original) {
        imgPrendaProcesada.setImageTintList(null);
        imgPrendaProcesada.setImageURI(Uri.fromFile(new File(principal)));

        ImageView imgOriginal = findViewById(R.id.imgOriginal);
        imgOriginal.setImageURI(Uri.fromFile(new File(original)));
        ((View) imgOriginal.getParent()).setVisibility(View.VISIBLE);

        // Paso 6 cambia estos textos según el resultado de la API de fondo
        findViewById(R.id.layoutResultadoFondo).setVisibility(View.VISIBLE);
        boolean sinFondo = !principal.equals(original);
        ((TextView) findViewById(R.id.txtEstadoFondo)).setText(
                sinFondo ? R.string.agregar_fondo_removido : R.string.prendas_foto_lista);
        ((TextView) findViewById(R.id.txtDetalleFondo)).setText(
                sinFondo ? R.string.agregar_fondo_detalle : R.string.prendas_foto_sin_fondo);
        findViewById(R.id.btnAjustarFondo).setVisibility(View.GONE);
    }

    private void mostrarProcesando(boolean visible) {
        findViewById(R.id.layoutProcesando).setVisibility(visible ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnTomarFoto).setEnabled(!visible);
        findViewById(R.id.btnGaleria).setEnabled(!visible);
        btnGuardar.setEnabled(!visible);
    }

    private boolean hayFoto() {
        if (fotoNueva != null) return true;
        if (prendaEditada == null) return false;
        String ruta = prendaEditada.getRutaImagen();
        return ruta != null && new File(ruta).exists();
    }

    /** Indicador 1-2-3: el paso 1 (captura) se completa cuando hay foto. */
    private void actualizarPasos() {
        boolean foto = hayFoto();
        ((ImageView) findViewById(R.id.imgPaso1)).setImageResource(foto ? R.drawable.ic_check : R.drawable.ic_camara);
        ((TextView) findViewById(R.id.txtEstadoPaso1)).setText(foto ? R.string.paso_completado : R.string.prendas_paso_pendiente);
        ((ProgressBar) findViewById(R.id.progressPasos)).setProgress(foto ? 2 : 1);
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
                // Foto que ya tenía la prenda (si no se tomó una nueva en esta pantalla)
                if (fotoNueva == null && hayFoto()) {
                    String original = p.getRutaOriginal() != null ? p.getRutaOriginal() : p.getRutaImagen();
                    mostrarFoto(p.getRutaImagen(), original);
                }
                pintarColorSeleccionado();
                actualizarPasos();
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

        // Foto nueva: reemplaza a la anterior. La versión sin fondo vieja ya no corresponde.
        String originalAnterior = p.getRutaOriginal();
        String sinFondoAnterior = p.getRutaSinFondo();
        boolean cambioFoto = fotoNueva != null;
        if (cambioFoto) {
            p.setRutaOriginal(fotoNueva);
            p.setRutaSinFondo(null); // paso 6: aquí irá el PNG de la API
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
            if (ok && cambioFoto && !esAlta) {
                // Ya guardada la nueva, se borran los archivos de la foto anterior
                ImagenUtils.borrar(originalAnterior);
                ImagenUtils.borrar(sinFondoAnterior);
            }
            boolean exito = ok;
            DbExecutor.enUi(() -> {
                if (exito) {
                    guardado = true;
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
        // Vista previa sin foto: el gancho del color elegido (con foto no se tiñe)
        if (!hayFoto()) {
            imgPrendaProcesada.setImageTintList(ColorStateList.valueOf(colorNombre != null
                    ? color : ContextCompat.getColor(this, R.color.texto_deshabilitado)));
        }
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
