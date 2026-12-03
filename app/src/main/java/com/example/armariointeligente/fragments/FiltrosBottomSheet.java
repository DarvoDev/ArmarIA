package com.example.armariointeligente.fragments;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.logic.ReglasClima;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.repository.ContextoRepository;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.FiltrosPrenda;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;

/**
 * Filtros avanzados del guardarropa (bottom_sheet_filtros). Dueño: Integrante 2.
 *
 * <p>Trabaja sobre un borrador de {@link FiltrosPrenda}: los cambios no se aplican hasta tocar
 * "Aplicar filtros" (o "Limpiar"). El resultado vuelve a GuardarropaActivity con la
 * Fragment Result API ({@link #RESULTADO}), que sobrevive a la rotación.
 */
public class FiltrosBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "FiltrosBottomSheet";
    /** Clave del resultado: el Bundle trae {@link #ARG_FILTROS}. */
    public static final String RESULTADO = "filtros_prenda";
    public static final String ARG_FILTROS = "filtros";

    private FiltrosPrenda borrador;
    private View raiz;

    // Chips / radios del layout → valor que representan
    private static final int[] CHIPS_CATEGORIA = {R.id.chipFiltroSuperiores, R.id.chipFiltroInferiores,
            R.id.chipFiltroAbrigos, R.id.chipFiltroCalzado, R.id.chipFiltroAccesorios};
    private static final String[] VALORES_CATEGORIA = {Constantes.CAT_SUPERIOR, Constantes.CAT_INFERIOR,
            Constantes.CAT_ABRIGO, Constantes.CAT_CALZADO, Constantes.CAT_ACCESORIO};

    private static final int[] RADIOS_TEMPORADA = {R.id.rbPrimaveraVerano, R.id.rbOtonoInvierno, R.id.rbAtemporal};
    private static final String[] VALORES_TEMPORADA = {FiltrosPrenda.TEMP_PRIMAVERA_VERANO,
            FiltrosPrenda.TEMP_OTONO_INVIERNO, FiltrosPrenda.TEMP_ATEMPORAL};

    private static final int[] RADIOS_RANGO = {R.id.rbFrio, R.id.rbTemplado, R.id.rbCalido};
    private static final String[] VALORES_RANGO = {FiltrosPrenda.RANGO_FRIO,
            FiltrosPrenda.RANGO_TEMPLADO, FiltrosPrenda.RANGO_CALIDO};

    private static final int[] CHIPS_OCASION = {R.id.chipOcasionCasual, R.id.chipOcasionTrabajo,
            R.id.chipOcasionFormal, R.id.chipOcasionDeporte, R.id.chipOcasionFiesta};
    private static final String[] VALORES_OCASION = {"CASUAL", "TRABAJO", "FORMAL", "DEPORTE", "FIESTA"};

    private static final int[] MUESTRAS_COLOR = {R.id.filtroColorBlanco, R.id.filtroColorNegro,
            R.id.filtroColorMarino, R.id.filtroColorBeige, R.id.filtroColorSalvia, R.id.filtroColorGris};
    private static final int[] CHECKS_COLOR = {R.id.checkFiltroBlanco, R.id.checkFiltroNegro,
            R.id.checkFiltroMarino, R.id.checkFiltroBeige, R.id.checkFiltroSalvia, R.id.checkFiltroGris};
    private static final int[] TEXTOS_COLOR = {R.id.txtFiltroBlanco, R.id.txtFiltroNegro,
            R.id.txtFiltroMarino, R.id.txtFiltroBeige, R.id.txtFiltroSalvia, R.id.txtFiltroGris};
    private static final String[] VALORES_COLOR = {"BLANCO", "NEGRO", "MARINO", "BEIGE", "SALVIA", "GRIS"};

    private static final int[] CHIPS_USO = {R.id.chipNuncaUsadas, R.id.chipPocoUsadas, R.id.chipMasUsadas};
    private static final String[] VALORES_USO = {FiltrosPrenda.USO_NUNCA, FiltrosPrenda.USO_POCO,
            FiltrosPrenda.USO_MUCHO};

    public FiltrosBottomSheet() {
        // Constructor vacío requerido por Fragment
    }

    public static FiltrosBottomSheet nuevaInstancia(FiltrosPrenda actuales) {
        FiltrosBottomSheet sheet = new FiltrosBottomSheet();
        Bundle args = new Bundle();
        args.putSerializable(ARG_FILTROS, actuales.copia());
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Al rotar se recupera el borrador (lo que el usuario cambió sin aplicar)
        Bundle origen = savedInstanceState != null ? savedInstanceState : getArguments();
        Object f = origen == null ? null : origen.getSerializable(ARG_FILTROS);
        borrador = f instanceof FiltrosPrenda ? (FiltrosPrenda) f : new FiltrosPrenda();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(ARG_FILTROS, borrador);
    }

    /** Abre el sheet completo (tiene muchas secciones). */
    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog == null) return;
        FrameLayout hoja = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (hoja != null) {
            BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(hoja);
            behavior.setSkipCollapsed(true);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_filtros, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        raiz = view;

        // "Todas" = sin filtro de categoría
        Chip todas = view.findViewById(R.id.chipFiltroTodas);
        todas.setOnClickListener(v -> {
            borrador.categorias.clear();
            pintar();
        });
        configurarChips(CHIPS_CATEGORIA, VALORES_CATEGORIA, borrador.categorias);
        configurarRadios(RADIOS_TEMPORADA, VALORES_TEMPORADA, true);
        configurarRadios(RADIOS_RANGO, VALORES_RANGO, false);
        configurarChips(CHIPS_OCASION, VALORES_OCASION, borrador.ocasiones);
        configurarChips(CHIPS_USO, VALORES_USO, borrador.usos);
        view.findViewById(R.id.chipSoloDisponibles).setOnClickListener(v -> {
            borrador.soloDisponibles = ((Chip) v).isChecked();
        });
        for (int i = 0; i < MUESTRAS_COLOR.length; i++) {
            String valor = VALORES_COLOR[i];
            view.findViewById(MUESTRAS_COLOR[i]).setOnClickListener(v -> {
                if (!borrador.colores.remove(valor)) borrador.colores.add(valor);
                pintar();
            });
        }

        view.findViewById(R.id.btnCerrarFiltros).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btnRestablecer).setOnClickListener(v -> {
            borrador.limpiar(); // solo el formulario; se aplica con "Aplicar"
            pintar();
        });
        view.findViewById(R.id.btnLimpiarFiltros).setOnClickListener(v -> {
            borrador.limpiar();
            entregar();
        });
        view.findViewById(R.id.btnAplicarFiltros).setOnClickListener(v -> entregar());

        pintar();
        cargarClimaActual();
    }

    // =====================================================================
    // Borrador ↔ vistas
    // =====================================================================

    /** Chips de selección múltiple: cada uno agrega o quita su valor del conjunto. */
    private void configurarChips(int[] ids, String[] valores, java.util.Set<String> destino) {
        for (int i = 0; i < ids.length; i++) {
            String valor = valores[i];
            raiz.findViewById(ids[i]).setOnClickListener(v -> {
                if (((Chip) v).isChecked()) destino.add(valor);
                else destino.remove(valor);
                pintar();
            });
        }
    }

    /**
     * Radios que se pueden desmarcar: tocar el que ya está elegido quita el filtro
     * (un RadioGroup normal no lo permite).
     */
    private void configurarRadios(int[] ids, String[] valores, boolean esTemporada) {
        for (int i = 0; i < ids.length; i++) {
            String valor = valores[i];
            raiz.findViewById(ids[i]).setOnClickListener(v -> {
                String actual = esTemporada ? borrador.temporada : borrador.rango;
                String nuevo = valor.equals(actual) ? null : valor;
                if (esTemporada) borrador.temporada = nuevo;
                else borrador.rango = nuevo;
                pintar();
            });
        }
    }

    /** Refleja el borrador en todas las vistas. */
    private void pintar() {
        ((Chip) raiz.findViewById(R.id.chipFiltroTodas)).setChecked(borrador.categorias.isEmpty());
        marcarChips(CHIPS_CATEGORIA, VALORES_CATEGORIA, borrador.categorias);
        marcarRadios(R.id.rgFiltroTemporada, RADIOS_TEMPORADA, VALORES_TEMPORADA, borrador.temporada);
        marcarRadios(R.id.rgFiltroTemperatura, RADIOS_RANGO, VALORES_RANGO, borrador.rango);
        marcarChips(CHIPS_OCASION, VALORES_OCASION, borrador.ocasiones);
        marcarChips(CHIPS_USO, VALORES_USO, borrador.usos);
        ((Chip) raiz.findViewById(R.id.chipSoloDisponibles)).setChecked(borrador.soloDisponibles);

        for (int i = 0; i < CHECKS_COLOR.length; i++) {
            boolean sel = borrador.colores.contains(VALORES_COLOR[i]);
            raiz.findViewById(CHECKS_COLOR[i]).setVisibility(sel ? View.VISIBLE : View.GONE);
            TextView txt = raiz.findViewById(TEXTOS_COLOR[i]);
            txt.setTextColor(ContextCompat.getColor(requireContext(), sel ? R.color.primario : R.color.texto_secundario));
            txt.setTypeface(null, sel ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    private void marcarChips(int[] ids, String[] valores, java.util.Set<String> elegidos) {
        for (int i = 0; i < ids.length; i++) {
            ((Chip) raiz.findViewById(ids[i])).setChecked(elegidos.contains(valores[i]));
        }
    }

    private void marcarRadios(int idGrupo, int[] ids, String[] valores, String elegido) {
        RadioGroup grupo = raiz.findViewById(idGrupo);
        grupo.clearCheck();
        for (int i = 0; i < ids.length; i++) {
            if (valores[i].equals(elegido)) ((RadioButton) raiz.findViewById(ids[i])).setChecked(true);
        }
    }

    private void entregar() {
        Bundle resultado = new Bundle();
        resultado.putSerializable(ARG_FILTROS, borrador.copia());
        getParentFragmentManager().setFragmentResult(RESULTADO, resultado);
        dismiss();
    }

    // =====================================================================
    // Clima actual (Integrante 3): sugiere el rango de temperatura
    // =====================================================================

    /**
     * Muestra el clima de hoy (cache-first) ya ajustado a la sensibilidad del usuario.
     * Tocar el texto elige ese rango de temperatura.
     */
    private void cargarClimaActual() {
        TextView txt = raiz.findViewById(R.id.txtClimaActualFiltro);
        txt.setText(R.string.prendas_filtro_sin_clima);
        long usuarioId = new SessionManager(requireContext()).getUsuarioId();
        new ContextoRepository(requireContext()).obtenerClima(usuarioId, new Callback<Clima>() {
            @Override
            public void onExito(Clima clima) {
                if (clima == null || !isAdded()) return;
                DbExecutor.ejecutar(() -> {
                    Usuario u = new UsuarioDao(raiz.getContext()).obtener(usuarioId);
                    String sens = u == null ? Constantes.SENS_NORMAL : u.getSensibilidad();
                    String rango = ReglasClima.rango(clima.getTemperatura(), sens);
                    DbExecutor.enUi(() -> mostrarClima(txt, clima, rango));
                });
            }

            @Override
            public void onError(String mensaje) {
                // se queda "Sin datos de clima"
            }
        });
    }

    private void mostrarClima(TextView txt, Clima clima, String rangoClima) {
        if (!isAdded()) return;
        String rango;
        int nombre;
        if (ReglasClima.RANGO_FRIO.equals(rangoClima)) {
            rango = FiltrosPrenda.RANGO_FRIO;
            nombre = R.string.prendas_rango_frio;
        } else if (ReglasClima.RANGO_CALOR.equals(rangoClima)) {
            rango = FiltrosPrenda.RANGO_CALIDO;
            nombre = R.string.prendas_rango_calido;
        } else {
            rango = FiltrosPrenda.RANGO_TEMPLADO;
            nombre = R.string.prendas_rango_templado;
        }
        txt.setText(getString(R.string.prendas_filtro_clima,
                (int) Math.round(clima.getTemperatura()), getString(nombre)));
        txt.setOnClickListener(v -> {
            borrador.rango = rango;
            pintar();
        });
    }
}
