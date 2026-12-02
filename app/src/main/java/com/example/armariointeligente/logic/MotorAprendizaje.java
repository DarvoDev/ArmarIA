package com.example.armariointeligente.logic;

import android.content.Context;

import com.example.armariointeligente.database.PreferenciaDao;
import com.example.armariointeligente.database.PrendaDao;
import com.example.armariointeligente.database.UsuarioDao;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Constantes;

import java.util.ArrayList;
import java.util.List;

/**
 * Aprende de las decisiones del usuario con contadores simples en la tabla preferencia
 * (tipo APRENDIDO). Dueño: Integrante 1.
 *
 * <ul>
 *   <li>Sustituir una prenda → baja 0.1 el peso de su categoría y su color.</li>
 *   <li>Elegir o marcar favorito → sube 0.1 el peso de los colores del outfit.</li>
 *   <li>Descartar → baja 0.1 el peso de cada par de prendas del outfit.</li>
 * </ul>
 * El valor guardado es "categoria:X", "color:X" o "combo:idA-idB". El peso empieza en 0.
 * Si el usuario apagó "aprender" en sus preferencias, no se guarda nada.
 *
 * <p>Métodos síncronos (tocan SQLite): llamarlos desde {@code DbExecutor}.
 */
public class MotorAprendizaje {

    private static final double PASO = 0.1;

    private final PreferenciaDao preferenciaDao;
    private final UsuarioDao usuarioDao;
    private final PrendaDao prendaDao;

    public MotorAprendizaje(Context context) {
        preferenciaDao = new PreferenciaDao(context);
        usuarioDao = new UsuarioDao(context);
        prendaDao = new PrendaDao(context);
    }

    /** Contrato (lo usa 4): el usuario cambió la prenda {@code antes} por otra. */
    public void registrarSustitucion(long usuarioId, Prenda antes, String criterio) {
        if (antes == null || !aprendeActivo(usuarioId)) return;
        ajustar(usuarioId, "categoria:" + antes.getCategoria(), -PASO);
        ajustar(usuarioId, "color:" + antes.getColor(), -PASO);
    }

    /** Contrato (lo usa 4): el usuario eligió el outfit (también se usa al marcar favorito). */
    public void registrarEleccion(long usuarioId, Outfit outfit) {
        if (outfit == null || !aprendeActivo(usuarioId)) return;
        for (Prenda p : prendasDe(outfit)) {
            ajustar(usuarioId, "color:" + p.getColor(), PASO);
        }
    }

    /** Contrato (lo usa 4): el usuario descartó el outfit → baja cada par de prendas. */
    public void registrarDescarte(long usuarioId, Outfit outfit) {
        if (outfit == null || !aprendeActivo(usuarioId)) return;
        List<PiezaOutfit> piezas = outfit.getPiezas();
        for (int i = 0; i < piezas.size(); i++) {
            for (int j = i + 1; j < piezas.size(); j++) {
                long a = Math.min(piezas.get(i).getPrendaId(), piezas.get(j).getPrendaId());
                long b = Math.max(piezas.get(i).getPrendaId(), piezas.get(j).getPrendaId());
                ajustar(usuarioId, "combo:" + a + "-" + b, -PASO);
            }
        }
    }

    /** Borra todo lo aprendido del usuario. */
    public void reiniciar(long usuarioId) {
        preferenciaDao.eliminarPorTipo(usuarioId, Constantes.PREF_APRENDIDO);
    }

    /** Frases para "Aprendido de tus decisiones" en el Perfil (máximo {@code limite}). */
    public List<String> resumen(long usuarioId, int limite) {
        List<String> frases = new ArrayList<>();
        for (Preferencia p : preferenciaDao.listarAprendidas(usuarioId, limite)) {
            frases.add(describir(p));
        }
        return frases;
    }

    /** Convierte una preferencia aprendida en una frase. Ej. "Sueles cambiar el color Negro (3 veces)". */
    public static String describir(Preferencia p) {
        String valor = p.getValor();
        String texto;
        if (valor.startsWith("categoria:")) {
            texto = "la categoría " + valor.substring(10).toLowerCase();
        } else if (valor.startsWith("color:")) {
            texto = "el color " + valor.substring(6);
        } else {
            texto = "una combinación de prendas";
        }
        String veces = p.getContador() == 1 ? "1 vez" : p.getContador() + " veces";
        if (p.getPeso() < 0) {
            return "Sueles cambiar " + texto + " (" + veces + ")";
        }
        return "Prefieres " + texto + " (" + veces + ")";
    }

    // ---------------------------------------------------------------------

    private boolean aprendeActivo(long usuarioId) {
        Usuario u = usuarioDao.obtener(usuarioId);
        return u != null && u.isAprender();
    }

    /** Suma {@code delta} al peso y 1 al contador (crea la preferencia si no existe). */
    private void ajustar(long usuarioId, String valor, double delta) {
        Preferencia p = preferenciaDao.buscar(usuarioId, Constantes.PREF_APRENDIDO, valor);
        if (p == null) {
            p = new Preferencia(usuarioId, Constantes.PREF_APRENDIDO, valor);
            p.setPeso(delta);
            p.setContador(1);
            preferenciaDao.insertar(p);
        } else {
            p.setPeso(p.getPeso() + delta);
            p.setContador(p.getContador() + 1);
            preferenciaDao.actualizar(p);
        }
    }

    /** Prendas del outfit: usa la que ya traiga la pieza o la busca en PrendaDao. */
    private List<Prenda> prendasDe(Outfit outfit) {
        List<Prenda> lista = new ArrayList<>();
        for (PiezaOutfit pieza : outfit.getPiezas()) {
            Prenda p = pieza.getPrenda() != null ? pieza.getPrenda() : prendaDao.obtener(pieza.getPrendaId());
            if (p != null) lista.add(p);
        }
        return lista;
    }
}
