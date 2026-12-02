-- =====================================================================
-- ArmarIA · Esquema SQLite (versión 1)
-- Mismo esquema que crea database/DBHelper.java.
-- Fechas: INTEGER en epoch milisegundos. Booleanos: INTEGER 0/1.
-- Se activa PRAGMA foreign_keys = ON en DBHelper.onConfigure.
-- =====================================================================

-- Cuenta del usuario. La contraseña se guarda como "sal:hashSHA256".
CREATE TABLE usuario (
  id              INTEGER PRIMARY KEY AUTOINCREMENT,
  nombre          TEXT    NOT NULL,
  correo          TEXT    NOT NULL UNIQUE,
  contrasena_hash TEXT    NOT NULL,
  ciudad          TEXT,
  sensibilidad    TEXT    DEFAULT 'NORMAL',  -- FRIOLENTO | NORMAL | CALUROSO
  usar_clima      INTEGER DEFAULT 1,
  usar_agenda     INTEGER DEFAULT 1,
  aprender        INTEGER DEFAULT 1,
  avisos_cambio   INTEGER DEFAULT 1,
  fecha_registro  INTEGER NOT NULL
);

-- Prendas del guardarropa de cada usuario.
CREATE TABLE prenda (
  id              INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id      INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  nombre          TEXT    NOT NULL,
  categoria       TEXT    NOT NULL,   -- SUPERIOR | INFERIOR | VESTIDO | ABRIGO | CALZADO | ACCESORIO
  tipo            TEXT,               -- Camisa, Pantalón, Blazer...
  color           TEXT    NOT NULL,
  color_hex       TEXT,
  temporadas      TEXT,               -- "PRIMAVERA,VERANO"
  nivel_abrigo    INTEGER DEFAULT 1,  -- 1 ligero | 2 medio | 3 abrigador
  apta_lluvia     INTEGER DEFAULT 0,
  ocasiones       TEXT,               -- "CASUAL,TRABAJO"
  marca           TEXT,
  material        TEXT,
  etiquetas       TEXT,               -- "#lino,#transpirable"
  ruta_original   TEXT,
  ruta_sin_fondo  TEXT,
  estado          TEXT DEFAULT 'DISPONIBLE', -- DISPONIBLE | LAVANDERIA | PRESTADA
  favorita        INTEGER DEFAULT 0,
  veces_usada     INTEGER DEFAULT 0,
  ultimo_uso      INTEGER,
  fecha_registro  INTEGER NOT NULL
);

-- Caché del clima (OpenWeatherMap). json_crudo = evidencia de la API.
CREATE TABLE clima_cache (
  id             INTEGER PRIMARY KEY AUTOINCREMENT,
  ciudad         TEXT NOT NULL,
  fecha_consulta INTEGER NOT NULL,
  temperatura    REAL,
  sensacion      REAL,
  temp_min       REAL,
  temp_max       REAL,
  prob_lluvia    REAL,     -- 0..1
  condicion      TEXT,     -- Clear, Rain, Clouds...
  viento         REAL,
  json_crudo     TEXT
);

-- Eventos de la agenda (manuales o del servicio de calendario).
CREATE TABLE evento (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id    INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  id_remoto     TEXT,                   -- NULL si es manual
  titulo        TEXT NOT NULL,
  inicio        INTEGER NOT NULL,
  fin           INTEGER,
  ubicacion     TEXT,
  codigo        TEXT DEFAULT 'CASUAL',  -- CASUAL | SMART | FORMAL | DEPORTE | FIESTA
  aire_libre    INTEGER DEFAULT 0,
  origen        TEXT DEFAULT 'MANUAL',  -- MANUAL | CALENDARIO
  estado        TEXT DEFAULT 'ACTIVO',  -- ACTIVO | MODIFICADO | CANCELADO
  actualizado   INTEGER
);

-- Outfits generados (o modificados por el usuario).
CREATE TABLE outfit (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id  INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  nombre      TEXT,
  fecha       INTEGER NOT NULL,
  estado      TEXT NOT NULL,   -- PROPUESTO | ELEGIDO | USADO | DESCARTADO | DESACTUALIZADO
  origen      TEXT NOT NULL,   -- IA | MODIFICADO
  puntuacion  REAL,            -- % de match
  razon       TEXT,
  favorito    INTEGER DEFAULT 0,
  version     INTEGER DEFAULT 1,
  clima_id    INTEGER REFERENCES clima_cache(id) ON DELETE SET NULL,
  evento_id   INTEGER REFERENCES evento(id) ON DELETE SET NULL
);

-- Piezas de cada outfit (una prenda por rol).
CREATE TABLE outfit_prenda (
  outfit_id  INTEGER NOT NULL REFERENCES outfit(id) ON DELETE CASCADE,
  prenda_id  INTEGER NOT NULL REFERENCES prenda(id) ON DELETE CASCADE,
  rol        TEXT NOT NULL,  -- SUPERIOR | CAPA | INFERIOR | CALZADO | ACCESORIO
  PRIMARY KEY (outfit_id, rol)
);

-- Historial de cambios de cada outfit (qué, cuándo y por qué).
CREATE TABLE cambio_outfit (
  id                INTEGER PRIMARY KEY AUTOINCREMENT,
  outfit_id         INTEGER NOT NULL REFERENCES outfit(id) ON DELETE CASCADE,
  fecha             INTEGER NOT NULL,
  tipo              TEXT NOT NULL,  -- GENERADO | SUSTITUCION | CLIMA_CAMBIO | AGENDA_CAMBIO | ELEGIDO | DESCARTADO
  rol               TEXT,
  prenda_antes_id   INTEGER REFERENCES prenda(id) ON DELETE SET NULL,
  prenda_despues_id INTEGER REFERENCES prenda(id) ON DELETE SET NULL,
  criterio          TEXT,           -- MISMO_ESTILO | MAS_FRESCO | ...
  descripcion       TEXT
);

-- Preferencias declaradas y aprendidas.
CREATE TABLE preferencia (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id  INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  tipo        TEXT NOT NULL,  -- COLOR_FAV | ESTILO | EVITAR | APRENDIDO
  valor       TEXT NOT NULL,  -- "Salvia", "Minimalista", "categoria:SUPERIOR", "color:Negro"
  peso        REAL DEFAULT 1, -- positivo = preferir, negativo = evitar
  contador    INTEGER DEFAULT 0,
  actualizado INTEGER
);
