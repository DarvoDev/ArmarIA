package com.example.armariointeligente.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.armariointeligente.utils.HashUtil;
import com.example.armariointeligente.utils.ImagenUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Datos de prueba para que todos los módulos tengan algo que mostrar desde el primer día.
 * Dueño: Líder. Se borra (o se deja solo en debug) en la integración final.
 *
 * <p>Si la tabla usuario está vacía inserta: usuario demo (demo@armaria.app / demo1234),
 * 14 prendas con imagen, 1 clima, 2 eventos de hoy, 3 outfits con piezas y cambios, y preferencias.
 * No inicia sesión: hay que entrar con esa cuenta desde Login.
 */
public final class DatosDemo {

    public static final String CORREO = "demo@armaria.app";
    public static final String CONTRASENA = "demo1234";

    private DatosDemo() {
    }

    /** Llamar desde un hilo de fondo (DbExecutor). No hace nada si ya hay usuarios. */
    public static void cargarSiHaceFalta(Context context) {
        SQLiteDatabase db = DBHelper.getInstance(context).getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM usuario", null)) {
            if (c.moveToFirst() && c.getInt(0) > 0) return;
        }

        long ahora = System.currentTimeMillis();
        long dia = 24L * 60 * 60 * 1000;
        long hora = 60L * 60 * 1000;

