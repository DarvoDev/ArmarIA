package com.example.armariointeligente.models;

import java.util.ArrayList;
import java.util.List;

/**
 * Outfit generado o modificado (tabla {@code outfit}). Dueño: Integrante 4.
 * Esqueleto de Fase 0 hecho por el líder: el Integrante 4 puede agregar lo que necesite.
 */
public class Outfit {

    private long id;
    private long usuarioId;
    private String nombre;
    private long fecha;
    private String estado = "PROPUESTO"; // PROPUESTO | ELEGIDO | USADO | DESCARTADO | DESACTUALIZADO
    private String origen = "IA";        // IA | MODIFICADO
    private double puntuacion;
    private String razon;
    private boolean favorito;
    private int version = 1;
    private long climaId;                // 0 = sin clima
    private long eventoId;               // 0 = sin evento
    private List<PiezaOutfit> piezas = new ArrayList<>();

    public Outfit() {
    }

    /** La pieza con ese rol o null si el outfit no la tiene. */
    public PiezaOutfit getPieza(String rol) {
        for (PiezaOutfit p : piezas) {
            if (p.getRol().equals(rol)) return p;
        }
        return null;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(long usuarioId) { this.usuarioId = usuarioId; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public long getFecha() { return fecha; }
    public void setFecha(long fecha) { this.fecha = fecha; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getOrigen() { return origen; }
    public void setOrigen(String origen) { this.origen = origen; }

    public double getPuntuacion() { return puntuacion; }
    public void setPuntuacion(double puntuacion) { this.puntuacion = puntuacion; }

    public String getRazon() { return razon; }
    public void setRazon(String razon) { this.razon = razon; }

    public boolean isFavorito() { return favorito; }
    public void setFavorito(boolean favorito) { this.favorito = favorito; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public long getClimaId() { return climaId; }
    public void setClimaId(long climaId) { this.climaId = climaId; }

    public long getEventoId() { return eventoId; }
    public void setEventoId(long eventoId) { this.eventoId = eventoId; }

    public List<PiezaOutfit> getPiezas() { return piezas; }
    public void setPiezas(List<PiezaOutfit> piezas) { this.piezas = piezas; }
}
