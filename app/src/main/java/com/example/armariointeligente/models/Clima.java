package com.example.armariointeligente.models;

/**
 * Clima consultado (tabla {@code clima_cache}). Dueño: Integrante 3.
 * Esqueleto de Fase 0 hecho por el líder: el Integrante 3 puede agregar lo que necesite.
 */
public class Clima {

    private long id;
    private String ciudad;
    private long fechaConsulta;
    private double temperatura;
    private double sensacion;
    private double tempMin;
    private double tempMax;
    private double probLluvia;   // 0..1
    private String condicion;
    private double viento;
    private String jsonCrudo;

    public Clima() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }

    public long getFechaConsulta() { return fechaConsulta; }
    public void setFechaConsulta(long fechaConsulta) { this.fechaConsulta = fechaConsulta; }

    public double getTemperatura() { return temperatura; }
    public void setTemperatura(double temperatura) { this.temperatura = temperatura; }

    public double getSensacion() { return sensacion; }
    public void setSensacion(double sensacion) { this.sensacion = sensacion; }

    public double getTempMin() { return tempMin; }
    public void setTempMin(double tempMin) { this.tempMin = tempMin; }

    public double getTempMax() { return tempMax; }
    public void setTempMax(double tempMax) { this.tempMax = tempMax; }

    public double getProbLluvia() { return probLluvia; }
    public void setProbLluvia(double probLluvia) { this.probLluvia = probLluvia; }

    public String getCondicion() { return condicion; }
    public void setCondicion(String condicion) { this.condicion = condicion; }

    public double getViento() { return viento; }
    public void setViento(double viento) { this.viento = viento; }

    public String getJsonCrudo() { return jsonCrudo; }
    public void setJsonCrudo(String jsonCrudo) { this.jsonCrudo = jsonCrudo; }
}
