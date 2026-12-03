package com.example.armariointeligente.activities;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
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
import com.example.armariointeligente.network.FondoApi;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.ImagenUtils;
import com.example.armariointeligente.utils.PrendaFormato;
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
 * <p>Asistente de 3 pasos en la misma pantalla (se muestra una sección a la vez):
 * <ol>
 *   <li>Captura: foto con cámara o galería y quitar el fondo. "Continuar sin foto" permite seguir
 *       si la cámara falla (la prenda se muestra con el gancho).</li>
 *   <li>Edición: clasificación. "Revisar" valida tipo, color y temporada.</li>
 *   <li>Confirmación: resumen de lo que se guardará; "Editar" vuelve al paso 2. Si la API sigue
 *       quitando el fondo, "Guardar" espera a que termine.</li>
 * </ol>
 * El indicador de pasos se pinta según el paso actual y se puede tocar para volver. Atrás
 * (barra, botón y sistema) retrocede un paso. Al editar se empieza en el paso 2.
 *
 * <p>Valores que se guardan (los mismos que DatosDemo y que entiende GeneradorOutfits):
 * temporadas PRIMAVERA, VERANO, OTOÑO, INVIERNO, TODO_EL_AÑO · ocasiones CASUAL, TRABAJO,
 * FORMAL, DEPORTE, FIESTA · color con su nombre ("Beige") y hex · etiquetas "#lino,#fresco".
 *
 * <p>Foto: cámara ({@code TakePicture} + FileProvider, con permiso CAMERA en tiempo de ejecución)
 * o galería ({@code GetContent}). La imagen se escala y se guarda en files/prendas/ con
 * {@link ImagenUtils} y en seguida se envía a {@link FondoApi} para quitarle el fondo.
 *
 * <p>Fondo: el usuario elige qué versión usar tocando la miniatura o con "Ajustar".
 * "Sin fondo" guarda ruta_original + ruta_sin_fondo; "Original" guarda solo ruta_original y
 * borra el PNG (volver a la versión sin fondo implica llamar otra vez a la API). Si la API
 * falla, se guarda la original y se ofrece "Reintentar". Los archivos que no terminan
 * guardados (salir sin guardar, foto reemplazada) se borran.
 */
public class AgregarPrendaActivity extends AppCompatActivity {

    private static final String CLAVE_COLOR_NOMBRE = "color_nombre";
    private static final String CLAVE_COLOR_HEX = "color_hex";
    private static final String CLAVE_TAGS = "tags";
    private static final String CLAVE_FOTO_NUEVA = "foto_nueva";
    private static final String CLAVE_FONDO_NUEVO = "fondo_nuevo";
    private static final String CLAVE_USAR_SIN_FONDO = "usar_sin_fondo";
    private static final String CLAVE_ERROR_FONDO = "error_fondo";
    private static final String CLAVE_ERROR_REINTENTABLE = "error_reintentable";
    private static final String CLAVE_MODELO = "modelo_fondo";
    private static final String CLAVE_ARCHIVO_CAMARA = "archivo_camara";
    private static final String CLAVE_PASO = "paso";

    // Pasos del asistente (indicador 1-2-3 del layout)
    private static final int PASO_CAPTURA = 1;
    private static final int PASO_EDICION = 2;
    private static final int PASO_CONFIRMACION = 3;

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

    // Foto y fondo (los "nuevos" son archivos creados en esta pantalla y aún no guardados en la BD)
    private String fotoNueva;              // original nueva (JPEG)
    private String fondoNuevo;             // versión sin fondo nueva (PNG de la API)
    private boolean usarSinFondo = true;   // elección del usuario; por defecto, sin fondo
    private String errorFondo;             // último error de la API (null = sin error)
    private boolean errorReintentable;
    private String modeloFondo;            // modelo que procesó la foto (header X-Model-Used)
    private boolean procesando;
    private File archivoCamara;            // temporal en cache/fotos/ donde escribe la app de cámara
    private boolean guardado;              // true tras guardar: los archivos nuevos ya pertenecen a la prenda
    private ActivityResultLauncher<Uri> lanzadorCamara;
    private ActivityResultLauncher<String> lanzadorGaleria;
    private ActivityResultLauncher<String> lanzadorPermiso;

