package com.example.armariointeligente.models;

/** Cuenta del usuario (tabla {@code usuario}). Dueño: Integrante 1. */
public class Usuario {

    private long id;
    private String nombre;
    private String correo;
    private String contrasenaHash;   // "sal:hash"
    private String ciudad;
    private String sensibilidad = "NORMAL";
    private boolean usarClima = true;
    private boolean usarAgenda = true;
    private boolean aprender = true;
    private boolean avisosCambio = true;
    private long fechaRegistro;

    public Usuario() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getContrasenaHash() { return contrasenaHash; }
    public void setContrasenaHash(String contrasenaHash) { this.contrasenaHash = contrasenaHash; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }

    public String getSensibilidad() { return sensibilidad; }
    public void setSensibilidad(String sensibilidad) { this.sensibilidad = sensibilidad; }

    public boolean isUsarClima() { return usarClima; }
    public void setUsarClima(boolean usarClima) { this.usarClima = usarClima; }

    public boolean isUsarAgenda() { return usarAgenda; }
    public void setUsarAgenda(boolean usarAgenda) { this.usarAgenda = usarAgenda; }

    public boolean isAprender() { return aprender; }
    public void setAprender(boolean aprender) { this.aprender = aprender; }

    public boolean isAvisosCambio() { return avisosCambio; }
    public void setAvisosCambio(boolean avisosCambio) { this.avisosCambio = avisosCambio; }

    public long getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(long fechaRegistro) { this.fechaRegistro = fechaRegistro; }
}
