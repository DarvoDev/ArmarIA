package com.example.armariointeligente.models;

/**
 * Un cambio en el historial de un outfit (tabla {@code cambio_outfit}). Dueño: Integrante 1.
 *
 * <p>tipo: GENERADO | SUSTITUCION | CLIMA_CAMBIO | AGENDA_CAMBIO | ELEGIDO | DESCARTADO.
 * Los ids de prenda valen 0 cuando no aplican.
 */
public class CambioOutfit {

    private long id;
    private long outfitId;
    private long fecha;
    private String tipo;
    private String rol;
    private long prendaAntesId;
    private long prendaDespuesId;
    private String criterio;
    private String descripcion;

    // Solo para mostrar (se llenan con un JOIN a prenda, no se guardan)
    private String nombreAntes;
    private String nombreDespues;

    public CambioOutfit() {
    }

    public CambioOutfit(long outfitId, String tipo, String descripcion) {
        this.outfitId = outfitId;
        this.tipo = tipo;
        this.descripcion = descripcion;
        this.fecha = System.currentTimeMillis();
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getOutfitId() { return outfitId; }
    public void setOutfitId(long outfitId) { this.outfitId = outfitId; }

    public long getFecha() { return fecha; }
    public void setFecha(long fecha) { this.fecha = fecha; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }

    public long getPrendaAntesId() { return prendaAntesId; }
    public void setPrendaAntesId(long prendaAntesId) { this.prendaAntesId = prendaAntesId; }

    public long getPrendaDespuesId() { return prendaDespuesId; }
    public void setPrendaDespuesId(long prendaDespuesId) { this.prendaDespuesId = prendaDespuesId; }

    public String getCriterio() { return criterio; }
    public void setCriterio(String criterio) { this.criterio = criterio; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getNombreAntes() { return nombreAntes; }
    public void setNombreAntes(String nombreAntes) { this.nombreAntes = nombreAntes; }

    public String getNombreDespues() { return nombreDespues; }
    public void setNombreDespues(String nombreDespues) { this.nombreDespues = nombreDespues; }
}
