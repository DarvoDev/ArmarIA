package com.example.armariointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.PrecargaContexto;
import com.example.armariointeligente.utils.HashUtil;
import com.example.armariointeligente.utils.SessionManager;

/**
 * Inicio de sesión con correo y contraseña. Dueño: Integrante 1.
 * Layout: activity_login.xml
 */
public class LoginActivity extends AppCompatActivity {

    private EditText etCorreo;
    private EditText etContrasena;
    private TextView txtError;
    private Button btnIniciar;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etCorreo = findViewById(R.id.etCorreo);
        etContrasena = findViewById(R.id.etContrasena);
        txtError = findViewById(R.id.txtErrorLogin);
        btnIniciar = findViewById(R.id.btnIniciarSesion);
        progress = findViewById(R.id.progressLogin);

        txtError.setVisibility(View.GONE);
        progress.setVisibility(View.GONE);

        btnIniciar.setOnClickListener(v -> iniciarSesion());
        findViewById(R.id.txtIrRegistro).setOnClickListener(v ->
                startActivity(new Intent(this, RegistroActivity.class)));
    }

    private void iniciarSesion() {
        String correo = etCorreo.getText().toString().trim();
        String contrasena = etContrasena.getText().toString();

        if (correo.isEmpty() || contrasena.isEmpty()) {
            mostrarError(getString(R.string.cuenta_campos_vacios));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            mostrarError(getString(R.string.cuenta_correo_invalido));
            return;
        }

        cargando(true);
        DbExecutor.ejecutar(() -> {
            Usuario u = new UsuarioDao(this).obtenerPorCorreo(correo);
            boolean ok = u != null && HashUtil.verificar(contrasena, u.getContrasenaHash());
            DbExecutor.enUi(() -> {
                if (!ok) {
                    cargando(false);
                    mostrarError(getString(R.string.cuenta_credenciales));
                    return;
                }
                new SessionManager(this).guardarUsuario(u.getId());
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                // Clima y agenda antes de Inicio (Integrante 3). El progress sigue visible.
                PrecargaContexto.ejecutar(this, u.getId(), () -> startActivity(intent));
            });
        });
    }

    private void mostrarError(String mensaje) {
        txtError.setText(mensaje);
        txtError.setVisibility(View.VISIBLE);
    }

    private void cargando(boolean si) {
        progress.setVisibility(si ? View.VISIBLE : View.GONE);
        btnIniciar.setEnabled(!si);
        if (si) txtError.setVisibility(View.GONE);
    }
}
