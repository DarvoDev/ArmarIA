package com.example.armariointeligente.activities;

import android.os.Bundle;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.PreferenciaDao;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.PrecargaContexto;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Edición de perfil y preferencias. Dueño: Integrante 1.
 * Layout: activity_editar_preferencias.xml
 *
 * Los chips marcados se guardan en la tabla preferencia con su texto como valor
 * (COLOR_FAV, ESTILO y EVITAR). Los switches se guardan en la tabla usuario.
 */
public class EditarPreferenciasActivity extends AppCompatActivity {

    private static final String CLAVE_CARGADO = "cargado";

    private long usuarioId;
    private Usuario usuario;

    private EditText etNombre, etCiudad;
    private RadioGroup rgSensibilidad;
    private ChipGroup chipColores, chipEstilos, chipEvitar;
    private CompoundButton swClima, swAgenda, swAprender, swAvisos;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_editar_preferencias);
        usuarioId = new SessionManager(this).getUsuarioId();

        etNombre = findViewById(R.id.etNombre);
        etCiudad = findViewById(R.id.etCiudad);
        rgSensibilidad = findViewById(R.id.rgSensibilidad);
        chipColores = findViewById(R.id.chipGroupColores);
        chipEstilos = findViewById(R.id.chipGroupEstilos);
        chipEvitar = findViewById(R.id.chipGroupEvitar);
        swClima = findViewById(R.id.switchUsarClima);
        swAgenda = findViewById(R.id.switchUsarAgenda);
        swAprender = findViewById(R.id.switchAprender);
        swAvisos = findViewById(R.id.switchAvisos);

        findViewById(R.id.btnAtras).setOnClickListener(v -> finish());
        findViewById(R.id.btnGuardarPreferencias).setOnClickListener(v -> guardar());

        cargar(savedInstanceState != null && savedInstanceState.getBoolean(CLAVE_CARGADO));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(CLAVE_CARGADO, usuario != null);
    }

    /** @param yaLleno true al rotar: Android restaura el formulario y no hay que pisar lo escrito. */
    private void cargar(boolean yaLleno) {
        DbExecutor.ejecutar(() -> {
            Usuario u = new UsuarioDao(this).obtener(usuarioId);
            PreferenciaDao dao = new PreferenciaDao(this);
            List<Preferencia> colores = dao.listarPorTipo(usuarioId, Constantes.PREF_COLOR_FAV);
            List<Preferencia> estilos = dao.listarPorTipo(usuarioId, Constantes.PREF_ESTILO);
            List<Preferencia> evitar = dao.listarPorTipo(usuarioId, Constantes.PREF_EVITAR);

            DbExecutor.enUi(() -> {
                if (u == null) {
                    finish();
                    return;
                }
                usuario = u;
                if (yaLleno) return;
                etNombre.setText(u.getNombre());
                etCiudad.setText(u.getCiudad());
                if (Constantes.SENS_FRIOLENTO.equals(u.getSensibilidad())) rgSensibilidad.check(R.id.rbFriolento);
                else if (Constantes.SENS_CALUROSO.equals(u.getSensibilidad())) rgSensibilidad.check(R.id.rbCaluroso);
                else rgSensibilidad.check(R.id.rbNormal);

                marcarChips(chipColores, colores);
                marcarChips(chipEstilos, estilos);
                marcarChips(chipEvitar, evitar);

                swClima.setChecked(u.isUsarClima());
                swAgenda.setChecked(u.isUsarAgenda());
                swAprender.setChecked(u.isAprender());
                swAvisos.setChecked(u.isAvisosCambio());
            });
        });
    }

    private void guardar() {
        if (usuario == null) return;
        String nombre = etNombre.getText().toString().trim();
        String ciudad = etCiudad.getText().toString().trim();
        if (nombre.isEmpty()) {
            etNombre.setError(getString(R.string.cuenta_falta_nombre));
            return;
        }
        if (ciudad.isEmpty()) {
            etCiudad.setError(getString(R.string.cuenta_falta_ciudad));
            return;
        }

        // ¿Cambió la ciudad? "puebla" → "Puebla" no cuenta (la caché ignora mayúsculas).
        boolean cambioCiudad = usuario.getCiudad() == null
                || !usuario.getCiudad().trim().equalsIgnoreCase(ciudad);
        usuario.setNombre(nombre);
        usuario.setCiudad(ciudad);
        int sens = rgSensibilidad.getCheckedRadioButtonId();
        usuario.setSensibilidad(sens == R.id.rbFriolento ? Constantes.SENS_FRIOLENTO
                : sens == R.id.rbCaluroso ? Constantes.SENS_CALUROSO : Constantes.SENS_NORMAL);
        usuario.setUsarClima(swClima.isChecked());
        usuario.setUsarAgenda(swAgenda.isChecked());
        usuario.setAprender(swAprender.isChecked());
        usuario.setAvisosCambio(swAvisos.isChecked());

        List<String> colores = chipsMarcados(chipColores);
        List<String> estilos = chipsMarcados(chipEstilos);
        List<String> evitar = chipsMarcados(chipEvitar);

        DbExecutor.ejecutar(() -> {
            new UsuarioDao(this).actualizar(usuario);
            PreferenciaDao dao = new PreferenciaDao(this);
            dao.reemplazar(usuarioId, Constantes.PREF_COLOR_FAV, colores);
            dao.reemplazar(usuarioId, Constantes.PREF_ESTILO, estilos);
            dao.reemplazar(usuarioId, Constantes.PREF_EVITAR, evitar);
            DbExecutor.enUi(() -> {
                Toast.makeText(this, R.string.cuenta_guardado, Toast.LENGTH_SHORT).show();
                // Clima de la ciudad nueva (Integrante 3). No espera: corre en segundo plano.
                if (cambioCiudad) PrecargaContexto.enSegundoPlano(this, usuarioId);
                finish();
            });
        });
    }

    /** Marca los chips cuyo texto está en la lista de preferencias guardadas. */
    private void marcarChips(ChipGroup grupo, List<Preferencia> prefs) {
        for (int i = 0; i < grupo.getChildCount(); i++) {
            Chip chip = (Chip) grupo.getChildAt(i);
            boolean marcado = false;
            for (Preferencia p : prefs) {
                if (p.getValor().equals(chip.getText().toString())) marcado = true;
            }
            chip.setChecked(marcado);
        }
    }

    private List<String> chipsMarcados(ChipGroup grupo) {
        List<String> lista = new ArrayList<>();
        for (int i = 0; i < grupo.getChildCount(); i++) {
            Chip chip = (Chip) grupo.getChildAt(i);
            if (chip.isChecked()) lista.add(chip.getText().toString());
        }
        return lista;
    }
}