        db.beginTransaction();
        try {
            // Usuario 1
            db.execSQL("INSERT INTO usuario (id, nombre, correo, contrasena_hash, ciudad, sensibilidad, fecha_registro) "
                            + "VALUES (1, 'Usuario Demo', ?, ?, 'Guadalajara', 'NORMAL', ?)",
                    new Object[]{CORREO, HashUtil.crear(CONTRASENA), ahora});

            // 14 prendas: id, nombre, categoria, tipo, color, hex, temporadas, abrigo, lluvia, ocasiones
            Object[][] prendas = {
                    {1, "Camisa blanca de lino", "SUPERIOR", "Camisa", "Blanco", "#FFFFFF", "TODO_EL_AÑO", 1, 0, "CASUAL,TRABAJO,FORMAL"},
                    {2, "Playera negra básica", "SUPERIOR", "Playera", "Negro", "#1E1E1E", "TODO_EL_AÑO", 1, 0, "CASUAL"},
                    {3, "Suéter beige", "SUPERIOR", "Suéter", "Beige", "#E6DCCB", "OTOÑO,INVIERNO", 2, 0, "CASUAL,TRABAJO,FORMAL"},
                    {4, "Blusa salvia", "SUPERIOR", "Blusa", "Salvia", "#8FAF9C", "TODO_EL_AÑO", 1, 0, "TRABAJO,FORMAL"},
                    {5, "Pantalón de vestir marino", "INFERIOR", "Pantalón", "Marino", "#1F2A44", "TODO_EL_AÑO", 2, 0, "TRABAJO,FORMAL"},
                    {6, "Jeans azul", "INFERIOR", "Jeans", "Celeste", "#AFC8E8", "TODO_EL_AÑO", 2, 0, "CASUAL"},
                    {7, "Falda midi terracota", "INFERIOR", "Falda", "Terracota", "#C97B63", "PRIMAVERA,VERANO", 1, 0, "CASUAL,TRABAJO"},
                    {8, "Blazer gris", "ABRIGO", "Blazer", "Gris", "#C4CCC8", "TODO_EL_AÑO", 2, 0, "TRABAJO,FORMAL"},
                    {9, "Gabardina impermeable", "ABRIGO", "Gabardina", "Beige", "#E6DCCB", "OTOÑO,INVIERNO", 3, 1, "CASUAL,TRABAJO"},
                    {10, "Tenis blancos", "CALZADO", "Tenis", "Blanco", "#FFFFFF", "TODO_EL_AÑO", 1, 0, "CASUAL,DEPORTE"},
                    {11, "Botines negros", "CALZADO", "Botines", "Negro", "#1E1E1E", "OTOÑO,INVIERNO", 2, 1, "CASUAL,TRABAJO,FORMAL"},
                    {12, "Mocasines cafés", "CALZADO", "Mocasines", "Terracota", "#C97B63", "TODO_EL_AÑO", 1, 0, "TRABAJO,FORMAL"},
                    {13, "Suéter cuello alto negro", "SUPERIOR", "Suéter", "Negro", "#1E1E1E", "TODO_EL_AÑO", 2, 0, "CASUAL,TRABAJO,FORMAL"},
                    {14, "Camisa de franela gris", "SUPERIOR", "Camisa", "Gris", "#C4CCC8", "TODO_EL_AÑO", 2, 0, "CASUAL,TRABAJO,FORMAL"},
            };
            for (Object[] p : prendas) {
                db.execSQL("INSERT INTO prenda (id, usuario_id, nombre, categoria, tipo, color, color_hex, temporadas, "
                                + "nivel_abrigo, apta_lluvia, ocasiones, fecha_registro, ruta_sin_fondo) VALUES (?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        new Object[]{p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], ahora, imagen(context, p[0])});
            }

            // Clima de hoy
            db.execSQL("INSERT INTO clima_cache (id, ciudad, fecha_consulta, temperatura, sensacion, temp_min, temp_max, "
                    + "prob_lluvia, condicion, viento) VALUES (1, 'Guadalajara', ?, 19, 18, 13, 24, 0.2, 'Clouds', 3.5)",
                    new Object[]{ahora});

            // 2 eventos de hoy
            long hoy = inicioDelDia(ahora);
            db.execSQL("INSERT INTO evento (id, usuario_id, titulo, inicio, fin, ubicacion, codigo, origen, actualizado) "
                            + "VALUES (1, 1, 'Junta con cliente', ?, ?, 'Oficina centro', 'SMART', 'MANUAL', ?)",
                    new Object[]{hoy + 10 * hora, hoy + 11 * hora, ahora});
            db.execSQL("INSERT INTO evento (id, usuario_id, titulo, inicio, fin, ubicacion, codigo, aire_libre, origen, actualizado) "
                            + "VALUES (2, 1, 'Cena con amigos', ?, ?, 'Terraza Chapultepec', 'CASUAL', 1, 'MANUAL', ?)",
                    new Object[]{hoy + 20 * hora, hoy + 22 * hora, ahora});

            // 3 outfits: uno elegido hoy, uno modificado ayer y uno descartado hace 3 días
            db.execSQL("INSERT INTO outfit (id, usuario_id, nombre, fecha, estado, origen, puntuacion, razon, favorito, version, clima_id, evento_id) "
                            + "VALUES (1, 1, 'Smart casual de oficina', ?, 'ELEGIDO', 'IA', 92, "
                            + "'Evento smart → camisa y pantalón de vestir. 19 °C → capa ligera opcional.', 1, 1, 1, 1)",
                    new Object[]{ahora});
            insertarPiezas(db, 1, new long[]{1, 8, 5, 12});

            db.execSQL("INSERT INTO outfit (id, usuario_id, nombre, fecha, estado, origen, puntuacion, razon, version, clima_id, evento_id) "
                            + "VALUES (2, 1, 'Casual de terraza', ?, 'USADO', 'MODIFICADO', 85, "
                            + "'Cena al aire libre → casual. Cambiaste los tenis por botines.', 2, 1, 2)",
                    new Object[]{ahora - dia});
            insertarPiezas(db, 2, new long[]{2, 0, 6, 11});

            db.execSQL("INSERT INTO outfit (id, usuario_id, nombre, fecha, estado, origen, puntuacion, razon, version, clima_id) "
                            + "VALUES (3, 1, 'Fresco de fin de semana', ?, 'DESCARTADO', 'IA', 70, "
                            + "'Día templado → ropa ligera.', 1, 1)",
                    new Object[]{ahora - 3 * dia});
            insertarPiezas(db, 3, new long[]{4, 0, 7, 10});

            // Historial de cambios
            cambio(db, 1, ahora, "GENERADO", null, 0, 0, null, "Generado por IA con el clima y la agenda de hoy");
            cambio(db, 1, ahora + 60_000, "ELEGIDO", null, 0, 0, null, "Elegiste este outfit");
            cambio(db, 2, ahora - dia, "GENERADO", null, 0, 0, null, "Generado por IA");
            cambio(db, 2, ahora - dia + hora, "SUSTITUCION", "CALZADO", 10, 11, "MAS_FORMAL", "Cambiaste el calzado");
            cambio(db, 3, ahora - 3 * dia, "GENERADO", null, 0, 0, null, "Generado por IA");
            cambio(db, 3, ahora - 3 * dia + hora, "DESCARTADO", null, 0, 0, null, "Descartaste este outfit");

            // Preferencias declaradas y una aprendida
            pref(db, "COLOR_FAV", "Salvia", 1, 0);
            pref(db, "COLOR_FAV", "Beige", 1, 0);
            pref(db, "COLOR_FAV", "Blanco", 1, 0);
            pref(db, "ESTILO", "Smart casual", 1, 0);
            pref(db, "ESTILO", "Minimalista", 1, 0);
            pref(db, "EVITAR", "Estampado animal", 1, 0);
            pref(db, "APRENDIDO", "categoria:CALZADO", -0.1, 1);

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Copia assets/demo/{id}.png al almacenamiento de la app y devuelve su ruta (null si falla). */
    private static String imagen(Context context, Object prendaId) {
        try (InputStream in = context.getAssets().open("demo/" + prendaId + ".png")) {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            byte[] bloque = new byte[8192];
            int leidos;
            while ((leidos = in.read(bloque)) > 0) png.write(bloque, 0, leidos);
            return ImagenUtils.guardarPngSinFondo(context, png.toByteArray());
        } catch (IOException e) {
            return null; // sin foto se muestra el gancho
        }
    }

    private static void insertarPiezas(SQLiteDatabase db, long outfitId, long[] superiorCapaInferiorCalzado) {
        String[] roles = {"SUPERIOR", "CAPA", "INFERIOR", "CALZADO"};
        for (int i = 0; i < roles.length; i++) {
            long prendaId = superiorCapaInferiorCalzado[i];
            if (prendaId == 0) continue;
            db.execSQL("INSERT INTO outfit_prenda (outfit_id, prenda_id, rol) VALUES (?, ?, ?)",
                    new Object[]{outfitId, prendaId, roles[i]});
        }
    }

    private static void cambio(SQLiteDatabase db, long outfitId, long fecha, String tipo, String rol,
                               long antes, long despues, String criterio, String descripcion) {
        db.execSQL("INSERT INTO cambio_outfit (outfit_id, fecha, tipo, rol, prenda_antes_id, prenda_despues_id, criterio, descripcion) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{outfitId, fecha, tipo, rol, antes == 0 ? null : antes,
                        despues == 0 ? null : despues, criterio, descripcion});
    }

    private static void pref(SQLiteDatabase db, String tipo, String valor, double peso, int contador) {
        db.execSQL("INSERT INTO preferencia (usuario_id, tipo, valor, peso, contador, actualizado) VALUES (1, ?, ?, ?, ?, ?)",
                new Object[]{tipo, valor, peso, contador, System.currentTimeMillis()});
    }

    private static long inicioDelDia(long millis) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