    private EditText etNombre, etMarca, etMaterial;
    private ChipGroup chipGroupCategoria, chipGroupTemporada, chipGroupOcasion, chipGroupTags;
    private RadioGroup rgNivelAbrigo;
    private MaterialSwitch switchLluvia;
    private TextView txtColorDetectado;
    private ImageView imgPrendaProcesada;
    private MaterialButton btnSiguiente;   // Siguiente / Revisar / Guardar según el paso
    private MaterialButton btnPasoAtras;   // Atrás / Editar

    // Asistente
    private int paso = PASO_CAPTURA;
    private boolean cargandoPrenda;        // modo edición: aún no llegan los datos de la BD
    private boolean guardando;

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
        btnSiguiente = findViewById(R.id.btnPasoSiguiente);
        btnPasoAtras = findViewById(R.id.btnPasoAtras);

        crearPaletas();
        configurarColores();
        configurarTemporadas();
        ocultarResultadoFoto(); // se muestra cuando haya foto

        findViewById(R.id.btnAtras).setOnClickListener(v -> retroceder());
        findViewById(R.id.btnAyuda).setOnClickListener(v -> mostrarAyuda());
        findViewById(R.id.btnAgregarTag).setOnClickListener(v -> pedirTag());
        findViewById(R.id.btnTomarFoto).setOnClickListener(v -> tomarFoto());
        findViewById(R.id.btnGaleria).setOnClickListener(v -> lanzadorGaleria.launch("image/*"));
        findViewById(R.id.layoutMiniatura).setOnClickListener(v -> intercambiarFoto());
        findViewById(R.id.btnAjustarFondo).setOnClickListener(v -> ajustarFondo());
        findViewById(R.id.btnSinFoto).setOnClickListener(v -> irAPaso(PASO_EDICION));
        btnSiguiente.setOnClickListener(v -> avanzar());
        btnPasoAtras.setOnClickListener(v -> retroceder());
        configurarIndicador();
        // El botón Atrás del sistema retrocede un paso; en el paso 1 cierra la pantalla
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                retroceder();
            }
        });

        if (prendaId != -1) {
            ((TextView) findViewById(R.id.txtTituloAgregar)).setText(R.string.prendas_titulo_editar);
            paso = PASO_EDICION; // al editar se empieza por los datos; la foto queda a un toque
        }

        if (savedInstanceState != null) {
            paso = savedInstanceState.getInt(CLAVE_PASO, paso);
            // Al rotar: los EditText, chips, radio y switch se restauran solos (tienen id).
            colorNombre = savedInstanceState.getString(CLAVE_COLOR_NOMBRE);
            colorHex = savedInstanceState.getString(CLAVE_COLOR_HEX);
            ArrayList<String> guardados = savedInstanceState.getStringArrayList(CLAVE_TAGS);
            if (guardados != null) tags.addAll(guardados);
            fotoNueva = savedInstanceState.getString(CLAVE_FOTO_NUEVA);
            fondoNuevo = savedInstanceState.getString(CLAVE_FONDO_NUEVO);
            usarSinFondo = savedInstanceState.getBoolean(CLAVE_USAR_SIN_FONDO, true);
            errorFondo = savedInstanceState.getString(CLAVE_ERROR_FONDO);
            errorReintentable = savedInstanceState.getBoolean(CLAVE_ERROR_REINTENTABLE);
            modeloFondo = savedInstanceState.getString(CLAVE_MODELO);
            String camara = savedInstanceState.getString(CLAVE_ARCHIVO_CAMARA);
            if (camara != null) archivoCamara = new File(camara);
        }
        mostrarFoto();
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
        outState.putInt(CLAVE_PASO, paso);
        outState.putString(CLAVE_COLOR_NOMBRE, colorNombre);
        outState.putString(CLAVE_COLOR_HEX, colorHex);
        outState.putStringArrayList(CLAVE_TAGS, tags);
        // La app de cámara puede cerrar nuestro proceso: hay que recordar dónde iba a escribir
        outState.putString(CLAVE_FOTO_NUEVA, fotoNueva);
        outState.putString(CLAVE_FONDO_NUEVO, fondoNuevo);
        outState.putBoolean(CLAVE_USAR_SIN_FONDO, usarSinFondo);
        outState.putString(CLAVE_ERROR_FONDO, errorFondo);
        outState.putBoolean(CLAVE_ERROR_REINTENTABLE, errorReintentable);
        outState.putString(CLAVE_MODELO, modeloFondo);
        outState.putString(CLAVE_ARCHIVO_CAMARA, archivoCamara == null ? null : archivoCamara.getAbsolutePath());
    }

    /**
     * Android restaura el texto, los chips y los radios DESPUÉS de onCreate: el resumen del
     * paso 3 se vuelve a pintar aquí para que no muestre el formulario vacío tras girar.
     */
    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        actualizarPasos();
    }

    @Override
    protected void onDestroy() {
        // Una respuesta que llegue después ya no tiene pantalla donde mostrarse.
        // Al rotar se cancela también: la pantalla nueva ofrece "Quitar fondo" otra vez.
        FondoApi.cancelar(this, this);
        // Salir sin guardar: los archivos nuevos quedarían huérfanos en files/prendas/
        if (isFinishing()) {
            if (!guardado) {
                ImagenUtils.borrar(fotoNueva);
                ImagenUtils.borrar(fondoNuevo);
            }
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

    /** Escala y guarda la imagen en segundo plano; luego la muestra y pide quitarle el fondo. */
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
                // Foto nueva: lo que hubiera de una foto anterior sin guardar ya no sirve
                ImagenUtils.borrar(fotoNueva);
                ImagenUtils.borrar(fondoNuevo);
                fotoNueva = resultado;
                fondoNuevo = null;
                modeloFondo = null;
                errorFondo = null;
                usarSinFondo = true;
                mostrarFoto();
                pintarColorSeleccionado();
                actualizarPasos();
                quitarFondo();
            });
        });
    }

    // =====================================================================
    // Fondo: API, elección sin fondo / original
    // =====================================================================

    /** Envía la original a la API. El resultado queda como "fondo nuevo" hasta guardar. */
    private void quitarFondo() {
        String original = rutaOriginal();
        if (original == null || procesando) return;
        errorFondo = null;
        mostrarProcesando(true);
        DbExecutor.ejecutar(() -> {
            byte[] jpeg;
            try {
                jpeg = ImagenUtils.leerBytes(original);
            } catch (Exception e) {
                DbExecutor.enUi(() -> fondoFallo(getString(R.string.prendas_error_foto), true));
                return;
            }
            DbExecutor.enUi(() -> {
                if (isDestroyed()) return;
                FondoApi.quitarFondo(this, jpeg, this, new FondoApi.Listener() {
                    @Override
                    public void onExito(FondoApi.Resultado r) {
                        guardarPng(r);
                    }

                    @Override
                    public void onError(FondoApi.ErrorFondo e) {
                        fondoFallo(e.mensaje, e.reintentable);
                    }
                });
            });
        });
    }

    /** El PNG llega en el hilo principal: se escribe en disco en segundo plano. */
    private void guardarPng(FondoApi.Resultado r) {
        DbExecutor.ejecutar(() -> {
            String ruta;
            try {
                ruta = ImagenUtils.guardarPngSinFondo(this, r.png);
            } catch (Exception e) {
                DbExecutor.enUi(() -> fondoFallo(getString(R.string.prendas_error_foto), true));
                return;
            }
            DbExecutor.enUi(() -> {
                if (isDestroyed()) {
                    ImagenUtils.borrar(ruta);
                    return;
                }
                ImagenUtils.borrar(fondoNuevo); // un resultado anterior sin guardar
                fondoNuevo = ruta;
                modeloFondo = r.modelo;
                usarSinFondo = true;
                mostrarProcesando(false);
                mostrarFoto();
                actualizarPasos();
            });
        });
    }

    private void fondoFallo(String mensaje, boolean reintentable) {
        if (isDestroyed()) return;
        errorFondo = mensaje;
        errorReintentable = reintentable;
        mostrarProcesando(false);
        mostrarFoto();
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }

    /** Tocar la miniatura: la otra versión pasa a ser la que se guarda. */
    private void intercambiarFoto() {
        if (procesando || rutaSinFondo() == null) return;
        usarSinFondo = !usarSinFondo;
        mostrarFoto();
    }

    /** "Ajustar" (si ya hay versión sin fondo) o "Quitar fondo" / "Reintentar" (si no). */
    private void ajustarFondo() {
        if (procesando) return;
        if (rutaSinFondo() == null) {
            quitarFondo();
            return;
        }
        String[] opciones = {getString(R.string.prendas_opcion_sin_fondo),
                getString(R.string.prendas_opcion_original),
                getString(R.string.prendas_opcion_repetir)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.prendas_ajustar_titulo)
                .setItems(opciones, (d, i) -> {
                    if (i == 2) {
                        quitarFondo();
                    } else {
                        usarSinFondo = i == 0;
                        mostrarFoto();
                    }
                })
                .show();
    }

    /** Original vigente: la nueva de esta pantalla o la que ya tenía la prenda. */
    private String rutaOriginal() {
        if (fotoNueva != null) return fotoNueva;
        return prendaEditada == null ? null : siExiste(prendaEditada.getRutaOriginal());
    }

    /** Versión sin fondo vigente. Si hay foto nueva, la sin fondo vieja ya no le corresponde. */
    private String rutaSinFondo() {
        if (fondoNuevo != null) return fondoNuevo;
        if (fotoNueva != null || prendaEditada == null) return null;
        return siExiste(prendaEditada.getRutaSinFondo());
    }

    private static String siExiste(String ruta) {
        return ruta != null && new File(ruta).exists() ? ruta : null;
    }

    private boolean hayFoto() {
        return rutaOriginal() != null || rutaSinFondo() != null;
    }

    /**
     * Pinta la foto grande, la miniatura y la tarjeta de estado según las dos versiones
     * disponibles y la elección del usuario.
     */
    private void mostrarFoto() {
        String original = rutaOriginal();
        String sinFondo = rutaSinFondo();
        if (original == null && sinFondo == null) {
            ocultarResultadoFoto();
            return;
        }
        boolean muestraSinFondo = sinFondo != null && (usarSinFondo || original == null);
        String principal = muestraSinFondo ? sinFondo : original;
        String otra = muestraSinFondo ? original : sinFondo;

        imgPrendaProcesada.setImageTintList(null);
        imgPrendaProcesada.setImageURI(null); // fuerza a recargar si la ruta es la misma
        imgPrendaProcesada.setImageURI(Uri.fromFile(new File(principal)));

        View miniatura = findViewById(R.id.layoutMiniatura);
        if (otra != null) {
            ImageView imgOtra = findViewById(R.id.imgOriginal);
            imgOtra.setImageTintList(null); // el layout trae un tinte gris para el icono vacío
            imgOtra.setImageURI(null);
            imgOtra.setImageURI(Uri.fromFile(new File(otra)));
            ((TextView) findViewById(R.id.txtEtiquetaMiniatura)).setText(
                    muestraSinFondo ? R.string.agregar_original : R.string.prendas_etiqueta_sin_fondo);
            miniatura.setVisibility(View.VISIBLE);
        } else {
            miniatura.setVisibility(View.GONE);
        }

        // Tarjeta de estado: qué se va a guardar y qué se puede hacer
        TextView txtEstado = findViewById(R.id.txtEstadoFondo);
        TextView txtDetalle = findViewById(R.id.txtDetalleFondo);
        TextView btnAjustar = findViewById(R.id.btnAjustarFondo);
        findViewById(R.id.layoutResultadoFondo).setVisibility(View.VISIBLE);
        if (sinFondo != null) {
            txtEstado.setText(muestraSinFondo ? R.string.agregar_fondo_removido : R.string.prendas_fondo_usara_original);
            txtDetalle.setText(muestraSinFondo ? R.string.prendas_fondo_toca_original : R.string.prendas_fondo_toca_sin_fondo);
            btnAjustar.setText(R.string.btn_ajustar);
            btnAjustar.setVisibility(View.VISIBLE);
        } else if (errorFondo != null) {
            txtEstado.setText(R.string.prendas_fondo_error);
            txtDetalle.setText(errorFondo);
            btnAjustar.setText(R.string.prendas_btn_reintentar);
            btnAjustar.setVisibility(errorReintentable ? View.VISIBLE : View.GONE);
        } else {
            txtEstado.setText(R.string.prendas_foto_lista);
            txtDetalle.setText(R.string.prendas_foto_sin_fondo);
            btnAjustar.setText(R.string.prendas_btn_quitar_fondo);
            btnAjustar.setVisibility(FondoApi.hayLlave() ? View.VISIBLE : View.GONE);
        }

        // En lugar de un % inventado, el modelo que realmente procesó la foto
        TextView txtModelo = findViewById(R.id.txtPrecisionIa);
        if (muestraSinFondo && modeloFondo != null) {
            txtModelo.setText(getString(R.string.prendas_modelo_ia, modeloFondo));
            txtModelo.setVisibility(View.VISIBLE);
        } else {
            txtModelo.setVisibility(View.GONE);
        }
    }

    private void mostrarProcesando(boolean visible) {
        procesando = visible;
        findViewById(R.id.layoutProcesando).setVisibility(visible ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnTomarFoto).setEnabled(!visible);
        findViewById(R.id.btnGaleria).setEnabled(!visible);
        findViewById(R.id.btnAjustarFondo).setEnabled(!visible);
        actualizarPasos(); // en el paso 3, "Guardar" espera a que termine la foto
    }

    // =====================================================================
    // Asistente de 3 pasos: Captura → Edición → Confirmación
    // =====================================================================

    /** Siguiente (paso 1) · Revisar (paso 2, valida) · Guardar (paso 3). */
    private void avanzar() {
        if (paso == PASO_CAPTURA) {
            irAPaso(PASO_EDICION);
        } else if (paso == PASO_EDICION) {
            if (validar()) irAPaso(PASO_CONFIRMACION);
        } else {
            guardar();
        }
    }

    /** Atrás / Editar, la flecha de la barra y el botón Atrás del sistema. */
    private void retroceder() {
        if (paso > PASO_CAPTURA) {
            irAPaso(paso - 1);
        } else {
            finish(); // onDestroy borra la foto nueva si no se guardó
        }
    }

    private void irAPaso(int nuevo) {
        paso = nuevo;
        actualizarPasos();
        ((View) findViewById(R.id.seccionEdicion).getParent().getParent()).scrollTo(0, 0);
    }

    /** Tocar un paso del indicador: volver a uno anterior, o avanzar al siguiente con sus reglas. */
    private void configurarIndicador() {
        int[] ids = {R.id.paso1, R.id.paso2, R.id.paso3};
        for (int i = 0; i < ids.length; i++) {
            int destino = i + 1;
            findViewById(ids[i]).setOnClickListener(v -> {
                if (destino < paso) irAPaso(destino);
                else if (destino == paso + 1 && btnSiguiente.isEnabled()) avanzar();
            });
        }
    }

    /** Pinta todo lo que depende del paso: secciones, indicador, botones y resumen. */
    private void actualizarPasos() {
        findViewById(R.id.seccionCaptura).setVisibility(paso == PASO_CAPTURA ? View.VISIBLE : View.GONE);
        findViewById(R.id.seccionEdicion).setVisibility(paso == PASO_EDICION ? View.VISIBLE : View.GONE);
        findViewById(R.id.seccionConfirmacion).setVisibility(paso == PASO_CONFIRMACION ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnSinFoto).setVisibility(!hayFoto() ? View.VISIBLE : View.GONE);

        pintarIndicador();
        pintarNavegacion();
        if (paso == PASO_CONFIRMACION) pintarResumen();
    }

    private void pintarIndicador() {
        int[] imgs = {R.id.imgPaso1, R.id.imgPaso2, R.id.imgPaso3};
        int[] titulos = {R.id.txtTituloPaso1, R.id.txtTituloPaso2, R.id.txtTituloPaso3};
        int[] estados = {R.id.txtEstadoPaso1, R.id.txtEstadoPaso2, R.id.txtEstadoPaso3};
        int[] iconos = {R.drawable.ic_camara, R.drawable.ic_ia, R.drawable.ic_etiqueta};
        int primario = ContextCompat.getColor(this, R.color.primario);
        int apagado = ContextCompat.getColor(this, R.color.texto_deshabilitado);
        int blanco = ContextCompat.getColor(this, R.color.blanco);

        for (int i = 0; i < 3; i++) {
            int n = i + 1;
            boolean hecho = n < paso;
            boolean actual = n == paso;
            ImageView img = findViewById(imgs[i]);
            TextView titulo = findViewById(titulos[i]);
            TextView estado = findViewById(estados[i]);

            img.setBackgroundResource(hecho || actual ? R.drawable.bg_circulo_primario : R.drawable.bg_circulo_gris);
            img.setImageResource(hecho ? R.drawable.ic_check : iconos[i]);
            img.setImageTintList(ColorStateList.valueOf(hecho || actual ? blanco : apagado));
            titulo.setTextColor(hecho || actual ? primario : apagado);

            if (actual) {
                estado.setText(R.string.paso_en_progreso);
                estado.setBackgroundResource(R.drawable.bg_pill_tag);
                estado.setTextColor(primario);
                estado.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                // El paso 1 completado sin foto lo dice, para que no parezca que falta algo
                estado.setText(hecho ? (n == PASO_CAPTURA && !hayFoto()
                        ? R.string.prendas_paso_sin_foto : R.string.paso_completado) : R.string.paso_siguiente);
                estado.setBackground(null);
                estado.setTextColor(ContextCompat.getColor(this, hecho ? R.color.texto_secundario : R.color.texto_deshabilitado));
                estado.setTypeface(null, android.graphics.Typeface.NORMAL);
            }
        }
        ((ProgressBar) findViewById(R.id.progressPasos)).setProgress(paso);
    }

    private void pintarNavegacion() {
        btnPasoAtras.setVisibility(paso > PASO_CAPTURA ? View.VISIBLE : View.GONE);
        btnPasoAtras.setText(paso == PASO_CONFIRMACION ? R.string.btn_editar : R.string.prendas_btn_atras);

        boolean habilitado = !cargandoPrenda && !guardando;
        if (paso == PASO_CAPTURA) {
            btnSiguiente.setText(R.string.prendas_btn_siguiente);
            btnSiguiente.setIconResource(R.drawable.ic_flecha_derecha);
            // Sin foto se avanza con "Continuar sin foto"; al editar, la foto no es obligatoria
            habilitado &= hayFoto() || prendaId != -1;
        } else if (paso == PASO_EDICION) {
            btnSiguiente.setText(R.string.prendas_btn_revisar);
            btnSiguiente.setIconResource(R.drawable.ic_flecha_derecha);
        } else if (procesando) {
            btnSiguiente.setText(R.string.prendas_procesando_foto);
            btnSiguiente.setIcon(null);
            habilitado = false;
        } else {
            btnSiguiente.setText(prendaId != -1 ? R.string.prendas_guardar_cambios : R.string.btn_guardar_prenda);
            btnSiguiente.setIconResource(R.drawable.ic_check);
        }
        btnSiguiente.setEnabled(habilitado);
        btnSiguiente.setAlpha(habilitado ? 1f : 0.45f); // el estilo no cambia de aspecto al deshabilitarse
    }

    /** Paso 3: muestra lo que se va a guardar, con el mismo formato que el detalle de prenda. */
    private void pintarResumen() {
        String original = rutaOriginal();
        String sinFondo = rutaSinFondo();
        boolean muestraSinFondo = sinFondo != null && (usarSinFondo || original == null);
        String ruta = muestraSinFondo ? sinFondo : original;

        ImageView img = findViewById(R.id.imgResumen);
        if (ruta != null) {
            img.setImageTintList(null);
            img.setImageURI(null);
            img.setImageURI(Uri.fromFile(new File(ruta)));
        } else {
            img.setImageResource(R.drawable.ic_gancho);
            img.setImageTintList(ColorStateList.valueOf(colorNombre != null
                    ? colorActual() : ContextCompat.getColor(this, R.color.texto_deshabilitado)));
        }
        ((TextView) findViewById(R.id.txtResumenFoto)).setText(ruta == null ? R.string.prendas_resumen_sin_foto
                : muestraSinFondo ? R.string.prendas_resumen_foto_sin_fondo : R.string.prendas_resumen_foto_original);
        findViewById(R.id.txtResumenAviso).setVisibility(procesando ? View.VISIBLE : View.GONE);

        int chip = chipGroupCategoria.getCheckedChipId();
        if (chip == View.NO_ID || colorNombre == null) return; // no se llega aquí sin validar
        Prenda vista = new Prenda();
        llenarDatos(vista, chip);
        String guion = getString(R.string.prendas_sin_dato);

        ((TextView) findViewById(R.id.txtResumenNombre)).setText(vista.getNombre());
        ((TextView) findViewById(R.id.txtResumenTipo)).setText(PrendaFormato.tipoCompleto(this, vista));
        TextView txtColor = findViewById(R.id.txtResumenColor);
        txtColor.setText(vista.getColor());
        txtColor.setCompoundDrawablesRelative(PrendaFormato.muestraColor(this, PrendaFormato.colorDe(vista)), null, null, null);
        txtColor.setCompoundDrawablePadding(getResources().getDimensionPixelSize(R.dimen.espacio_chico));
        ((TextView) findViewById(R.id.txtResumenTemporada)).setText(PrendaFormato.temporadas(this, vista));
        ((TextView) findViewById(R.id.txtResumenAbrigo)).setText(PrendaFormato.abrigoYLluvia(this, vista));
        ((TextView) findViewById(R.id.txtResumenOcasion)).setText(PrendaFormato.ocasiones(this, vista));
        String marca = vista.getMarca() == null ? "" : vista.getMarca();
        String material = vista.getMaterial() == null ? "" : vista.getMaterial();
        String marcaMaterial = (marca + (!marca.isEmpty() && !material.isEmpty() ? " · " : "") + material).trim();
        ((TextView) findViewById(R.id.txtResumenMarca)).setText(marcaMaterial.isEmpty() ? guion : marcaMaterial);
        ((TextView) findViewById(R.id.txtResumenEtiquetas)).setText(tags.isEmpty() ? guion : TextUtils.join("  ", tags));
    }

    /**
     * Revisa lo obligatorio (tipo, color y temporada). Si falta algo avisa y lleva la pantalla
     * hasta ese campo.
     */
    private boolean validar() {
        if (chipGroupCategoria.getCheckedChipId() == View.NO_ID) {
            aviso(R.string.prendas_falta_categoria);
            desplazarA(chipGroupCategoria);
            return false;
        }
        if (colorNombre == null) {
            aviso(R.string.prendas_falta_color);
            desplazarA(txtColorDetectado);
            return false;
        }
        if (temporadasElegidas().isEmpty()) {
            aviso(R.string.prendas_falta_temporada);
            desplazarA(chipGroupTemporada);
            return false;
        }
        return true;
    }

    private boolean datosCompletos() {
        return chipGroupCategoria.getCheckedChipId() != View.NO_ID && colorNombre != null
                && !temporadasElegidas().isEmpty();
    }

    /** Desplaza el ScrollView hasta la vista (suma las posiciones de sus contenedores). */
    private void desplazarA(View objetivo) {
        View scroll = (View) findViewById(R.id.seccionEdicion).getParent().getParent();
        int y = 0;
        View v = objetivo;
        while (v != null && v != scroll) {
            y += v.getTop();
            v = (View) v.getParent();
        }
        ((android.widget.ScrollView) scroll).smoothScrollTo(0, Math.max(0, y - 200));
    }

    // =====================================================================
    // Modo edición
    // =====================================================================

    /** @param llenarFormulario false al rotar: el formulario ya tiene lo que el usuario cambió. */
    private void cargarPrenda(boolean llenarFormulario) {
        cargandoPrenda = true;
        pintarNavegacion();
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
                // Si la prenda se guardó con la original, la elección arranca en "original"
                if (llenarFormulario && fotoNueva == null) {
                    usarSinFondo = siExiste(p.getRutaSinFondo()) != null;
                }
                mostrarFoto(); // la foto que ya tenía (o la nueva, si se tomó antes de rotar)
                pintarColorSeleccionado();
                cargandoPrenda = false;
                actualizarPasos();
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

    /**
     * Copia el formulario a la prenda (sin fotos). Lo usan el resumen del paso 3 y el guardado,
     * así lo que se revisa es exactamente lo que se guarda.
     */
    private void llenarDatos(Prenda p, int chipCategoria) {
        String[] catYTipo = categoriaYTipo(chipCategoria);
        // En edición se conserva el tipo original ("Playera", "Blazer"…) si no se cambió el chip
        String tipo = (prendaEditada != null && chipCategoria == chipCategoriaOriginal && tipoOriginal != null)
                ? tipoOriginal : catYTipo[1];
        String nombre = texto(etNombre);
        p.setNombre(nombre.isEmpty() ? tipo + " " + colorNombre.toLowerCase(Locale.ROOT) : nombre);
        p.setCategoria(catYTipo[0]);
        p.setTipo(tipo);
        p.setColor(colorNombre);
        p.setColorHex(colorHex);
        p.setTemporadas(Prenda.unir(temporadasElegidas()));
        p.setNivelAbrigo(nivelAbrigo());
        p.setAptaLluvia(switchLluvia.isChecked());
        p.setOcasiones(Prenda.unir(ocasionesElegidas()));
        p.setMarca(nuloSiVacio(texto(etMarca)));
        p.setMaterial(nuloSiVacio(texto(etMaterial)));
        p.setEtiquetas(Prenda.unir(tags));
    }

    private void guardar() {
        if (procesando || guardando) return;
        if (!datosCompletos()) {
            irAPaso(PASO_EDICION); // por si se llegó aquí con algo incompleto: avisa y lleva al campo
            validar();
            return;
        }
        Prenda p = prendaEditada != null ? prendaEditada : new Prenda();
        llenarDatos(p, chipGroupCategoria.getCheckedChipId());

        boolean esAlta = prendaEditada == null;
        if (esAlta) {
            p.setUsuarioId(new SessionManager(this).getUsuarioId());
            p.setEstado(Constantes.PRENDA_DISPONIBLE);
        }

        // Fotos: se guarda la original y, si el usuario eligió "sin fondo", también el PNG.
        // Todo archivo que deje de usarse (foto anterior, PNG descartado) se borra al guardar.
        List<String> candidatos = new ArrayList<>();
        candidatos.add(p.getRutaOriginal());   // los de la prenda antes de editar
        candidatos.add(p.getRutaSinFondo());
        candidatos.add(fotoNueva);
        candidatos.add(fondoNuevo);
        if (hayFoto()) {
            String sinFondo = rutaSinFondo();
            p.setRutaOriginal(rutaOriginal());
            p.setRutaSinFondo(usarSinFondo ? sinFondo : null);
        }
        List<String> sobrantes = new ArrayList<>();
        for (String ruta : candidatos) {
            if (ruta != null && !ruta.equals(p.getRutaOriginal()) && !ruta.equals(p.getRutaSinFondo())
                    && !sobrantes.contains(ruta)) {
                sobrantes.add(ruta);
            }
        }

        guardando = true;
        pintarNavegacion();
        DbExecutor.ejecutar(() -> {
            PrendaDao dao = new PrendaDao(this);
            boolean ok;
            try {
                ok = esAlta ? dao.insertar(p) != -1 : dao.actualizar(p) > 0;
            } catch (Exception e) {
                ok = false;
            }
            if (ok) {
                // Solo después de guardar: si fallara, la prenda seguiría apuntando a ellos
                for (String ruta : sobrantes) ImagenUtils.borrar(ruta);
            }
            boolean exito = ok;
            DbExecutor.enUi(() -> {
                if (exito) {
                    guardado = true;
                    aviso(esAlta ? R.string.prendas_guardada : R.string.prendas_actualizada);
                    finish();
                } else {
                    guardando = false;
                    pintarNavegacion();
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
