# ArmarIA · Armario Inteligente

Aplicación Android (**Java + XML**) que digitaliza el guardarropa del usuario: las prendas se registran con una foto (se elimina el fondo) y se clasifican. A partir de ese catálogo, el **clima** y la **agenda** del día, la app genera outfits en un carrusel, permite **cambiar una sola prenda** y guarda el **historial de cambios**. Usa **SQLite** como almacenamiento local y **Volley** para las APIs externas.

**Estado:** interfaz completa en XML, base común y módulo de cuenta, perfil e historial funcionando. `OutfitDao`, `ClimaDao` y `EventoDao` listos. Pendientes: guardarropa (`PrendaDao` y sus pantallas), conexión con las APIs (`ContextoRepository`), agenda, e Inicio con el carrusel de outfits.

Todo el contexto (requisitos, stack, pantallas, modelo de datos, APIs, lógica de recomendación y próximos pasos) está en **[CONTEXTO_PROYECTO.md](CONTEXTO_PROYECTO.md)**.

## Abrir el proyecto

1. Abrir esta carpeta con Android Studio.
2. JDK 21 para Gradle, `minSdk 24`, `targetSdk 36`.
3. Agregar las llaves de las APIs en `local.properties` (no se sube a git; pedirlas al equipo):
   ```
   OWM_API_KEY=...
   MOCKAPI_KEY=...
   ```
4. `./gradlew assembleDebug`
