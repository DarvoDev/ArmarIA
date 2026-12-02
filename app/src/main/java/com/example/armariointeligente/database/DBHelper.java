package com.example.armariointeligente.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Base de datos única de la app (singleton). Dueño: Líder.
 *
 * <p>Archivo congelado tras la Fase 0: si cambia el esquema se sube {@link #VERSION}
 * y se avisa al grupo. El mismo esquema está documentado en {@code docs/schema.sql}.
 *
 * <p>Uso desde un DAO: {@code SQLiteDatabase db = DBHelper.getInstance(context).getWritableDatabase();}
 */
public class DBHelper extends SQLiteOpenHelper {

    private static final String NOMBRE = "armaria.db";
    private static final int VERSION = 1;

    private static DBHelper instancia;

    public static synchronized DBHelper getInstance(Context context) {
        if (instancia == null) {
            instancia = new DBHelper(context.getApplicationContext());
        }
        return instancia;
    }

    private DBHelper(Context context) {
        super(context, NOMBRE, null, VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true); // PRAGMA foreign_keys = ON
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE usuario ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "nombre TEXT NOT NULL,"
                + "correo TEXT NOT NULL UNIQUE,"
                + "contrasena_hash TEXT NOT NULL,"
                + "ciudad TEXT,"
                + "sensibilidad TEXT DEFAULT 'NORMAL',"
                + "usar_clima INTEGER DEFAULT 1,"
                + "usar_agenda INTEGER DEFAULT 1,"
                + "aprender INTEGER DEFAULT 1,"
                + "avisos_cambio INTEGER DEFAULT 1,"
                + "fecha_registro INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE prenda ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "usuario_id INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,"
                + "nombre TEXT NOT NULL,"
                + "categoria TEXT NOT NULL,"
                + "tipo TEXT,"
                + "color TEXT NOT NULL,"
                + "color_hex TEXT,"
                + "temporadas TEXT,"
                + "nivel_abrigo INTEGER DEFAULT 1,"
                + "apta_lluvia INTEGER DEFAULT 0,"
                + "ocasiones TEXT,"
                + "marca TEXT,"
                + "material TEXT,"
                + "etiquetas TEXT,"
                + "ruta_original TEXT,"
                + "ruta_sin_fondo TEXT,"
                + "estado TEXT DEFAULT 'DISPONIBLE',"
                + "favorita INTEGER DEFAULT 0,"
                + "veces_usada INTEGER DEFAULT 0,"
                + "ultimo_uso INTEGER,"
                + "fecha_registro INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE clima_cache ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "ciudad TEXT NOT NULL,"
                + "fecha_consulta INTEGER NOT NULL,"
                + "temperatura REAL,"
                + "sensacion REAL,"
                + "temp_min REAL,"
                + "temp_max REAL,"
                + "prob_lluvia REAL,"
                + "condicion TEXT,"
                + "viento REAL,"
                + "json_crudo TEXT)");

        db.execSQL("CREATE TABLE evento ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "usuario_id INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,"
                + "id_remoto TEXT,"
                + "titulo TEXT NOT NULL,"
                + "inicio INTEGER NOT NULL,"
                + "fin INTEGER,"
                + "ubicacion TEXT,"
                + "codigo TEXT DEFAULT 'CASUAL',"
                + "aire_libre INTEGER DEFAULT 0,"
                + "origen TEXT DEFAULT 'MANUAL',"
                + "estado TEXT DEFAULT 'ACTIVO',"
                + "actualizado INTEGER)");

        db.execSQL("CREATE TABLE outfit ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "usuario_id INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,"
                + "nombre TEXT,"
                + "fecha INTEGER NOT NULL,"
                + "estado TEXT NOT NULL,"
                + "origen TEXT NOT NULL,"
                + "puntuacion REAL,"
                + "razon TEXT,"
                + "favorito INTEGER DEFAULT 0,"
                + "version INTEGER DEFAULT 1,"
                + "clima_id INTEGER REFERENCES clima_cache(id) ON DELETE SET NULL,"
                + "evento_id INTEGER REFERENCES evento(id) ON DELETE SET NULL)");

        db.execSQL("CREATE TABLE outfit_prenda ("
                + "outfit_id INTEGER NOT NULL REFERENCES outfit(id) ON DELETE CASCADE,"
                + "prenda_id INTEGER NOT NULL REFERENCES prenda(id) ON DELETE CASCADE,"
                + "rol TEXT NOT NULL,"
                + "PRIMARY KEY (outfit_id, rol))");

        db.execSQL("CREATE TABLE cambio_outfit ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "outfit_id INTEGER NOT NULL REFERENCES outfit(id) ON DELETE CASCADE,"
                + "fecha INTEGER NOT NULL,"
                + "tipo TEXT NOT NULL,"
                + "rol TEXT,"
                + "prenda_antes_id INTEGER REFERENCES prenda(id) ON DELETE SET NULL,"
                + "prenda_despues_id INTEGER REFERENCES prenda(id) ON DELETE SET NULL,"
                + "criterio TEXT,"
                + "descripcion TEXT)");

        db.execSQL("CREATE TABLE preferencia ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "usuario_id INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,"
                + "tipo TEXT NOT NULL,"
                + "valor TEXT NOT NULL,"
                + "peso REAL DEFAULT 1,"
                + "contador INTEGER DEFAULT 0,"
                + "actualizado INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Proyecto escolar: al cambiar de versión se borra todo y se vuelve a crear.
        String[] tablas = {"preferencia", "cambio_outfit", "outfit_prenda", "outfit",
                "evento", "clima_cache", "prenda", "usuario"};
        for (String t : tablas) {
            db.execSQL("DROP TABLE IF EXISTS " + t);
        }
        onCreate(db);
    }
}
