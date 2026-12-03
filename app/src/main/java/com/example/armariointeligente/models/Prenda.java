package com.example.armariointeligente.models;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Prenda del guardarropa (tabla {@code prenda}). Dueño: Integrante 2.
 *
 * <p>POJO puro: no depende de Context, SQLite ni Volley, así el generador de outfits
 * (Integrante 4) puede usarlo en pruebas unitarias con listas en memoria.
 *
 * <p>Convenciones:
 * <ul>
 *   <li>{@code categoria}: SUPERIOR | INFERIOR | VESTIDO | ABRIGO | CALZADO | ACCESORIO
 *       (una prenda ABRIGO ocupa el rol CAPA en un outfit).</li>
 *   <li>{@code estado}: DISPONIBLE | LAVANDERIA | PRESTADA, o ELIMINADA (borrado lógico de
 *       {@code PrendaDao.eliminar}: no sale en el guardarropa, pero el historial la conserva).</li>
 *   <li>{@code temporadas} y {@code ocasiones}: valores en mayúsculas separados por coma,
 *       sin espacios. Ej. "PRIMAVERA,VERANO", "CASUAL,TRABAJO". Se aceptan con o sin acentos
 *       (OTOÑO / OTONO, TODO_EL_AÑO); TRABAJO equivale al código SMART de los eventos.</li>
 *   <li>{@code etiquetas}: separadas por coma, con '#'. Ej. "#lino,#transpirable".</li>
 *   <li>Fechas en epoch milisegundos. {@code ultimoUso = 0} significa "nunca usada".</li>
 * </ul>
 */
public class Prenda {

    private long id;
    private long usuarioId;
    private String nombre;
    private String categoria;
    private String tipo;
    private String color;
    private String colorHex;
    private String temporadas;
    private int nivelAbrigo = 1;          // 1 ligero | 2 medio | 3 abrigador
    private boolean aptaLluvia;
    private String ocasiones;
    private String marca;
    private String material;
    private String etiquetas;
    private String rutaOriginal;
    private String rutaSinFondo;
    private String estado = "DISPONIBLE";
    private boolean favorita;
    private int vecesUsada;
    private long ultimoUso;               // 0 = nunca usada
    private long fechaRegistro;

    public Prenda() {
    }

    // ---------------------------------------------------------------------
    // Helpers (para no partir los textos CSV a mano en otros módulos)
    // ---------------------------------------------------------------------

    /** Temporadas como lista. Lista vacía si no hay. */
    public List<String> getTemporadasLista() {
        return separar(temporadas);
    }

    /** Ocasiones como lista. Lista vacía si no hay. */
    public List<String> getOcasionesLista() {
        return separar(ocasiones);
    }

    /** Etiquetas como lista. Lista vacía si no hay. */
    public List<String> getEtiquetasLista() {
        return separar(etiquetas);
    }

    public boolean isDisponible() {
        return "DISPONIBLE".equals(estado);
    }

    /** Ruta de la imagen a mostrar: la sin fondo si existe, si no la original (puede ser null). */
    public String getRutaImagen() {
        return (rutaSinFondo != null && !rutaSinFondo.isEmpty()) ? rutaSinFondo : rutaOriginal;
    }

    private static List<String> separar(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> lista = new ArrayList<>();
        for (String parte : csv.split(",")) {
            String limpio = parte.trim();
            if (!limpio.isEmpty()) {
                lista.add(limpio);
            }
        }
        return lista;
    }

    /** Une una lista en el formato CSV que se guarda en SQLite. */
    public static String unir(List<String> valores) {
        if (valores == null || valores.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String v : valores) {
            if (v == null || v.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(v.trim());
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    // ---------------------------------------------------------------------
    // Getters y setters
    // ---------------------------------------------------------------------

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(long usuarioId) { this.usuarioId = usuarioId; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }

    public String getTemporadas() { return temporadas; }
    public void setTemporadas(String temporadas) { this.temporadas = temporadas; }

    public int getNivelAbrigo() { return nivelAbrigo; }
    public void setNivelAbrigo(int nivelAbrigo) { this.nivelAbrigo = nivelAbrigo; }

    public boolean isAptaLluvia() { return aptaLluvia; }
    public void setAptaLluvia(boolean aptaLluvia) { this.aptaLluvia = aptaLluvia; }

    public String getOcasiones() { return ocasiones; }
    public void setOcasiones(String ocasiones) { this.ocasiones = ocasiones; }

    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }

    public String getMaterial() { return material; }
    public void setMaterial(String material) { this.material = material; }

    public String getEtiquetas() { return etiquetas; }
    public void setEtiquetas(String etiquetas) { this.etiquetas = etiquetas; }

    public String getRutaOriginal() { return rutaOriginal; }
    public void setRutaOriginal(String rutaOriginal) { this.rutaOriginal = rutaOriginal; }

    public String getRutaSinFondo() { return rutaSinFondo; }
    public void setRutaSinFondo(String rutaSinFondo) { this.rutaSinFondo = rutaSinFondo; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public boolean isFavorita() { return favorita; }
    public void setFavorita(boolean favorita) { this.favorita = favorita; }

    public int getVecesUsada() { return vecesUsada; }
    public void setVecesUsada(int vecesUsada) { this.vecesUsada = vecesUsada; }

    public long getUltimoUso() { return ultimoUso; }
    public void setUltimoUso(long ultimoUso) { this.ultimoUso = ultimoUso; }

    public long getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(long fechaRegistro) { this.fechaRegistro = fechaRegistro; }

    @Override
    public String toString() {
        return "Prenda{id=" + id + ", nombre='" + nombre + "', categoria=" + categoria
                + ", color=" + color + ", estado=" + estado + "}";
    }
}
