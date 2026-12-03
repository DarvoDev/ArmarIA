# ArmarIA — Armario Inteligente y Generador de Outfits con IA

Este documento reúne todo el contexto del proyecto final de Desarrollo de Aplicaciones Móviles: la idea, los requisitos, el stack, el diseño de la interfaz, las pantallas ya construidas en XML, el modelo de datos propuesto, las APIs externas, la lógica de recomendación y los pasos que faltan.

> **Estado actual:** la interfaz está completa en XML (26 layouts más recursos de diseño) y las **12 Activities ya existen en `activities/`, registradas en el Manifest, pero vacías**: cada una solo hace `setContentView` y trae en su Javadoc la lista de lógica pendiente. Por ahora el lanzador es `MainActivity` (Inicio); cuando `SplashActivity` tenga lógica, el `intent-filter` LAUNCHER se pasa a ella. El proyecto compila (`assembleDebug`) y `lintDebug` termina sin errores.
>
> **Identificación de usuarios:** solo correo y contraseña. No hay inicio de sesión con Google ni Apple porque ningún requisito lo pide.

---

## Índice

1. [Idea del proyecto](#1-idea-del-proyecto)
2. [Requisitos funcionales (armario_inteligente.md)](#2-requisitos-funcionales-armario_inteligentemd)
3. [Requisitos técnicos y rúbrica (proyecto_final_moviles.md)](#3-requisitos-técnicos-y-rúbrica-proyecto_final_movilesmd)
4. [Stack tecnológico](#4-stack-tecnológico)
5. [Sistema de diseño (UI)](#5-sistema-de-diseño-ui)
6. [Inventario de pantallas y layouts](#6-inventario-de-pantallas-y-layouts)
7. [Flujo de navegación](#7-flujo-de-navegación)
8. [Modelo de datos (SQLite)](#8-modelo-de-datos-sqlite)
9. [Servicios externos (Volley)](#9-servicios-externos-volley)
10. [Lógica de combinación de prendas](#10-lógica-de-combinación-de-prendas)
11. [Cuando cambian los datos externos](#11-cuando-cambian-los-datos-externos)
12. [Historial de cambios y aprendizaje de preferencias](#12-historial-de-cambios-y-aprendizaje-de-preferencias)
13. [Identificación de usuarios](#13-identificación-de-usuarios)
14. [Arquitectura y paquetes sugeridos](#14-arquitectura-y-paquetes-sugeridos)
15. [Cómo cubre el proyecto la rúbrica](#15-cómo-cubre-el-proyecto-la-rúbrica)
16. [Próximos pasos](#16-próximos-pasos)
17. [Referencia de IDs por layout](#17-referencia-de-ids-por-layout)
18. [Notas de la entrega en papel (examen conceptual)](#18-notas-de-la-entrega-en-papel-examen-conceptual)

---

## 1. Idea del proyecto

Una aplicación móvil que convierte el guardarropa físico de una persona en un **guardarropa digital inteligente**:

- El usuario fotografía sus prendas. El sistema **elimina el fondo** de la foto y conserva solo la prenda.
- Cada prenda se **clasifica** (tipo, color, temporada, nivel de abrigo, ocasión, material, etiquetas) y se guarda en un **catálogo digital**.
- Con el catálogo, el **clima del día** y la **agenda del usuario**, la app **genera outfits** que se muestran en un **carrusel**.
- El usuario puede **cambiar una sola pieza** del outfit (por ejemplo, conservar el pantalón y cambiar la camisa) sin descartar el resto.
- Se guarda un **historial** de los outfits generados y de los **cambios** que hizo el usuario. Con esas decisiones, la app **aprende preferencias** para futuras recomendaciones.
- Si el clima o la agenda cambian, o el usuario agrega prendas nuevas, la app **reevalúa** las recomendaciones que ya había generado.

Nombre del repositorio: **ArmarIA** · Nombre de la app: **Armario Inteligente**.

---

## 2. Requisitos funcionales (armario_inteligente.md)

| # | Requisito | Cómo se cubre en la UI |
|---|-----------|------------------------|
| 1 | Registrar prendas con fotografía | `activity_agregar_prenda`: botones *Tomar foto* y *Galería* |
| 2 | Eliminar el fondo de la imagen | `activity_agregar_prenda`: vista previa sin fondo, miniatura *ORIGINAL*, estado *Fondo removido*, capa de carga `layoutProcesando` |
| 3 | Clasificar como mínimo por tipo, color y temporada (se pueden añadir más atributos) | Chips de categoría, muestras de color, chips de temporada, más **nivel de abrigo**, **apta para lluvia**, **ocasión**, marca, material y etiquetas |
| 4 | Catálogo digital para consultar, organizar y administrar prendas | `activity_guardarropa` (cuadrícula, búsqueda, filtros rápidos), `bottom_sheet_filtros`, `activity_detalle_prenda` |
| 5 | Distinguir las prendas disponibles | Pastilla de estado en `item_prenda` (*Disponible / En lavandería*) y filtro *Solo disponibles* |
| 6 | Perfil de usuario relacionado con sus outfits | `activity_perfil`, `activity_editar_preferencias` |
| 7 | Consultar combinaciones pasadas y distinguirlas de las actuales | `activity_historial` (estado *En uso hoy / Usado ayer / Generado por IA*), `activity_detalle_outfit` |
| 8 | Identificación de usuarios | `activity_login`, `activity_registro` (cuentas locales en SQLite) |
| 9 | Outfits en formato carrusel | `activity_main` → `rvOutfits` (RecyclerView horizontal) con `item_outfit_carrusel` |
| 10 | Cambiar una prenda sin descartar el outfit | Botón `btnCambiarPieza` en cada pieza → `bottom_sheet_cambiar_prenda` (muestra *Se conservan: …*) |
| 11 | Considerar el clima (temperatura, lluvia…) | `cardClima` en Inicio, con `txtImpactoClima` que explica cómo influye el clima |
| 12 | Considerar el calendario | `cardAgenda` en Inicio, `activity_agenda`, `dialog_evento` (código de vestimenta, al aire libre) |
| 13 | Responder a datos que cambian | Banner `layoutAvisoCambio` (clima o agenda cambiaron), `txtCambioEvento` (*Horario cambiado / Cancelado*), banner `layoutAvisoSinConexion` |
| 14 | Historial de cambios de cada outfit | `activity_detalle_outfit` → `rvCambios` con `item_cambio_historial` (antes → después) |
| 15 | Aprender de las decisiones del usuario | Sección *Aprendido de tus decisiones* en `activity_perfil` y switch *Aprender de mis cambios* |
| 16 | Lógica de combinación explicable | `txtRazonOutfit` (carrusel y detalle) explica por qué se eligió el outfit y qué se descartó |
| 17 | Conexión con APIs de clima y calendario, y qué pasa si fallan | Tarjetas de servicios externos en Perfil, *Sincronizar ahora*, avisos de error o sin conexión |

---

## 3. Requisitos técnicos y rúbrica (proyecto_final_moviles.md)

**Objetivo general:** construir una app móvil funcional con una UI cuidada y coherente, **almacenamiento local en SQLite** y **consumo de un servicio web/API REST con Volley**, aplicando buenas prácticas de arquitectura.

### Alcance

1. **UI/UX:** navegación clara entre pantallas (catálogo, detalle, formulario de alta/edición, consulta remota). Diseño consistente (tipografía, paleta, espaciado), **estados de carga y error**, y adaptación a distintas resoluciones.
2. **SQLite:** tablas con relaciones, claves primarias, tipos adecuados y **CRUD completo**. El helper de base de datos se maneja sin fugas de memoria y sin bloquear el hilo principal.
3. **Volley:** peticiones HTTP (GET/POST/PUT/DELETE), **parseo de JSON** y manejo de errores de red (sin conexión, timeout, respuestas HTTP no exitosas).
4. **Integración local + web:** combinar los datos de Volley con SQLite (caché, guardado local, sincronización, historial de consultas).

### Entregables

- Código fuente completo, limpio, comentado y organizado por paquetes o capas.
- Script o estructura documentada de la base de datos, y evidencia de conexión con el servicio web (API real, mock o servicio de prueba).
- Demostración o defensa que explique el flujo de datos entre UI, SQLite y Volley.

### Rúbrica (100 puntos, 4 criterios de 25)

| Criterio | Excelente (25) |
|----------|----------------|
| 1. UI/UX | Interfaz limpia y coherente, navegación fluida, buena jerarquía visual, retroalimentación clara ante cargas o errores |
| 2. SQLite | Esquema bien estructurado, CRUD completo y estable, lógica de BD encapsulada |
| 3. Volley | Peticiones bien estructuradas, parseo JSON preciso, manejo sólido de errores y de respuestas vacías o inválidas |
| 4. Integración, código y defensa | Integración fluida SQLite + Volley, código modular y sin *crashes*, explicación clara |

---

## 4. Stack tecnológico

| Capa | Tecnología |
|------|------------|
| Lenguaje | **Java 11** (`sourceCompatibility` / `targetCompatibility` = 11) |
| UI | **XML** (layouts con `LinearLayout`, `FrameLayout`, `ScrollView` y `RecyclerView`, siguiendo el estilo sencillo de los proyectos del curso, p. ej. `Examen_ControlGastos`) |
| SDK | `minSdk 24`, `targetSdk 36`, `compileSdk 36` |
| Build | Gradle (Kotlin DSL `*.gradle.kts`), Android Gradle Plugin **9.2.1**, catálogo de versiones `gradle/libs.versions.toml`, JDK 21 para el daemon |
| Librerías actuales | `androidx.appcompat 1.8.0`, `com.google.android.material 1.14.0` (Material 3: Chips, MaterialButton, MaterialSwitch, BottomSheet, ExtendedFAB), `androidx.constraintlayout 2.2.2`, `androidx.activity 1.13.0`. `RecyclerView` y `NestedScrollView` llegan como dependencias transitivas de Material |
| Persistencia | **SQLite** nativo con `SQLiteOpenHelper` (pendiente) |
| Red | **Volley** `com.android.volley:volley:1.2.1` (pendiente de agregar) |
| Paquete | `com.example.armariointeligente` |
| Tema | `Theme.ArmarioInteligente` → `Theme.Material3.Light.NoActionBar` (solo modo claro; se eliminó `values-night`) |

Para agregar Volley más adelante:

```toml
# gradle/libs.versions.toml
[versions]
volley = "1.2.1"
[libraries]
volley = { group = "com.android.volley", name = "volley", version.ref = "volley" }
```

```kotlin
// app/build.gradle.kts
implementation(libs.volley)
```

```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.CAMERA" />
```

---

## 5. Sistema de diseño (UI)

El diseño se basa en la guía `GUIA_UI_armario_inteligente_ai_wardrobe` (diseño "Smart Wardrobe & AI Stylist": minimalismo editorial, fondo marfil, acentos verde salvia y coral, esquinas muy redondeadas, sombras suaves).

### Paleta (`res/values/colors.xml`)

| Recurso | Hex | Uso |
|---------|-----|-----|
| `primario` | `#22533E` | Botones principales, títulos de marca, elementos activos |
| `primario_medio` | `#3B6B55` | Verde salvia de la guía |
| `primario_suave` | `#E8F0EC` | Fondos de chips seleccionados, pastillas, iconos |
| `primario_tag` | `#B5E9CE` | Pastillas de estado activo (*En uso hoy*, *48 prendas*) |
| `coral` / `coral_medio` / `coral_suave` | `#9C4141` / `#F28482` / `#FDF2F0` | Favoritos, reglas de descarte, cerrar sesión, alertas |
| `fondo` | `#FAFAF9` | Fondo de pantalla (marfil) |
| `superficie` | `#FFFFFF` | Tarjetas |
| `superficie_variante` | `#F4F4F5` | Inputs, fondos de imagen |
| `superficie_lila` | `#F6F2F7` | Contenedores tonales (piezas del outfit) |
| `texto_principal` / `texto_secundario` | `#18181B` / `#71717A` | Texto |
| `divisor` | `#E4E4E7` | Líneas y bordes |
| `error`, `advertencia` | `#BA1A1A`, `#8A5A00` | Estados de error y de aviso por cambios |
| `prenda_*` | varios | Muestras de color de las prendas (marfil, beige, salvia, negro, marino…) |

### Recursos de diseño

- **`values/dimens.xml`**: escala de espacios de 4 dp (`espacio_xs` 4 → `espacio_xl` 32), margen de pantalla de 16 dp, alturas (input 48, botón 52, barra 64, nav 72), radios y tamaños de texto.
- **`values/styles.xml`**: estilos reutilizables para que todas las pantallas se vean igual:
  - Contenedores: `Tarjeta`, `BarraSuperior`, `IconoAccion`, `IconoCirculo`
  - Textos: `TextoTituloPantalla`, `TituloBarra`, `TextoSeccion`, `TextoSobretitulo`, `TextoEtiqueta`, `TextoTitulo`, `TextoCuerpo`, `TextoSubtitulo`, `TextoEnlace`
  - Pastillas: `Pill`, `PillCoral`, `PillGris`
  - Formularios: `CampoTexto`, `Segmento` (RadioButton tipo segmento), `OpcionTarjeta` (RadioButton tipo tarjeta)
  - Botones: `BotonPrincipal`, `BotonSecundario`, `BotonContorno`, `BotonPeligro`, `BotonTexto`
  - Chips: `ChipFiltro` (seleccionable), `ChipEtiqueta` (con botón para quitar)
  - Colores: `MuestraColor`, `ColumnaColor`, `TextoMuestraColor`
  - Otros: `FilaAtributo`, `TextoClave`, `TextoValor`, `Divisor`, `AsaBottomSheet`, `ItemNav`, `IconoNav`, `TextoNav`
- **`res/color/`**: selectores por estado (`chip_fondo`, `chip_borde`, `chip_texto`, `segmento_texto`, `nav_icono`).
- **`res/drawable/`**:
  - Fondos `bg_*`: tarjeta, pastillas, banners, círculos, nodos de línea de tiempo, bottom nav, barra de progreso y selectores.
  - Iconos vectoriales Material `ic_*` en 24 dp, con variante `ic_*_chico` de 16 dp para usar dentro de textos y pastillas.
- **`values/strings.xml`**: todos los textos fijos están en español en `strings.xml`. Los datos de ejemplo de las vistas usan `tools:text`, así que **solo aparecen en el editor de diseño** y en tiempo de ejecución los llena Java.
- **Tipografía**: la guía usa *Plus Jakarta Sans*. Por ahora se usa la fuente del sistema. Se puede agregar después como fuente descargable o en `res/font`.

### Patrones de UI

- **Barra inferior flotante** (`layout_bottom_nav`): Inicio, Guardarropa, **Agregar (+)**, Historial, Perfil. La pestaña activa se marca desde Java con `navX.setSelected(true)`, y el selector `nav_icono` la pinta de verde.
- **Estados de carga, vacío y error** (`layout_estado`): `ProgressBar` + icono + título + mensaje + botón *Reintentar*. Se incluye en cada pantalla con lista o datos remotos.
- **Banners de contexto**: aviso de cambio (amarillo), sin conexión (rojo) y explicación de la IA (lila).
- **Bottom sheets** con esquinas superiores de 28 dp: el tema define `bottomSheetDialogTheme` → `Tema.BottomSheet`.

---

## 6. Inventario de pantallas y layouts

Ruta: `app/src/main/res/layout/`. La columna "Activity" indica la clase ya creada en `com.example.armariointeligente.activities` (cada layout apunta a ella con `tools:context`).

### Pantallas (Activities)

| Layout | Activity | Propósito |
|--------|-------------------|-----------|
| `activity_splash.xml` | `SplashActivity` | Revisa la sesión guardada y precarga clima y agenda |
| `activity_login.xml` | `LoginActivity` | Onboarding + inicio de sesión (correo/contraseña), error y carga |
| `activity_registro.xml` | `RegistroActivity` | Crear cuenta: nombre, correo, contraseña, **ciudad** (para el clima) y **sensibilidad térmica** |
| `activity_main.xml` | `MainActivity` (Inicio) | Saludo, sincronización, **agenda**, **clima con su impacto**, **carrusel de outfits**, avisos de cambio o sin conexión, botones *Regenerar / Elegir / Personalizar* |
| `activity_guardarropa.xml` | `GuardarropaActivity` | Catálogo: contador, buscador, botón de filtros, chips por categoría, cuadrícula de 2 columnas, estado vacío |
| `activity_agregar_prenda.xml` | `AgregarPrendaActivity` | Asistente de 3 pasos: captura → foto sin fondo → clasificación (nombre, marca, material, categoría, color, temporada, nivel de abrigo, lluvia, ocasión, etiquetas) → guardar. También sirve para **editar** |
| `activity_detalle_prenda.xml` | `DetallePrendaActivity` | Foto, marca, estado, métricas de uso, atributos, combinaciones recomendadas, *Editar*, *Crear outfit*, *Eliminar* |
| `activity_historial.xml` | `HistorialActivity` | Línea de tiempo de outfits con filtros (*Recientes, Favoritos, Modificados, Generados por IA, Descartados*) y selector de mes |
| `activity_detalle_outfit.xml` | `DetalleOutfitActivity` | Piezas, **contexto con el que se generó** (clima + evento), **explicación de la lógica**, **evolución de la propuesta** (cambios), repetir o eliminar |
| `activity_perfil.xml` | `PerfilActivity` | Datos y estadísticas, preferencias de estilo y color, reglas de descarte, **aprendido de tus decisiones**, **servicios externos** (calendario y clima), sincronizar, cerrar sesión |
| `activity_editar_preferencias.xml` | `EditarPreferenciasActivity` | Editar nombre, ciudad, sensibilidad, colores, estilos, reglas a evitar y qué fuentes usa el generador (clima, agenda, aprendizaje, avisos) |
| `activity_agenda.xml` | `AgendaActivity` | Eventos del día (sincronizados o manuales), selector de día, origen de los datos y FAB *Nuevo evento* |

### Diálogos y bottom sheets

| Layout | Uso |
|--------|-----|
| `bottom_sheet_filtros.xml` | Filtros avanzados: categoría, temporada, rango de temperatura (con el clima actual), ocasión, color, disponibilidad y uso |
| `bottom_sheet_cambiar_prenda.xml` | Sustituir una pieza: piezas que se conservan, criterio (*mismo estilo, más fresco, más abrigado, neutros, más formal*), alternativas, confirmar o cancelar |
| `dialog_evento.xml` | Crear o editar un evento manual: título, horas, ubicación, código de vestimenta, al aire libre, eliminar |

### Items de listas (RecyclerView)

| Layout | Lista donde se usa |
|--------|--------------------|
| `item_outfit_carrusel.xml` | `rvOutfits` (Inicio). Incluye 4 `item_pieza_outfit` y la explicación `txtRazonOutfit` |
| `item_pieza_outfit.xml` | Pieza de un outfit (se incluye como superior, capa, inferior y calzado) con el botón `btnCambiarPieza` |
| `item_prenda.xml` | `rvPrendas` (Guardarropa) |
| `item_prenda_alternativa.xml` | `rvAlternativas` (Cambiar prenda). Se marca con `setSelected(true)` |
| `item_combinacion.xml` | `rvCombinaciones` (Detalle de prenda) |
| `item_historial_outfit.xml` | `rvHistorial` (Historial) |
| `item_cambio_historial.xml` | `rvCambios` (Detalle de outfit) |
| `item_evento.xml` | `rvEventos` (Agenda) |

### Layouts reutilizables (`<include>`)

| Layout | Contenido |
|--------|-----------|
| `layout_bottom_nav.xml` | Barra de navegación inferior |
| `layout_header.xml` | Avatar + nombre de la app + pastilla de clima (`txtClimaHeader`) |
| `layout_estado.xml` | Carga, vacío o error genérico. Al incluirlo con `android:id` (p. ej. `estadoOutfits`) **ese id reemplaza** el `layoutEstado` de la raíz. Los hijos (`progressEstado`, `txtEstadoTitulo`…) se buscan desde la vista incluida |

**Total:** 12 pantallas, 3 diálogos o bottom sheets, 8 items y 3 includes = **26 layouts**.

---

## 7. Flujo de navegación

```mermaid
flowchart TD
    S[Splash] -->|sin sesión| L[Login]
    S -->|con sesión| M[Inicio]
    L --> R[Registro]
    R --> M
    L --> M
    M -- tarjeta agenda --> A[Agenda] --> DE[Diálogo evento]
    M -- cambiar pieza --> BC[Bottom sheet Cambiar prenda]
    M <--> G[Guardarropa]
    M <--> H[Historial]
    M <--> P[Perfil]
    G --> F[Bottom sheet Filtros]
    G --> DP[Detalle prenda]
    DP -- Editar --> AP[Agregar / editar prenda]
    nav((Agregar +)) --> AP
    H --> DO[Detalle outfit]
    P --> EP[Editar preferencias]
    P -- Cerrar sesión --> L
```

La barra inferior conecta **Inicio, Guardarropa, Agregar, Historial y Perfil** desde cualquiera de las pantallas principales.

---

## 8. Modelo de datos (SQLite)

Esquema propuesto. Todas las tablas del usuario llevan `usuario_id`, así que **cada guardarropa, outfit e historial queda asociado a una cuenta**. Las fechas se guardan como `INTEGER` (epoch en milisegundos). Los booleanos son `INTEGER` 0/1.

```sql
CREATE TABLE usuario (
  id              INTEGER PRIMARY KEY AUTOINCREMENT,
  nombre          TEXT    NOT NULL,
  correo          TEXT    NOT NULL UNIQUE,
  contrasena_hash TEXT    NOT NULL,          -- SHA-256 + sal
  ciudad          TEXT,
  sensibilidad    TEXT    DEFAULT 'NORMAL',  -- FRIOLENTO | NORMAL | CALUROSO
  usar_clima      INTEGER DEFAULT 1,
  usar_agenda     INTEGER DEFAULT 1,
  aprender        INTEGER DEFAULT 1,
  avisos_cambio   INTEGER DEFAULT 1,
  fecha_registro  INTEGER NOT NULL
);

CREATE TABLE prenda (
  id              INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id      INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  nombre          TEXT    NOT NULL,
  categoria       TEXT    NOT NULL,   -- SUPERIOR | INFERIOR | VESTIDO | ABRIGO | CALZADO | ACCESORIO
  tipo            TEXT,               -- Camisa, Pantalón, Blazer...
  color           TEXT    NOT NULL,   -- nombre
  color_hex       TEXT,
  temporadas      TEXT,               -- "PRIMAVERA,VERANO" (o tabla puente)
  nivel_abrigo    INTEGER DEFAULT 1,  -- 1 ligero | 2 medio | 3 abrigador
  apta_lluvia     INTEGER DEFAULT 0,
  ocasiones       TEXT,               -- "CASUAL,TRABAJO"
  marca           TEXT,
  material        TEXT,
  etiquetas       TEXT,               -- "#lino,#transpirable"
  ruta_original   TEXT,               -- foto original (almacenamiento interno)
  ruta_sin_fondo  TEXT,               -- PNG con el fondo eliminado
  estado          TEXT DEFAULT 'DISPONIBLE', -- DISPONIBLE | LAVANDERIA | PRESTADA
  favorita        INTEGER DEFAULT 0,
  veces_usada     INTEGER DEFAULT 0,
  ultimo_uso      INTEGER,
  fecha_registro  INTEGER NOT NULL
);

CREATE TABLE outfit (
  id               INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id       INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  nombre           TEXT,
  fecha            INTEGER NOT NULL,  -- día para el que se generó
  estado           TEXT NOT NULL,     -- PROPUESTO | ELEGIDO | USADO | DESCARTADO | DESACTUALIZADO
  origen           TEXT NOT NULL,     -- IA | MODIFICADO
  puntuacion       REAL,              -- % de match
  razon            TEXT,              -- explicación generada
  favorito         INTEGER DEFAULT 0,
  version          INTEGER DEFAULT 1,
  clima_id         INTEGER REFERENCES clima_cache(id),
  evento_id        INTEGER REFERENCES evento(id)
);

CREATE TABLE outfit_prenda (
  outfit_id  INTEGER NOT NULL REFERENCES outfit(id) ON DELETE CASCADE,
  prenda_id  INTEGER NOT NULL REFERENCES prenda(id) ON DELETE CASCADE,
  rol        TEXT NOT NULL,  -- SUPERIOR | CAPA | INFERIOR | CALZADO | ACCESORIO
  PRIMARY KEY (outfit_id, rol)
);

CREATE TABLE cambio_outfit (
  id               INTEGER PRIMARY KEY AUTOINCREMENT,
  outfit_id        INTEGER NOT NULL REFERENCES outfit(id) ON DELETE CASCADE,
  fecha            INTEGER NOT NULL,
  tipo             TEXT NOT NULL,   -- GENERADO | SUSTITUCION | CLIMA_CAMBIO | AGENDA_CAMBIO | ELEGIDO | DESCARTADO
  rol              TEXT,            -- pieza afectada
  prenda_antes_id  INTEGER REFERENCES prenda(id),
  prenda_despues_id INTEGER REFERENCES prenda(id),
  criterio         TEXT,            -- MISMO_ESTILO | MAS_FRESCO | ...
  descripcion      TEXT
);

CREATE TABLE evento (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id    INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  id_remoto     TEXT,              -- id en el servicio de calendario (NULL si es manual)
  titulo        TEXT NOT NULL,
  inicio        INTEGER NOT NULL,
  fin           INTEGER,
  ubicacion     TEXT,
  codigo        TEXT DEFAULT 'CASUAL', -- CASUAL | SMART | FORMAL | DEPORTE | FIESTA
  aire_libre    INTEGER DEFAULT 0,
  origen        TEXT DEFAULT 'MANUAL', -- MANUAL | CALENDARIO
  estado        TEXT DEFAULT 'ACTIVO', -- ACTIVO | MODIFICADO | CANCELADO
  actualizado   INTEGER
);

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
  json_crudo     TEXT      -- respuesta original (evidencia de la API)
);

CREATE TABLE preferencia (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  usuario_id  INTEGER NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  tipo        TEXT NOT NULL,  -- COLOR_FAV | ESTILO | EVITAR | APRENDIDO
  valor       TEXT NOT NULL,  -- "Salvia", "Minimalista", "Estampado animal", "categoria:CAMISA"
  peso        REAL DEFAULT 1, -- positivo = preferir, negativo = evitar
  contador    INTEGER DEFAULT 0,
  actualizado INTEGER
);
```

**CRUD por pantalla:**

| Entidad | Crear | Leer | Actualizar | Eliminar |
|---------|-------|------|------------|----------|
| Prenda | Agregar prenda | Guardarropa / Detalle | Editar (misma pantalla de agregar), favorito, estado | Detalle → *Eliminar prenda* |
| Outfit | Generador (Inicio) | Carrusel / Historial / Detalle | Sustituir pieza, elegir, favorito | Detalle outfit → *Eliminar del historial* |
| Evento | Diálogo evento / sincronización | Agenda / Inicio | Diálogo evento / sincronización | Diálogo → *Eliminar evento* |
| Usuario y preferencias | Registro | Perfil | Editar preferencias | Reiniciar aprendizaje |

Recomendaciones: usar un único `DBHelper` (singleton con `getApplicationContext()`), DAOs por entidad, `PRAGMA foreign_keys=ON` en `onConfigure`, y ejecutar las consultas en un `ExecutorService` para devolver el resultado al hilo principal y no bloquear la UI.

---

## 9. Servicios externos (Volley)

| Servicio | Uso | Endpoint sugerido | Se guarda en |
|----------|-----|-------------------|--------------|
| **Clima** | Temperatura, sensación, mín/máx, probabilidad de lluvia, condición y viento | OpenWeatherMap `GET https://api.openweathermap.org/data/2.5/weather?q={ciudad}&units=metric&lang=es&appid={KEY}` y `.../forecast` (probabilidad de lluvia `pop` por franja de 3 h) | `clima_cache` |
| **Calendario** | Eventos del día (hora, título, lugar, código de vestimenta, aire libre) | Opción A (recomendada para el curso): **API mock REST** (MockAPI, JSON Server o similar) con `GET/POST/PUT/DELETE /eventos`. Opción B: Google Calendar API (`GET /calendar/v3/calendars/primary/events`), que requiere OAuth | `evento` |
| **Remoción de fondo** | PNG de la prenda sin fondo | Opción A: API REST tipo remove.bg (`POST multipart`, requiere un `Request` personalizado en Volley). Opción B (sin red): **ML Kit Subject Segmentation** en el dispositivo | Archivo interno + `prenda.ruta_sin_fondo` |

### Calendario: servicio elegido (MockAPI)

`https://api.mockapi.com/eventos` con el encabezado `x-api-key: {MOCKAPI_KEY}` (en Java, `BuildConfig.MOCKAPI_KEY`). El `GET` devuelve la lista **dentro de `data`**: `{"data": [ {...}, {...} ]}`.

| Campo JSON | Tipo | Columna en `evento` |
|------------|------|---------------------|
| `id` | texto (UUID) | `id_remoto` |
| `titulo` | texto | `titulo` |
| `inicio`, `fin` | fecha ISO 8601 con zona (`2026-12-02T17:00:00-06:00`) | `inicio`, `fin` (epoch en ms) |
| `ubicacion` | texto | `ubicacion` |
| `codigo` | `CASUAL`, `SMART`, `FORMAL`, `DEPORTE` o `FIESTA` | `codigo` |
| `aireLibre` | booleano | `aire_libre` |
| `updatedAt` | fecha ISO 8601 en UTC (`2026-12-03T01:28:02.277Z`) | `actualizado` |

Para dejar eventos con fecha de hoy antes de una prueba: `sh docs/cargar_eventos_mock.sh` (borra los que hubiera).

### Manejo de errores en Volley (qué ve el usuario)

| Situación | Clase Volley | Respuesta en la UI |
|-----------|--------------|--------------------|
| Sin conexión | `NoConnectionError` | Banner `layoutAvisoSinConexion` + datos de `clima_cache` / `evento` |
| Tiempo agotado | `TimeoutError` (`DefaultRetryPolicy` con 2 reintentos) | Mismo banner + botón *Reintentar* |
| HTTP 4xx/5xx | `ServerError`, `AuthFailureError` | `layout_estado` con mensaje de error; en Perfil, el estado del servicio aparece como *Error* |
| JSON vacío o inválido | `JSONException` al parsear | Se ignora la respuesta y se conserva la caché. Se registra en el log |
| Falló la remoción de fondo | cualquier error | Se guarda la foto original y se muestra *Ajustar / Reintentar* en `layoutResultadoFondo` |

**Integración local + web:** toda respuesta de Volley se **persiste en SQLite** antes de mostrarse (*cache-first*). La UI siempre lee de SQLite, así que funciona sin conexión y conserva el clima y el evento con los que se generó cada outfit (evidencia en `activity_detalle_outfit`).

---

## 10. Lógica de combinación de prendas

**Estructura de un outfit:** `SUPERIOR + INFERIOR + CALZADO`, o `VESTIDO + CALZADO`. Se agrega `CAPA` (abrigo o chaqueta) si la temperatura es menor a 18 °C o hay lluvia, y un `ACCESORIO` opcional.

### 1) Filtros duros: descartan prendas

1. La prenda debe estar `DISPONIBLE`.
2. **Temperatura** (ajustada por la sensibilidad: friolento −3 °C, caluroso +3 °C):
   - menos de 15 °C → nivel de abrigo ≥ 2 y capa obligatoria
   - entre 15 y 22 °C → cualquier nivel, capa ligera opcional
   - más de 22 °C → nivel de abrigo 1, sin capa
3. **Lluvia** (probabilidad ≥ 50 %): el calzado y la capa deben ser `apta_lluvia`. Si el evento es al aire libre, se prioriza todavía más.
4. **Temporada** compatible con la fecha actual, o `TODO_EL_AÑO`.
5. **Ocasión** compatible con el código de vestimenta del evento más importante del día (FORMAL > SMART > CASUAL > DEPORTE).
6. **Reglas de descarte** del perfil (p. ej. *estampado animal*).

### 2) Puntuación: ordena las combinaciones válidas

```
puntuación = 0.30·armonía_color + 0.25·ajuste_clima + 0.20·ajuste_evento
           + 0.15·preferencias(colores/estilos/aprendido) + 0.10·rotación(menos usadas)
```

- *Armonía de color*: neutros con cualquier color; máximo un color fuerte por outfit; colores favoritos suman.
- *Aprendido*: si el usuario suele sustituir una categoría o color, su peso baja; si lo elige seguido, sube.
- Se muestran las **3 mejores** combinaciones en el carrusel, cuidando que no repitan la misma prenda superior.

### 3) Explicación

Cada outfit guarda una `razon` que se muestra en `txtRazonOutfit`. Por ejemplo: *"Evento formal → sastrería y colores sobrios. 21 °C → capa ligera. Se descartó la sudadera gris por formalidad baja."*

### 4) Sustituir una pieza

Se vuelven a aplicar los filtros **solo para el rol elegido**, con las otras piezas fijas y el criterio del chip (más fresco = nivel de abrigo menor, etc.). Al confirmar, se crea un registro en `cambio_outfit`, el outfit pasa a `origen = MODIFICADO`, su `version` aumenta y se actualizan los contadores de aprendizaje.

---

## 11. Cuando cambian los datos externos

| Evento | Detección | Efecto en el sistema | UI |
|--------|-----------|----------------------|----|
| El clima cambia | Una nueva consulta difiere de `clima_cache` (cambia el rango de temperatura o la lluvia cruza el 50 %) | Los outfits `PROPUESTO`/`ELEGIDO` del día se reevalúan con los filtros duros. Si alguno ya no cumple, pasa a `DESACTUALIZADO` y se registra `CLIMA_CAMBIO` | Banner `layoutAvisoCambio` + botón *Actualizar* |
| Un evento cambia de hora o se cancela | La sincronización compara `id_remoto` y `actualizado` | El evento queda `MODIFICADO`/`CANCELADO`, el outfit se reevalúa y se registra `AGENDA_CAMBIO` | `txtCambioEvento` en la Agenda + banner en Inicio |
| Prenda nueva | Se inserta en `prenda` | Las propuestas del día se recalculan y el outfit elegido no se toca | El carrusel se actualiza |
| Prenda eliminada o no disponible | Cambia en `prenda` | Los outfits con esa prenda se marcan `DESACTUALIZADO`. El historial conserva la referencia | Aviso en el carrusel o historial |
| Sin datos externos | Error de Volley | Se usa el último dato guardado y se informa su antigüedad. Si no hay nada guardado, se generan outfits **solo con la temporada** y se avisa al usuario | `layoutAvisoSinConexion`, `txtClimaActualizado` |

---

## 12. Historial de cambios y aprendizaje de preferencias

- **Historial** (`cambio_outfit`): guarda **qué** cambió (rol y prenda antes/después), **cuándo**, **por qué** (criterio, clima o agenda) y **quién** lo hizo (usuario o sistema). En `activity_detalle_outfit` se muestra como una línea de tiempo con pastillas *antes → después*. En `item_historial_outfit` aparece un resumen (`txtNotaCambio`). Así se distingue un outfit *Generado 100 % por IA* de uno *Modificado por ti*, y uno *Actual* de uno *Pasado* o *Descartado*.
- **Aprendizaje** (`preferencia` con tipo `APRENDIDO`):
  - Sustituir una prenda de la categoría o color X → `contador++` y `peso -= 0.1` para X.
  - Elegir o marcar como favorito → `peso += 0.1` para los colores y estilos del outfit.
  - Descartar un outfit → baja el peso de la combinación (pares de prendas).
  - Se muestra en *Aprendido de tus decisiones* (Perfil) y se puede reiniciar o desactivar.

---

## 13. Identificación de usuarios

- **Registro y login locales** en SQLite (`usuario`): la contraseña se guarda como **hash SHA-256 con sal**, nunca en texto plano.
- **Sesión** en `SharedPreferences` (`usuario_id`). El Splash decide si ir a Login o a Inicio. *Cerrar sesión* borra la sesión.
- **A cada cuenta se asocian:** prendas, outfits, cambios, eventos, preferencias y ciudad. Todas las consultas filtran por `usuario_id`.

---

## 14. Arquitectura y paquetes sugeridos

Misma organización que los proyectos del curso (`Examen_ControlGastos`):

```
com.example.armariointeligente
├── activities/     SplashActivity, LoginActivity, RegistroActivity, MainActivity, GuardarropaActivity,
│                   AgregarPrendaActivity, DetallePrendaActivity, HistorialActivity, DetalleOutfitActivity,
│                   PerfilActivity, EditarPreferenciasActivity, AgendaActivity
├── adapters/       OutfitCarruselAdapter, PrendaAdapter, AlternativaAdapter, CombinacionAdapter,
│                   HistorialAdapter, CambioAdapter, EventoAdapter
├── fragments/      FiltrosBottomSheet, CambiarPrendaBottomSheet, EventoDialog
├── database/       DBHelper (SQLiteOpenHelper), UsuarioDao, PrendaDao, OutfitDao, CambioDao,
│                   EventoDao, ClimaDao, PreferenciaDao
├── models/         Usuario, Prenda, Outfit, PiezaOutfit, CambioOutfit, Evento, Clima, Preferencia
├── network/        VolleySingleton, ClimaApi, CalendarioApi, FondoApi (parseo JSON + errores)
├── repository/     PrendaRepository, OutfitRepository, ContextoRepository (SQLite + Volley, cache-first)
├── logic/          GeneradorOutfits (filtros + puntuación + razón), MotorAprendizaje
└── utils/          SessionManager, HashUtil, FechaUtils, ImagenUtils, NetworkUtils
```

**Flujo de datos:** `Activity` → `Repository` → (`Volley` → JSON → modelo → `DAO` insert) → `DAO` query → `Activity` (UI). La UI nunca llama a Volley directamente.

---

## 15. Cómo cubre el proyecto la rúbrica

| Criterio | Evidencia en el proyecto |
|----------|--------------------------|
| UI/UX (25) | 12 pantallas con estilos compartidos, barra inferior, jerarquía visual (títulos, pastillas, tarjetas), **estados de carga, vacío y error** (`layout_estado`, `progressLogin`, `layoutProcesando`), avisos de red y de cambios, `ScrollView` en todas las pantallas para pantallas pequeñas o rotación |
| SQLite (25) | 8 tablas con PK/FK y CRUD de prendas, outfits, eventos y preferencias, encapsulado en DAOs |
| Volley (25) | Clima (GET), calendario mock (GET/POST/PUT/DELETE), remoción de fondo (POST), con parseo JSON y manejo de `NoConnectionError`, `TimeoutError`, `ServerError` y JSON inválido (evidencias en [docs/EVIDENCIAS_API.md](docs/EVIDENCIAS_API.md)) |
| Integración (25) | Cache-first: Volley → SQLite → UI. El historial conserva el contexto remoto con el que se generó cada outfit. Reevaluación cuando cambian los datos externos |

---

## 16. Próximos pasos

- [x] Agregar Volley y los permisos (`INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`) al Manifest.
- [x] Crear las Activities de la sección 6 (vacías) y registrarlas en `AndroidManifest.xml`.
- [x] Lógica de `SplashActivity` y pasarle el `intent-filter` LAUNCHER.
- [x] `DBHelper` + DAOs + modelos (sección 8).
- [x] `VolleySingleton` + `ClimaApi` (OpenWeatherMap) + API mock de eventos.
- [x] Captura de foto (`ActivityResultContracts.TakePicture` / `GetContent`) y remoción de fondo.
- [x] Adapters de los RecyclerView (los `tools:listitem` ya indican qué item usa cada lista).
- [x] `GeneradorOutfits` (filtros, puntuación y razón) y `MotorAprendizaje`.
- [x] Navegación inferior: `setSelected(true)` en la pestaña activa y `Intent` entre pantallas.
- [x] Bottom sheets (`BottomSheetDialog` con los layouts `bottom_sheet_*`) y el diálogo de evento.
- [x] Probar sin conexión, con timeout y con JSON inválido, y documentar la evidencia.
- [ ] Opcional: fuente *Plus Jakarta Sans* y layouts `layout-land` para tablet.

---

## 17. Referencia de IDs por layout

| Layout | IDs principales |
|--------|-----------------|
| `activity_splash` | `imgLogoSplash`, `progressSplash`, `txtEstadoSplash` |
| `activity_login` | `etCorreo`, `etContrasena`, `txtErrorLogin`, `btnIniciarSesion`, `progressLogin`, `txtIrRegistro` |
| `activity_registro` | `btnAtras`, `etNombre`, `etCorreo`, `etContrasena`, `etConfirmarContrasena`, `etCiudad`, `rgSensibilidad` (`rbFriolento`, `rbNormal`, `rbCaluroso`), `txtErrorRegistro`, `btnCrearCuenta`, `txtIrLogin` |
| `activity_main` | `main`, `imgAvatar`, `txtSaludo`, `txtEstadoSync`, `txtClima`, `layoutAvisoCambio`, `txtAvisoCambio`, `btnActualizarOutfit`, `layoutAvisoSinConexion`, `txtAvisoSinConexion`, `btnReintentarConexion`, `cardAgenda`, `txtEventoTitulo`, `txtEventoDetalle`, `txtEventoCodigo`, `cardClima`, `imgClima`, `txtClimaResumen`, `txtClimaDetalle`, `txtImpactoClima`, `txtClimaActualizado`, `txtCantidadOutfits`, `rvOutfits`, `estadoOutfits`, `layoutIndicadores`, `btnRegenerar`, `btnElegirOutfit`, `btnPersonalizar` + nav |
| `activity_guardarropa` | `txtTotalPrendas`, `etBuscar`, `btnFiltros`, `chipGroupCategorias` (`chipTodas`, `chipSuperiores`, `chipInferiores`, `chipAbrigos`, `chipCalzado`, `chipAccesorios`, `chipFavoritas`), `rvPrendas`, `estadoGuardarropa` + header + nav |
| `activity_agregar_prenda` | `btnAtras`, `btnAyuda`, `imgPaso1-3`, `txtEstadoPaso1-3`, `progressPasos`, `txtPrecisionIa`, `imgPrendaProcesada`, `imgOriginal`, `layoutResultadoFondo`, `txtEstadoFondo`, `btnAjustarFondo`, `layoutProcesando`, `btnTomarFoto`, `btnGaleria`, `etNombrePrenda`, `etMarca`, `etMaterial`, `chipGroupCategoria`, `txtColorDetectado`, `colorMarfil/Beige/Salvia/Gris/Negro/Otro`, `chipGroupTemporada`, `rgNivelAbrigo`, `switchLluvia`, `chipGroupOcasion`, `btnAgregarTag`, `chipGroupTags`, `btnGuardarPrenda` |
| `activity_detalle_prenda` | `btnAtras`, `btnFavorito`, `btnMasOpciones`, `imgPrenda`, `txtTemperaturaIdeal`, `txtVersatilidad`, `txtMarca`, `txtEstadoPrenda`, `txtNombrePrenda`, `txtOutfitsMes`, `txtUltimoUso`, `txtCombinables`, `txtTipo`, `viewColor`, `txtColor`, `txtTemporada`, `txtNivelAbrigo`, `txtMaterial`, `txtOcasion`, `txtFechaRegistro`, `btnVerTodas`, `rvCombinaciones`, `btnEliminarPrenda`, `btnEditar`, `btnCrearOutfit` |
| `activity_historial` | `chipGroupHistorial` (`chipRecientes`, `chipFavoritos`, `chipModificados`, `chipGeneradosIa`, `chipDescartados`), `btnSeleccionarMes`, `txtTotalHistorial`, `rvHistorial`, `estadoHistorial` + header + nav |
| `activity_detalle_outfit` | `btnAtras`, `btnFavorito`, `txtOrigenOutfit`, `txtVersionOutfit`, `txtNombreOutfit`, `txtFechaOutfit`, `piezaSuperior/Capa/Inferior/Calzado`, `txtContextoClima`, `txtContextoEvento`, `txtRazonOutfit`, `txtTotalCambios`, `rvCambios`, `btnEliminarOutfit`, `btnRepetirOutfit` |
| `activity_perfil` | `btnAjustes`, `imgAvatarPerfil`, `txtNombreUsuario`, `txtCorreoUsuario`, `txtCiudadUsuario`, `txtStatPrendas`, `txtStatOutfits`, `txtStatRotacion`, `btnEditarPreferencias`, `layoutColoresFavoritos`, `chipGroupEstilosPerfil`, `chipGroupEvitarPerfil`, `txtAprendizaje1-3`, `btnReiniciarAprendizaje`, `txtEstadoCalendario`, `btnCalendario`, `txtEstadoClima`, `btnClima`, `btnSincronizarAhora`, `txtUltimaSincronizacion`, `btnCerrarSesion` + nav |
| `activity_editar_preferencias` | `btnAtras`, `etNombre`, `etCiudad`, `rgSensibilidad`, `chipGroupColores`, `chipGroupEstilos`, `chipGroupEvitar`, `switchUsarClima`, `switchUsarAgenda`, `switchAprender`, `switchAvisos`, `btnGuardarPreferencias` |
| `activity_agenda` | `btnAtras`, `btnSincronizarAgenda`, `btnDiaAnterior`, `txtDiaSeleccionado`, `btnDiaSiguiente`, `txtOrigenAgenda`, `rvEventos`, `estadoAgenda`, `fabNuevoEvento` |
| `bottom_sheet_filtros` | `btnCerrarFiltros`, `btnRestablecer`, `chipGroupFiltroCategoria`, `rgFiltroTemporada`, `txtClimaActualFiltro`, `rgFiltroTemperatura`, `chipGroupFiltroOcasion`, `colorBlanco/Negro/Marino/Beige/Salvia/Gris`, `chipGroupFiltroUso`, `btnLimpiarFiltros`, `btnAplicarFiltros` |
| `bottom_sheet_cambiar_prenda` | `txtTituloCambio`, `txtCantidadAlternativas`, `btnCerrarCambio`, `txtPiezasConservadas`, `chipGroupCriterio`, `rvAlternativas`, `txtSinAlternativas`, `btnConservarCambio`, `btnCancelarCambio` |
| `dialog_evento` | `txtTituloDialogo`, `etTituloEvento`, `etHoraInicio`, `etHoraFin`, `etUbicacionEvento`, `chipGroupCodigo`, `switchAireLibre`, `btnCancelarEvento`, `btnGuardarEvento`, `btnEliminarEvento` |
| `item_outfit_carrusel` | `txtNumeroLook`, `txtNombreOutfit`, `btnFavoritoOutfit`, `txtMatch`, `piezaSuperior/Capa/Inferior/Calzado`, `txtRazonOutfit`, `txtCantidadPrendas`, `txtUsoSugerido` |
| `item_pieza_outfit` | `imgPieza`, `txtCategoriaPieza`, `btnCambiarPieza`, `txtNombrePieza`, `txtDetallePieza` |
| `item_prenda` | `imgPrenda`, `txtCategoriaPrenda`, `btnFavoritoPrenda`, `txtEstadoPrenda`, `txtNombrePrenda`, `txtDetallePrenda`, `txtUsosPrenda`, `txtTemporadaPrenda` |
| `item_prenda_alternativa` | `txtBeneficio`, `imgSeleccionada`, `imgAlternativa`, `txtEtiquetaAlternativa`, `txtNombreAlternativa`, `txtDetalleAlternativa` |
| `item_combinacion` | `imgCombinacion`, `txtCategoriaCombinacion`, `txtNombreCombinacion`, `txtMatchCombinacion` |
| `item_historial_outfit` | `nodoTiempo`, `cardHistorial`, `txtEstadoOutfit`, `txtClimaOutfit`, `layoutMiniaturas`, `imgMiniatura1-4`, `txtNombreOutfit`, `txtFechaOutfit`, `txtEventoOutfit`, `txtNotaCambio`, `btnFavoritoHistorial`, `btnRepetirLook` |
| `item_cambio_historial` | `nodoCambio`, `txtTipoCambio`, `txtFechaCambio`, `txtDescripcionCambio`, `layoutAntesDespues`, `txtAntes`, `txtDespues` |
| `item_evento` | `txtHoraInicio`, `txtHoraFin`, `barraCodigo`, `txtTituloEvento`, `txtUbicacionEvento`, `txtCodigoEvento`, `txtOrigenEvento`, `txtCambioEvento` |
| `layout_bottom_nav` | `bottomNav`, `navInicio`, `navGuardarropa`, `navAgregar`, `navHistorial`, `navPerfil` |
| `layout_header` | `header`, `imgAvatarHeader`, `txtTituloHeader`, `txtClimaHeader` |
| `layout_estado` | `layoutEstado` (o el id del `<include>`), `progressEstado`, `imgEstado`, `txtEstadoTitulo`, `txtEstadoMensaje`, `btnEstadoAccion` |

---

## 18. Notas de la entrega en papel (examen conceptual)

El documento `armario_inteligente.md` describe también una **presentación conceptual en papel bond** (con plumones) que acompaña al proyecto:

- Escribir los **nombres completos de todos los integrantes en la esquina superior izquierda**. Si hay una mujer en el equipo, su nombre va **completamente en MAYÚSCULAS**.
- El papel debe ser ordenado, limpio y legible, y no basta con dibujar pantallas sueltas: tiene que **explicar visualmente el flujo completo**.
- Una persona ajena al equipo debe poder entender, solo con el papel: quién usa el sistema, cómo se identifica, cómo registra prendas, cómo se elimina el fondo, cómo se clasifican y guardan las prendas, cómo consulta su guardarropa, cómo se genera un outfit, cómo cambia una pieza, cómo intervienen el clima y el calendario, cómo se guardan los outfits y cómo se registran los cambios a lo largo del tiempo.
- Las secciones 7, 8, 10, 11 y 12 de este documento sirven como guion para esa lámina (navegación, datos, lógica, cambios externos e historial).
