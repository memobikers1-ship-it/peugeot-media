# RoadMusic Comercial — primera alpha reproducible

Proyecto Android independiente en `roadmusic-commercial/`. No modifica la app estable ni la rama `main`.

## Decisiones de producto
- Biblioteca local de archivos musicales del teléfono.
- Radios autorizadas como módulo de la primera versión (integración de fuentes pendiente).
- Sin cuenta obligatoria; biblioteca guardada localmente.
- Identificador de aplicación: `cl.roadmusic`.

## Implementado en esta alpha
- Reproductor local basado en AndroidX Media3 / ExoPlayer.
- Selector del sistema Android para agregar uno o varios archivos de audio.
- Persistencia local de la cola mediante permisos URI persistentes cuando el proveedor los permite.
- Controles reproducir/pausar, anterior/siguiente y selección de pista desde la biblioteca.
- Interfaz oscura con acento violeta.
- Motor experimental RoadMusic DJ con voz TTS y controles de prueba.

## Próximos pasos
1. Validar formatos y permisos de biblioteca en dispositivos reales.
2. Incorporar MediaLibraryService / MediaSession para controles de notificación, pantalla bloqueada y Android Auto.
3. Añadir catálogo de radios autorizadas con URLs verificadas y metadatos.
4. Pulir mini-reproductor, búsqueda, favoritos y playlists persistentes.
5. Integrar DJ en los límites reales entre pistas, usando contexto real de reproducción.

## Limitaciones conocidas
Esta alpha reproduce archivos seleccionados por el usuario. Todavía no implementa escaneo automático de todo el almacenamiento, radios en streaming ni integración certificada de Android Auto. La locución DJ es una prueba independiente y aún no está conectada al flujo real de reproducción.

## Compilación
Android Gradle Plugin 8.7.3, Kotlin 2.0.21, SDK 35 y JDK 17.
