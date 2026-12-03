package com.example.armariointeligente.repository;

/**
 * Lo que devuelve {@code ContextoRepository.sincronizar()}. Dueño: Integrante 3.
 *
 * <p>Solo INFORMA qué pasó; no toca los outfits. Quien lo recibe decide qué hacer:
 * <ul>
 *   <li>Inicio (Integrante 4): si {@link #hayCambios()}, reevalúa los outfits de hoy
 *       y muestra el aviso de outfit desactualizado.</li>
 *   <li>Si {@link #isSinConexion()}: muestra el banner "sin conexión" con los datos guardados.</li>
 *   <li>Perfil (Integrante 1): muestra los errores en las tarjetas de servicios.</li>
 * </ul>
 */
public class ResultadoSync {

    /** El clima cambió de forma que afecta a la ropa (rango de temperatura o lluvia ≥ 50 %). */
    private boolean climaCambio;
    /** Se agregó, movió o canceló un evento de HOY. */
    private boolean agendaCambio;
    /** No había internet: no se intentó nada y los datos guardados siguen igual. */
    private boolean sinConexion;
    /** Mensaje si falló el clima (null = salió bien o no se intentó). */
    private String errorClima;
    /** Mensaje si falló el calendario (null = salió bien o no se intentó). */
    private String errorCalendario;

    public ResultadoSync() {
    }

    /** Resultado cuando no hay internet. */
    public static ResultadoSync sinConexion() {
        ResultadoSync r = new ResultadoSync();
        r.sinConexion = true;
        return r;
    }

    /** ¿Algo cambió que pueda dejar un outfit desactualizado? */
    public boolean hayCambios() {
        return climaCambio || agendaCambio;
    }

    /** ¿Falló al menos uno de los dos servicios? */
    public boolean huboErrores() {
        return errorClima != null || errorCalendario != null;
    }

    public boolean isClimaCambio() { return climaCambio; }
    public void setClimaCambio(boolean climaCambio) { this.climaCambio = climaCambio; }

    public boolean isAgendaCambio() { return agendaCambio; }
    public void setAgendaCambio(boolean agendaCambio) { this.agendaCambio = agendaCambio; }

    public boolean isSinConexion() { return sinConexion; }
    public void setSinConexion(boolean sinConexion) { this.sinConexion = sinConexion; }

    public String getErrorClima() { return errorClima; }
    public void setErrorClima(String errorClima) { this.errorClima = errorClima; }

    public String getErrorCalendario() { return errorCalendario; }
    public void setErrorCalendario(String errorCalendario) { this.errorCalendario = errorCalendario; }

    @Override
    public String toString() {
        return "ResultadoSync{climaCambio=" + climaCambio + ", agendaCambio=" + agendaCambio
                + ", sinConexion=" + sinConexion + ", errorClima=" + errorClima
                + ", errorCalendario=" + errorCalendario + "}";
    }
}
