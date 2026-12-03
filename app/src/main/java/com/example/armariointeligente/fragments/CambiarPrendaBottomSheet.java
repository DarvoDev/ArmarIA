package com.example.armariointeligente.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.armariointeligente.R;
import com.example.armariointeligente.adapters.AlternativaAdapter;
import com.example.armariointeligente.logic.GeneradorOutfits;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Constantes;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bottom sheet para sustituir una sola pieza del outfit conservando el resto
 * ({@code bottom_sheet_cambiar_prenda.xml}). Dueño: Integrante 4.
 *
 * <p>No accede a SQLite ni a Volley: trabaja en memoria con {@link GeneradorOutfits}
 * y devuelve la prenda elegida + criterio mediante {@link Listener}.
 */
public class CambiarPrendaBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "CambiarPrendaBottomSheet";

    public interface Listener {
        void onConfirmarCambio(String rol, Prenda prendaElegida, String criterio);
    }

    private final GeneradorOutfits generador = new GeneradorOutfits();

    private Outfit outfit;
    private String rol;
    private List<Prenda> catalogo = new ArrayList<>();
    private Clima clima;
    private Evento evento;
    private List<Preferencia> preferencias;
    private Usuario usuario;
    private Listener listener;

    private String criterioActual = Constantes.CRITERIO_MISMO_ESTILO;
    private AlternativaAdapter adapter;

    private TextView txtCantidadAlternativas;
    private RecyclerView rvAlternativas;
    private TextView txtSinAlternativas;
    private MaterialButton btnConservarCambio;

    public CambiarPrendaBottomSheet() {
        // Constructor vacío requerido por Fragment
    }

    public static CambiarPrendaBottomSheet nuevaInstancia(
            Outfit outfit,
            String rol,
            List<Prenda> catalogo,
            Clima clima,
            Evento evento,
            Listener listener) {
        return nuevaInstancia(outfit, rol, catalogo, clima, evento, null, null, listener);
    }

    public static CambiarPrendaBottomSheet nuevaInstancia(
            Outfit outfit,
            String rol,
            List<Prenda> catalogo,
            Clima clima,
            Evento evento,
            List<Preferencia> preferencias,
            Usuario usuario,
            Listener listener) {
        CambiarPrendaBottomSheet sheet = new CambiarPrendaBottomSheet();
        sheet.outfit = outfit;
        sheet.rol = rol;
        sheet.catalogo = catalogo != null ? new ArrayList<>(catalogo) : new ArrayList<>();
        sheet.clima = clima;
        sheet.evento = evento;
        sheet.preferencias = preferencias;
        sheet.usuario = usuario;
        sheet.listener = listener;
        return sheet;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    public int getTheme() {
        return R.style.Tema_BottomSheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_cambiar_prenda, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (outfit == null || rol == null) {
            dismissAllowingStateLoss();
            return;
        }

        TextView txtTitulo = view.findViewById(R.id.txtTituloCambio);
        txtCantidadAlternativas = view.findViewById(R.id.txtCantidadAlternativas);
        TextView txtPiezasConservadas = view.findViewById(R.id.txtPiezasConservadas);
        ChipGroup chipGroupCriterio = view.findViewById(R.id.chipGroupCriterio);
        rvAlternativas = view.findViewById(R.id.rvAlternativas);
        txtSinAlternativas = view.findViewById(R.id.txtSinAlternativas);
        btnConservarCambio = view.findViewById(R.id.btnConservarCambio);

        Context ctx = requireContext();
        txtTitulo.setText(ctx.getString(R.string.outfits_cambiar_titulo, descripcionRol(ctx, rol)));
        txtPiezasConservadas.setText(construirTextoConservadas(ctx));

        actualizarEstadoBotonConfirmar(false);

        adapter = new AlternativaAdapter(prenda -> actualizarEstadoBotonConfirmar(prenda != null));
        rvAlternativas.setLayoutManager(
                new LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false));
        rvAlternativas.setAdapter(adapter);

        chipGroupCriterio.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            criterioActual = criterioDeChip(checkedIds.get(0));
            cargarAlternativas();
        });

        view.findViewById(R.id.btnCerrarCambio).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btnCancelarCambio).setOnClickListener(v -> dismiss());
        btnConservarCambio.setOnClickListener(v -> {
            Prenda seleccionada = adapter.getPrendaSeleccionada();
            if (seleccionada == null) return;
            if (listener != null) {
                listener.onConfirmarCambio(rol, seleccionada, criterioActual);
            }
            dismiss();
        });

        cargarAlternativas();
    }

    private void cargarAlternativas() {
        List<Prenda> encontradas = generador.alternativas(
                outfit, rol, criterioActual, catalogo, clima, evento, preferencias, usuario);

        Map<Long, Integer> porcentajes = calcularPorcentajesMatch(encontradas);
        adapter.setAlternativas(encontradas, criterioActual, porcentajes);

        Context ctx = requireContext();
        int total = encontradas.size();
        if (total == 0) {
            txtCantidadAlternativas.setText(R.string.outfits_cero_alternativas);
            rvAlternativas.setVisibility(View.GONE);
            txtSinAlternativas.setVisibility(View.VISIBLE);
        } else {
            txtCantidadAlternativas.setText(total == 1
                    ? ctx.getString(R.string.outfits_una_alternativa)
                    : ctx.getString(R.string.outfits_cantidad_alternativas, total));
            rvAlternativas.setVisibility(View.VISIBLE);
            txtSinAlternativas.setVisibility(View.GONE);
        }
    }

    private Map<Long, Integer> calcularPorcentajesMatch(List<Prenda> alternativas) {
        Map<Long, Integer> porcentajes = new HashMap<>();
        List<Prenda> fijas = obtenerPiezasFijas();
        if (fijas.isEmpty()) {
            return porcentajes;
        }
        for (Prenda cand : alternativas) {
            double suma = 0.0;
            for (Prenda fija : fijas) {
                suma += generador.calcularAfinidad(fija, cand);
            }
            int pct = (int) Math.max(0, Math.min(100, Math.round((suma / fijas.size()) * 100.0)));
            porcentajes.put(cand.getId(), pct);
        }
        return porcentajes;
    }

    private List<Prenda> obtenerPiezasFijas() {
        Map<Long, Prenda> porId = new HashMap<>();
        for (Prenda p : catalogo) {
            if (p != null && p.getId() > 0) {
                porId.put(p.getId(), p);
            }
        }
        List<Prenda> fijas = new ArrayList<>();
        if (outfit.getPiezas() == null) {
            return fijas;
        }
        for (PiezaOutfit pieza : outfit.getPiezas()) {
            if (pieza == null || rol.equals(pieza.getRol())) continue;
            Prenda p = pieza.getPrenda() != null ? pieza.getPrenda() : porId.get(pieza.getPrendaId());
            if (p != null) {
                fijas.add(p);
            }
        }
        return fijas;
    }

    private String construirTextoConservadas(Context ctx) {
        List<Prenda> fijas = obtenerPiezasFijas();
        List<String> nombres = new ArrayList<>();
        for (Prenda p : fijas) {
            if (p.getNombre() != null && !p.getNombre().trim().isEmpty()) {
                nombres.add(p.getNombre().trim());
            }
        }
        if (nombres.isEmpty()) {
            return ctx.getString(R.string.outfits_sin_piezas_conservadas);
        }
        String listaFormateada;
        if (nombres.size() == 1) {
            listaFormateada = nombres.get(0);
        } else if (nombres.size() == 2) {
            listaFormateada = nombres.get(0) + " y " + nombres.get(1);
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < nombres.size(); i++) {
                if (i == nombres.size() - 1) {
                    sb.append(" y ");
                } else if (i > 0) {
                    sb.append(", ");
                }
                sb.append(nombres.get(i));
            }
            listaFormateada = sb.toString();
        }
        return ctx.getString(R.string.outfits_piezas_conservadas, listaFormateada);
    }

    private void actualizarEstadoBotonConfirmar(boolean habilitado) {
        btnConservarCambio.setEnabled(habilitado);
        btnConservarCambio.setAlpha(habilitado ? 1.0f : 0.5f);
    }

    private static String criterioDeChip(int chipId) {
        if (chipId == R.id.chipMasFresco) return Constantes.CRITERIO_MAS_FRESCO;
        if (chipId == R.id.chipMasAbrigado) return Constantes.CRITERIO_MAS_ABRIGADO;
        if (chipId == R.id.chipTonosNeutros) return GeneradorOutfits.CRITERIO_NEUTROS;
        if (chipId == R.id.chipMasFormal) return Constantes.CRITERIO_MAS_FORMAL;
        return Constantes.CRITERIO_MISMO_ESTILO;
    }

    private static String descripcionRol(Context ctx, String rol) {
        if (Constantes.ROL_SUPERIOR.equals(rol)) return ctx.getString(R.string.outfits_rol_desc_superior);
        if (Constantes.ROL_CAPA.equals(rol)) return ctx.getString(R.string.outfits_rol_desc_capa);
        if (Constantes.ROL_INFERIOR.equals(rol)) return ctx.getString(R.string.outfits_rol_desc_inferior);
        if (Constantes.ROL_CALZADO.equals(rol)) return ctx.getString(R.string.outfits_rol_desc_calzado);
        if (Constantes.ROL_ACCESORIO.equals(rol)) return ctx.getString(R.string.outfits_rol_desc_accesorio);
        return rol.toLowerCase();
    }
}
