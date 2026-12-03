package com.example.armariointeligente.repository;

import com.example.armariointeligente.utils.FechaUtils;

/**
 * Estado de los servicios externos (clima y calendario). Dueño: Integrante 3.
 * Lo devuelve {@code ContextoRepository.estadoServicios()} y lo muestra el Perfil (Integrante 1).
 *
 * <p>Uso: {@code estado.getClima().getResumen()} → "Conectado · hace 5 min".
 */
public class EstadoServicios {

    // Estados posibles de un servicio
    /** Nunca se ha intentado (app recién instalada). */
    public static final String SIN_DATOS = "SIN_DATOS";
    /** La última petición salió bien. */
    public static final String CONECTADO = "CONECTADO";
    /** La última vez no había internet. */
    public static final String SIN_CONEXION = "SIN_CONEXION";
    /** La última petición falló (llave inválida, servidor caído, respuesta inválida…). */
    public static final String ERROR = "ERROR";

    private final Servicio clima;
    private final Servicio calendario;

    public EstadoServicios(Servicio clima, Servicio calendario) {
        this.clima = clima;
        this.calendario = calendario;
    }

    public Servicio getClima() { return clima; }
    public Servicio getCalendario() { return calendario; }

    /** Estado de UN servicio. */
    public static class Servicio {

        private final String estado;
        /** Última vez que salió bien (epoch ms), 0 = nunca. */
        private final long ultimaSincronizacion;
        /** Último mensaje de error, o null. */
        private final String mensaje;

        public Servicio(String estado, long ultimaSincronizacion, String mensaje) {
            this.estado = estado;
            this.ultimaSincronizacion = ultimaSincronizacion;
            this.mensaje = mensaje;
        }

        public String getEstado() { return estado; }
        public long getUltimaSincronizacion() { return ultimaSincronizacion; }
        public String getMensaje() { return mensaje; }

        public boolean isConectado() {
            return CONECTADO.equals(estado);
        }

        /**
         * Texto listo para la UI. Ej.:
         * "Conectado · hace 5 min", "Sin conexión · datos de hace 2 h", "Error: La llave… no es válida".
         */
        public String getResumen() {
            String hace = ultimaSincronizacion > 0 ? FechaUtils.haceCuanto(ultimaSincronizacion) : null;
            switch (estado) {
                case CONECTADO:
                    return "Conectado · " + hace;
                case SIN_CONEXION:
                    return hace != null ? "Sin conexión · datos de " + hace : "Sin conexión";
                case ERROR:
                    return "Error: " + (mensaje != null ? mensaje : "no se pudo conectar");
                default:
                    return "Sin sincronizar";
            }
        }
    }
}
