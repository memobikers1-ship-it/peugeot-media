# RoadMusic Comercial — plan de primera implementación

## Decisiones aprobadas
- Mantener la aplicación On The Road Media / Peugeot Media actual sin modificaciones.
- Desarrollar RoadMusic Comercial en la rama independiente `roadmusic-commercial`.
- Usar una biblioteca local nueva, sin migrar favoritos, playlists ni historial.
- Primera edición orientada a reproducción de archivos locales, radios con autorización verificable y Android Auto.

## Auditoría inicial del repositorio
- Rama base: `main`; rama comercial creada desde el commit actual de `main`.
- Módulo Android existente: `:app`.
- Identificador actual: `cl.peugeotmedia`; nombre visible actual: `On The Road Media`.
- El módulo usa Media3 ExoPlayer y Media3 Session, una base útil para el servicio multimedia y Android Auto.
- La compilación actual incluye Spotify App Remote SDK y NewPipeExtractor.
- El workflow actual de APK descarga el AAR de Spotify y publica versiones desde `main`; no debe usarse sin adaptar para la edición comercial.
- El manifiesto actual contiene permisos/consultas y un callback asociado a la app anterior que requieren revisión.
- El directorio de radios actual contiene emisoras y algunas URLs directas; la presencia de una URL pública no demuestra autorización para retransmitir o explotar comercialmente la señal.
- El repositorio no declara una licencia de software. La titularidad del código y las licencias de dependencias deben verificarse antes de distribuir comercialmente.

## Alcance de la primera versión (V1)
1. Reproductor de archivos de audio locales detectados desde MediaStore.
2. Biblioteca nueva y local: canciones, artistas, álbumes, favoritos, playlists e historial de reproducción.
3. Búsqueda y navegación por biblioteca.
4. Directorio de radios limitado a emisoras y streams cuya inclusión y uso estén autorizados o confirmados.
5. Reproducción en segundo plano mediante Media3 y controles de notificación.
6. Integración Android Auto mediante MediaLibraryService/MediaSession, con navegación y controles apropiados para conducción.
7. Interfaz minimalista oscura con acentos violetas; sin acentos amarillos.
8. Sin cuenta obligatoria ni backend para la biblioteca básica.

## Exclusiones explícitas de V1
- No Spotify SDK, Spotify App Remote ni dependencia de la cuenta Spotify.
- No extracción ni reproducción de audio desde YouTube mediante NewPipeExtractor.
- No importar datos de la aplicación estable.
- No cobrar por funciones Premium hasta que estén implementadas y probadas.
- No asumir que un stream es comercialmente reutilizable por ser accesible desde internet.

## Separación técnica requerida antes de generar APK comercial
- Definir un applicationId exclusivo para RoadMusic Comercial y un nombre/branding independiente.
- Desacoplar del código comercial las referencias a Spotify, Audius y NewPipe; retirar sus dependencias solo después de resolver todas las referencias de compilación.
- Revisar permisos, intent-filters, callback, queries y declaraciones del servicio multimedia del manifiesto.
- Implementar la biblioteca local con MediaStore y persistencia local nueva (Room recomendado para datos estructurados).
- Crear un workflow dedicado a la rama comercial que no publique ni escriba en `main`, y que no use secretos de firma compartidos sin validación.
- Probar compilación debug y release, reproducción local, notificación, cambios de audio, navegación Android Auto y comportamiento sin conexión.

## Criterios de aceptación V1
- Se instala junto a la app estable sin reemplazarla.
- Primer inicio muestra biblioteca vacía y solicita solo permisos necesarios.
- Escanea archivos locales y presenta metadatos disponibles.
- Favoritos, playlists e historial persisten localmente y parten vacíos.
- El servicio continúa reproduciendo en segundo plano y Android Auto expone una interfaz de medios válida.
- Solo se muestran radios cuyo uso esté autorizado y cuya URL haya sido probada.
- La compilación comercial no contiene referencias ni dependencias de Spotify o NewPipe.

## Estado
- Rama `roadmusic-commercial` creada desde `main`.
- Este documento registra alcance y auditoría inicial.
- No se han modificado archivos de la aplicación estable ni se ha generado todavía un APK comercial.
