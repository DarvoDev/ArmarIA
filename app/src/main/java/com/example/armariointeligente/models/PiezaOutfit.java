package com.example.armariointeligente.models;

/**
 * Una pieza de un outfit (tabla {@code outfit_prenda}). Dueño: Integrante 4.
 * Esqueleto de Fase 0 hecho por el líder.
 *
 * <p>rol: SUPERIOR | CAPA | INFERIOR | CALZADO | ACCESORIO.
 * {@code prenda} es opcional: se llena con PrendaDao.obtener cuando se necesita mostrarla.
 */
public class PiezaOutfit {

    private long outfitId;
    private long prendaId;
    private String rol;
    private Prenda prenda;

    public PiezaOutfit() {
    }

    public PiezaOutfit(long prendaId, String rol) {
        this.prendaId = prendaId;
        this.rol = rol;
    }

    public long getOutfitId() { return outfitId; }
    public void setOutfitId(long outfitId) { this.outfitId = outfitId; }

    public long getPrendaId() { return prendaId; }
    public void setPrendaId(long prendaId) { this.prendaId = prendaId; }

    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }

    public Prenda getPrenda() { return prenda; }
    public void setPrenda(Prenda prenda) { this.prenda = prenda; }
}
