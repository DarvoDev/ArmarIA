package com.example.armariointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.PrecargaContexto;
import com.example.armariointeligente.utils.HashUtil;
import com.example.armariointeligente.utils.SessionManager;

/**
 * Registro de una cuenta nueva. Dueño: Integrante 1.
 * Layout: activity_registro.xml
 */
public class RegistroActivity extends AppCompatActivity {

    private EditText etNombre, etCorreo, etContrasena, etConfirmar, etCiudad;
    private RadioGroup rgSensibilidad;
    private TextView txtError;
    private Button btnCrear;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registro);

        etNombre = findViewById(R.id.etNombre);
        etCorreo = findViewById(R.id.etCorreo);
        etContrasena = findViewById(R.id.etContrasena);
        etConfirmar = findViewById(R.id.etConfirmarContrasena);
        etCiudad = findViewById(R.id.etCiudad);
        rgSensibilidad = findViewById(R.id.rgSensibilidad);
        txtError = findViewById(R.id.txtErrorRegistro);
        btnCrear = findViewById(R.id.btnCrearCuenta);

        txtError.setVisibility(View.GONE);
        if (rgSensibilidad.getCheckedRadioButtonId() == -1) rgSensibilidad.check(R.id.rbNormal);

        findViewById(R.id.btnAtras).setOnClickListener(v -> finish());
        findViewById(R.id.txtIrLogin).setOnClickListener(v -> finish());
        btnCrear.setOnClickListener(v -> registrar());
    }

    private void registrar() {
        String nombre = etNombre.getText().toString().trim();
        String correo = etCorreo.getText().toString().trim().toLowerCase();
        String contrasena = etContrasena.getText().toString();
        String confirmar = etConfirmar.getText().toString();
        String ciudad = etCiudad.getText().toString().trim();

        // Validaciones en orden: se muestra el primer error
        if (nombre.isEmpty()) {
            mostrarError(R.string.cuenta_falta_nombre);
        } else if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            mostrarError(R.string.cuenta_correo_invalido);
        } else if (contrasena.length() < 6) {
            mostrarError(R.string.cuenta_contrasena_corta);
        } else if (!contrasena.equals(confirmar)) {
            mostrarError(R.string.cuenta_contrasenas_distintas);
        } else if (ciudad.isEmpty()) {
            mostrarError(R.string.cuenta_falta_ciudad);
        } else {
            Usuario u = new Usuario();
            u.setNombre(nombre);
            u.setCorreo(correo);
            u.setContrasenaHash(HashUtil.crear(contrasena));
            u.setCiudad(ciudad);
            u.setSensibilidad(sensibilidadElegida());
            guardar(u);
        }
    }

    private void guardar(Usuario u) {
        btnCrear.setEnabled(false);
        txtError.setVisibility(View.GONE);
        DbExecutor.ejecutar(() -> {
            UsuarioDao dao = new UsuarioDao(this);
            long id = dao.existeCorreo(u.getCorreo()) ? -1 : dao.insertar(u);
            DbExecutor.enUi(() -> {
                if (id == -1) {
                    btnCrear.setEnabled(true);
                    mostrarError(R.string.cuenta_correo_repetido);
                    return;
                }
                new SessionManager(this).guardarUsuario(id);
                Toast.makeText(this, getString(R.string.cuenta_bienvenida, u.getNombre()), Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                // Clima de SU ciudad y agenda antes de Inicio (Integrante 3). El botón sigue desactivado.
                PrecargaContexto.ejecutar(this, id, () -> startActivity(intent));
            });
        });
    }

    private String sensibilidadElegida() {
        int id = rgSensibilidad.getCheckedRadioButtonId();
        if (id == R.id.rbFriolento) return Constantes.SENS_FRIOLENTO;
        if (id == R.id.rbCaluroso) return Constantes.SENS_CALUROSO;
        return Constantes.SENS_NORMAL;
    }

    private void mostrarError(int mensajeRes) {
        txtError.setText(mensajeRes);
        txtError.setVisibility(View.VISIBLE);
    }
}
