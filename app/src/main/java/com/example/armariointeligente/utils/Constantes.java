package com.example.armariointeligente.utils;

/**
 * Valores fijos que comparten todos los módulos. Dueño: Líder (archivo congelado).
 * Se guardan como String en SQLite.
 */
public final class Constantes {

    private Constantes() {
    }

    // Extras de los Intent
    public static final String EXTRA_PRENDA_ID = "prenda_id";
    public static final String EXTRA_OUTFIT_ID = "outfit_id";
    public static final String EXTRA_PRENDA_FIJA_ID = "prenda_fija_id";

    // Categorías de prenda
    public static final String CAT_SUPERIOR = "SUPERIOR";
    public static final String CAT_INFERIOR = "INFERIOR";
    public static final String CAT_VESTIDO = "VESTIDO";
    public static final String CAT_ABRIGO = "ABRIGO";
    public static final String CAT_CALZADO = "CALZADO";
    public static final String CAT_ACCESORIO = "ACCESORIO";

    // Estados de prenda
    public static final String PRENDA_DISPONIBLE = "DISPONIBLE";
    public static final String PRENDA_LAVANDERIA = "LAVANDERIA";
    public static final String PRENDA_PRESTADA = "PRESTADA";

    // Roles de una pieza dentro del outfit
    public static final String ROL_SUPERIOR = "SUPERIOR";
    public static final String ROL_CAPA = "CAPA";
    public static final String ROL_INFERIOR = "INFERIOR";
    public static final String ROL_CALZADO = "CALZADO";
    public static final String ROL_ACCESORIO = "ACCESORIO";

    // Estados de outfit
    public static final String OUTFIT_PROPUESTO = "PROPUESTO";
    public static final String OUTFIT_ELEGIDO = "ELEGIDO";
    public static final String OUTFIT_USADO = "USADO";
    public static final String OUTFIT_DESCARTADO = "DESCARTADO";
    public static final String OUTFIT_DESACTUALIZADO = "DESACTUALIZADO";

    // Origen de outfit
    public static final String ORIGEN_IA = "IA";
    public static final String ORIGEN_MODIFICADO = "MODIFICADO";

    // Tipos de cambio (tabla cambio_outfit)
    public static final String CAMBIO_GENERADO = "GENERADO";
    public static final String CAMBIO_SUSTITUCION = "SUSTITUCION";
    public static final String CAMBIO_CLIMA = "CLIMA_CAMBIO";
    public static final String CAMBIO_AGENDA = "AGENDA_CAMBIO";
    public static final String CAMBIO_ELEGIDO = "ELEGIDO";
    public static final String CAMBIO_DESCARTADO = "DESCARTADO";

    // Criterios para sustituir una pieza
    public static final String CRITERIO_MISMO_ESTILO = "MISMO_ESTILO";
    public static final String CRITERIO_MAS_FRESCO = "MAS_FRESCO";
    public static final String CRITERIO_MAS_ABRIGADO = "MAS_ABRIGADO";
    public static final String CRITERIO_MAS_FORMAL = "MAS_FORMAL";
    public static final String CRITERIO_MAS_CASUAL = "MAS_CASUAL";
    public static final String CRITERIO_OTRO_COLOR = "OTRO_COLOR";

    // Códigos de vestimenta de los eventos
    public static final String CODIGO_CASUAL = "CASUAL";
    public static final String CODIGO_SMART = "SMART";
    public static final String CODIGO_FORMAL = "FORMAL";
    public static final String CODIGO_DEPORTE = "DEPORTE";
    public static final String CODIGO_FIESTA = "FIESTA";

    // Estados de evento
    public static final String EVENTO_ACTIVO = "ACTIVO";
    public static final String EVENTO_MODIFICADO = "MODIFICADO";
    public static final String EVENTO_CANCELADO = "CANCELADO";

    // Sensibilidad térmica del usuario
    public static final String SENS_FRIOLENTO = "FRIOLENTO";
    public static final String SENS_NORMAL = "NORMAL";
    public static final String SENS_CALUROSO = "CALUROSO";

    // Tipos de preferencia
    public static final String PREF_COLOR_FAV = "COLOR_FAV";
    public static final String PREF_ESTILO = "ESTILO";
    public static final String PREF_EVITAR = "EVITAR";
    public static final String PREF_APRENDIDO = "APRENDIDO";

    // Filtros del historial (OutfitDao.listarHistorial)
    public static final String FILTRO_RECIENTES = "RECIENTES";
    public static final String FILTRO_FAVORITOS = "FAVORITOS";
    public static final String FILTRO_MODIFICADOS = "MODIFICADOS";
    public static final String FILTRO_GENERADOS_IA = "GENERADOS_IA";
    public static final String FILTRO_DESCARTADOS = "DESCARTADOS";

    // Pestañas de la barra inferior (NavegacionHelper)
    public static final int TAB_INICIO = 0;
    public static final int TAB_GUARDARROPA = 1;
    public static final int TAB_AGREGAR = 2;
    public static final int TAB_HISTORIAL = 3;
    public static final int TAB_PERFIL = 4;
}
