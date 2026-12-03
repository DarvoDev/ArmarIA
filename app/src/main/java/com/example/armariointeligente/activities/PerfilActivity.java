package com.example.armariointeligente.activities;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.armariointeligente.R;
import com.example.armariointeligente.database.OutfitDao;
import com.example.armariointeligente.database.PreferenciaDao;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.logic.MotorAprendizaje;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.repository.ContextoRepository;
import com.example.armariointeligente.repository.EstadoServicios;
import com.example.armariointeligente.repository.OutfitRepository;
import com.example.armariointeligente.repository.ResultadoSync;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;
import com.example.armariointeligente.utils.DbExecutor;
import com.example.armariointeligente.utils.FechaUtils;
import com.example.armariointeligente.utils.NavegacionHelper;
import com.example.armariointeligente.utils.SessionManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Perfil del usuario y ajustes. Dueño: Integrante 1.
 * Layout: activity_perfil.xml
 */
public class PerfilActivity extends AppCompatActivity {

    private long usuarioId;
    private Usuario usuario;
    private ContextoRepository contexto;
    private Button btnSincronizar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_perfil);
        NavegacionHelper.configurar(this, Constantes.TAB_PERFIL);
        usuarioId = new SessionManager(this).getUsuarioId();

        View.OnClickListener editar = v -> startActivity(new Intent(this, EditarPreferenciasActivity.class));
        findViewById(R.id.btnAjustes).setOnClickListener(editar);
        findViewById(R.id.btnEditarPreferencias).setOnClickListener(editar);
        findViewById(R.id.btnReiniciarAprendizaje).setOnClickListener(v -> confirmarReinicio());
        findViewById(R.id.btnCalendario).setOnClickListener(v -> alternarServicio(false));
        findViewById(R.id.btnClima).setOnClickListener(v -> alternarServicio(true));
        contexto = new ContextoRepository(this);
        btnSincronizar = findViewById(R.id.btnSincronizarAhora);
        btnSincronizar.setOnClickListener(v -> sincronizar());
        findViewById(R.id.btnCerrarSesion).setOnClickListener(v -> cerrarSesion());
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(); // se recarga al volver de Editar preferencias
    }

    private void cargar() {
        DbExecutor.ejecutar(() -> {
            Usuario u = new UsuarioDao(this).obtener(usuarioId);
            int prendas = new PrendaDao(this).contar(usuarioId);
            int outfits = new OutfitDao(this).contar(usuarioId);
            int prendasUsadas = contarPrendasUsadas();
            PreferenciaDao prefDao = new PreferenciaDao(this);
            List<Preferencia> colores = prefDao.listarPorTipo(usuarioId, Constantes.PREF_COLOR_FAV);
            List<Preferencia> estilos = prefDao.listarPorTipo(usuarioId, Constantes.PREF_ESTILO);
            List<Preferencia> evitar = prefDao.listarPorTipo(usuarioId, Constantes.PREF_EVITAR);
            List<String> aprendido = new MotorAprendizaje(this).resumen(usuarioId, 3);

            DbExecutor.enUi(() -> {
                if (u == null) { // la cuenta ya no existe
                    cerrarSesion();
                    return;
                }
                usuario = u;
                mostrarUsuario(u, prendas, outfits, prendasUsadas);
                mostrarColores(colores);
                llenarChips(R.id.chipGroupEstilosPerfil, estilos);
                llenarChips(R.id.chipGroupEvitarPerfil, evitar);
                mostrarAprendizaje(aprendido);
                mostrarServicios(u);
            });
        });
    }

    /** Corre en DbExecutor: prendas distintas que aparecen en outfits elegidos o usados. */
    private int contarPrendasUsadas() {
        OutfitDao dao = new OutfitDao(this);
        Set<Long> usadas = new HashSet<>();
        for (Outfit o : dao.listarHistorial(usuarioId, Constantes.FILTRO_RECIENTES, 0, 0)) {
            boolean seUso = Constantes.OUTFIT_ELEGIDO.equals(o.getEstado())
                    || Constantes.OUTFIT_USADO.equals(o.getEstado());
            if (!seUso) continue;
            for (PiezaOutfit pieza : dao.obtenerConPiezas(o.getId()).getPiezas()) {
                usadas.add(pieza.getPrendaId());
            }
        }
        return usadas.size();
    }

    private void mostrarUsuario(Usuario u, int prendas, int outfits, int prendasUsadas) {
        ((TextView) findViewById(R.id.txtNombreUsuario)).setText(u.getNombre());
        ((TextView) findViewById(R.id.txtCorreoUsuario)).setText(u.getCorreo());
        ((TextView) findViewById(R.id.txtCiudadUsuario)).setText(u.getCiudad());
        ((TextView) findViewById(R.id.txtStatPrendas)).setText(String.valueOf(prendas));
        ((TextView) findViewById(R.id.txtStatOutfits)).setText(String.valueOf(outfits));
        // Rotación: qué parte del guardarropa se ha usado ("—" si todavía no hay prendas)
        ((TextView) findViewById(R.id.txtStatRotacion)).setText(prendas == 0
                ? getString(R.string.cuenta_sin_dato)
                : getString(R.string.cuenta_porcentaje, prendasUsadas * 100 / prendas));
    }

    /** Usa las columnas que ya trae el layout: pone nombre y color, y oculta las que sobran. */
    private void mostrarColores(List<Preferencia> colores) {
        LinearLayout layout = findViewById(R.id.layoutColoresFavoritos);
        for (int i = 0; i < layout.getChildCount(); i++) {
            ViewGroup columna = (ViewGroup) layout.getChildAt(i);
            // Sin colores elegidos solo queda el texto "Sin definir", sin muestra
            columna.getChildAt(0).setVisibility(colores.isEmpty() ? View.GONE : View.VISIBLE);
            if (i < colores.size()) {
                String nombre = colores.get(i).getValor();
                columna.setVisibility(View.VISIBLE);
                // Se pinta solo el relleno para conservar el borde (si no, el blanco no se ve)
                View muestra = columna.getChildAt(0);
                muestra.setBackgroundTintList(null);
                ((GradientDrawable) muestra.getBackground().mutate())
                        .setColor(ContextCompat.getColor(this, colorDe(nombre)));
                ((TextView) columna.getChildAt(1)).setText(nombre);
            } else {
                columna.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
                if (i == 0) ((TextView) columna.getChildAt(1)).setText(R.string.cuenta_sin_preferencias);
            }
        }
    }

    private void llenarChips(int chipGroupId, List<Preferencia> prefs) {
        ChipGroup grupo = findViewById(chipGroupId);
        grupo.removeAllViews();
        if (prefs.isEmpty()) {
            agregarChip(grupo, getString(R.string.cuenta_sin_preferencias));
        }
        for (Preferencia p : prefs) {
            agregarChip(grupo, p.getValor());
        }
    }

    private void agregarChip(ChipGroup grupo, String texto) {
        Chip chip = new Chip(this);
        chip.setText(texto);
        chip.setClickable(false);
        chip.setCheckable(false);
        grupo.addView(chip);
    }

    private void mostrarAprendizaje(List<String> frases) {
        int[] ids = {R.id.txtAprendizaje1, R.id.txtAprendizaje2, R.id.txtAprendizaje3};
        for (int i = 0; i < ids.length; i++) {
            TextView txt = findViewById(ids[i]);
            if (i < frases.size()) {
                txt.setVisibility(View.VISIBLE);
                txt.setText(frases.get(i));
            } else if (i == 0) {
                txt.setVisibility(View.VISIBLE);
                txt.setText(R.string.cuenta_sin_aprendizaje);
            } else {
                txt.setVisibility(View.GONE);
            }
        }
    }

    /** Las tarjetas de servicios muestran y cambian los switches usar_clima / usar_agenda. */
    private void mostrarServicios(Usuario u) {
        EstadoServicios estado = contexto.estadoServicios();
        pintarServicio(R.id.txtEstadoClima, R.id.btnClima, u.isUsarClima(), estado.getClima());
        pintarServicio(R.id.txtEstadoCalendario, R.id.btnCalendario, u.isUsarAgenda(), estado.getCalendario());

        long ultima = Math.max(estado.getClima().getUltimaSincronizacion(),
                estado.getCalendario().getUltimaSincronizacion());
        ((TextView) findViewById(R.id.txtUltimaSincronizacion)).setText(ultima == 0
                ? getString(R.string.cuenta_sync_nunca)
                : getString(R.string.cuenta_sync_ultima, FechaUtils.fechaHora(ultima)));
    }

    /** Pide clima y eventos a las APIs; si cambiaron, revisa los outfits de hoy. */
    private void sincronizar() {
        btnSincronizar.setEnabled(false);
        btnSincronizar.setText(R.string.cuenta_sincronizando);
        contexto.sincronizar(usuarioId, new Callback<ResultadoSync>() {
            @Override
            public void onExito(ResultadoSync r) {
                if (r.hayCambios()) revisarOutfits(r);
                int mensaje = r.isSinConexion() ? R.string.cuenta_sync_sin_conexion
                        : r.huboErrores() ? R.string.cuenta_sync_con_errores : R.string.cuenta_sync_ok;
                terminarSincronizacion(getString(mensaje));
            }

            @Override
            public void onError(String mensaje) {
                terminarSincronizacion(mensaje);
            }
        });
    }

    private void terminarSincronizacion(String mensaje) {
        if (isDestroyed()) return; // el usuario salió antes de que respondiera la red
        btnSincronizar.setEnabled(true);
        btnSincronizar.setText(R.string.btn_sincronizar_ahora);
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
        if (usuario != null) mostrarServicios(usuario);
    }

    /** Los outfits que ya no sirven quedan DESACTUALIZADO e Inicio muestra el aviso. */
    private void revisarOutfits(ResultadoSync r) {
        new OutfitRepository(this).reevaluarOutfitsDelDia(usuarioId, r.isClimaCambio(), r.isAgendaCambio(),
                new Callback<Boolean>() {
                    @Override
                    public void onExito(Boolean hayDesactualizados) {
                        if (hayDesactualizados && !isDestroyed()) {
                            Toast.makeText(PerfilActivity.this, R.string.cuenta_sync_outfits, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onError(String mensaje) {
                        // No es grave: los outfits se quedan como estaban
                    }
                });
    }

    private void pintarServicio(int txtId, int btnId, boolean activo, EstadoServicios.Servicio servicio) {
        ((TextView) findViewById(txtId)).setText(activo
                ? servicio.getResumen() : getString(R.string.cuenta_servicio_inactivo));
        ((Button) findViewById(btnId)).setText(activo
                ? R.string.cuenta_btn_desactivar : R.string.cuenta_btn_activar);
    }

    private void alternarServicio(boolean clima) {
        if (usuario == null) return;
        if (clima) usuario.setUsarClima(!usuario.isUsarClima());
        else usuario.setUsarAgenda(!usuario.isUsarAgenda());
        mostrarServicios(usuario);
        Usuario copia = usuario;
        DbExecutor.ejecutar(() -> new UsuarioDao(this).actualizar(copia));
    }

    private void confirmarReinicio() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.cuenta_reiniciar_titulo)
                .setMessage(R.string.cuenta_reiniciar_mensaje)
                .setNegativeButton(R.string.cuenta_cancelar, null)
                .setPositiveButton(R.string.btn_reiniciar_aprendizaje, (d, w) ->
                        DbExecutor.ejecutar(() -> {
                            new MotorAprendizaje(this).reiniciar(usuarioId);
                            DbExecutor.enUi(() -> {
                                Toast.makeText(this, R.string.cuenta_reiniciado, Toast.LENGTH_SHORT).show();
                                cargar();
                            });
                        }))
                .show();
    }

    private void cerrarSesion() {
        new SessionManager(this).cerrarSesion();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    /** Color de muestra según el nombre que se guardó en la preferencia. */
    static int colorDe(String nombre) {
        switch (nombre) {
            case "Salvia": return R.color.prenda_salvia;
            case "Beige": return R.color.prenda_beige;
            case "Terracota": return R.color.prenda_terracota;
            case "Blanco": return R.color.prenda_blanco;
            case "Negro": return R.color.prenda_negro;
            case "Marino": return R.color.prenda_marino;
            case "Gris": return R.color.prenda_gris;
            case "Marfil": return R.color.prenda_marfil;
            default: return R.color.prenda_celeste;
        }
    }
}
