package com.example.armariointeligente.models;

/**
 * Preferencia del usuario (tabla {@code preferencia}). Dueño: Integrante 1.
 *
 * <p>tipo: COLOR_FAV | ESTILO | EVITAR | APRENDIDO.
 * Para APRENDIDO el valor tiene la forma "categoria:SUPERIOR" o "color:Negro"
 * y el peso sube (preferir) o baja (evitar).
 */
public class Preferencia {

    private long id;
    private long usuarioId;
    private String tipo;
    private String valor;
    private double peso = 1;
    private int contador;
    private long actualizado;

    public Preferencia() {
    }

    public Preferencia(long usuarioId, String tipo, String valor) {
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.valor = valor;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(long usuarioId) { this.usuarioId = usuarioId; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getValor() { return valor; }
    public void setValor(String valor) { this.valor = valor; }

    public double getPeso() { return peso; }
    public void setPeso(double peso) { this.peso = peso; }

    public int getContador() { return contador; }
    public void setContador(int contador) { this.contador = contador; }

    public long getActualizado() { return actualizado; }
    public void setActualizado(long actualizado) { this.actualizado = actualizado; }
}
