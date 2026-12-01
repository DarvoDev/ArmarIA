# ArmarIA · Armario Inteligente

Aplicación Android (**Java + XML**) que digitaliza el guardarropa del usuario: las prendas se registran con una foto (se elimina el fondo) y se clasifican. A partir de ese catálogo, el **clima** y la **agenda** del día, la app genera outfits en un carrusel, permite **cambiar una sola prenda** y guarda el **historial de cambios**. Usa **SQLite** como almacenamiento local y **Volley** para las APIs externas.

**Estado:** interfaz completa en XML (26 layouts) y 12 Activities creadas sin lógica (solo `setContentView`). La lógica en Java está pendiente.

Todo el contexto (requisitos, stack, pantallas, modelo de datos, APIs, lógica de recomendación y próximos pasos) está en **[CONTEXTO_PROYECTO.md](CONTEXTO_PROYECTO.md)**.

## Abrir el proyecto

1. Abrir esta carpeta con Android Studio.
2. JDK 21 para Gradle, `minSdk 24`, `targetSdk 36`.
3. `./gradlew assembleDebug`
