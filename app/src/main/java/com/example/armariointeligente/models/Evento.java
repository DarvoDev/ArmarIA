package com.example.armariointeligente.models;

/**
 * Evento de la agenda (tabla {@code evento}). Dueño: Integrante 3.
 * Esqueleto de Fase 0 hecho por el líder: el Integrante 3 puede agregar lo que necesite.
 */
public class Evento {

    private long id;
    private long usuarioId;
    private String idRemoto;          // null si es manual
    private String titulo;
    private long inicio;
    private long fin;
    private String ubicacion;
    private String codigo = "CASUAL"; // CASUAL | SMART | FORMAL | DEPORTE | FIESTA
    private boolean aireLibre;
    private String origen = "MANUAL"; // MANUAL | CALENDARIO
    private String estado = "ACTIVO"; // ACTIVO | MODIFICADO | CANCELADO
    private long actualizado;

    public Evento() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(long usuarioId) { this.usuarioId = usuarioId; }

    public String getIdRemoto() { return idRemoto; }
    public void setIdRemoto(String idRemoto) { this.idRemoto = idRemoto; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public long getInicio() { return inicio; }
    public void setInicio(long inicio) { this.inicio = inicio; }

    public long getFin() { return fin; }
    public void setFin(long fin) { this.fin = fin; }

    public String getUbicacion() { return ubicacion; }
    public void setUbicacion(String ubicacion) { this.ubicacion = ubicacion; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public boolean isAireLibre() { return aireLibre; }
    public void setAireLibre(boolean aireLibre) { this.aireLibre = aireLibre; }

    public String getOrigen() { return origen; }
    public void setOrigen(String origen) { this.origen = origen; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public long getActualizado() { return actualizado; }
    public void setActualizado(long actualizado) { this.actualizado = actualizado; }
}
