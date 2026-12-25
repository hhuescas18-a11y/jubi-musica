# Jubi Música

Rocola personal de Horacio Huescas (Vida y Retiro con H) para Android.
Sin publicidad, sin suscripciones, todo guardado en el celular.

## Qué trae (v1.0 Fase 1 + v1.1 Tanda 1)
- Reproductor de MP3, M4A, FLAC, OGG, WAV y videos MP4, con la pantalla apagada,
  controles en la pantalla de bloqueo, audífonos Bluetooth y temporizador para dormir.
- Agregar canciones con el botón «Agregar canciones» o desde cualquier app con
  «Compartir → Jubi Música» (también «Abrir con»).
- Carpetas personalizables: nombre, 12 colores, 24 dibujos, foto propia, orden.
  Carpetas automáticas: Todas, Favoritas, Las que más escucho, Recién agregadas, Videos.
- Letra sincronizada tipo Spotify (LRCLIB): avanza sola, la línea actual en dorado,
  tocar un renglón lleva la canción a ese punto. Se guarda en el celular para siempre.
- «Toca al ritmo»: pegar una letra y sincronizarla tocando un botón gigante.
- Corrección de letra desfasada (medio segundo más temprano o más tarde).
- Letra grande ajustable (toda la app y, aparte, la letra de las canciones).
- Modo sin datos: la app no usa internet para nada.
- La música vive en una carpeta elegida por el usuario; si se borra la app o se cambia
  de celular, se elige la misma carpeta y todo regresa (canciones, letras y carpetas).

## Novedades v1.1 (Tanda 1: reproductor a tu medida)
Pantalla completa real, controles que se esconden solos (1–10 s o nunca) con flechita,
letra debajo / encima / izquierda / derecha / sola, pantalla dividida 40-50-60 %,
botón para girar, video completo o llenar pantalla, doble toque ±10 s, tamaño de controles,
botones premium con vibración configurable, barra de avance nueva, Novedades.

## Ramas
- `main`: versión oficial (Releases v1.N).
- `tanda-*`: versiones de prueba (Releases marcadas como «Pre-release») para revisar antes de aprobar.

## Cómo se arma el instalable (APK)
GitHub lo arma solo y gratis (archivo `.github/workflows/armar-apk.yml`):
1. Subir esta carpeta completa a un repositorio privado de GitHub (rama `main`).
2. En el repositorio: Settings → Secrets and variables → Actions → New repository secret.
   Crear estos 4 secretos con los datos del archivo de la llave (se entrega aparte):
   - `JUBI_KEYSTORE_BASE64` → todo el contenido de `jubi-musica.jks.base64.txt`
   - `JUBI_KEYSTORE_PASSWORD` → contraseña del almacén
   - `JUBI_KEY_ALIAS` → `jubi`
   - `JUBI_KEY_PASSWORD` → contraseña de la llave
3. Pestaña Actions → «Armar Jubi Música» → Run workflow (o subir cualquier cambio).
4. Al terminar (unos 6 a 10 minutos), el APK aparece en la sección «Releases».

## Instalar en el celular
Abrir la sección Releases desde el celular, descargar `JubiMusica-vN.apk`, abrirlo y
permitir «Instalar apps desconocidas» para el navegador o Mis archivos.
Si el Samsung muestra «Bloqueador automático», hay que apagarlo un momento para instalar.
Las actualizaciones se instalan encima sin perder la música (siempre con la misma llave).

## Estructura de la música en el celular
    <carpeta elegida>/
      canciones/<Artista - Título>/original.mp3 · letra.lrc · portada.jpg · info.json
      portadas-carpetas/<id>.jpg
      biblioteca.json

## Tecnología
Kotlin + Jetpack Compose · Media3 (ExoPlayer + MediaSession) · Coil · almacenamiento
con Storage Access Framework · letras: lrclib.net. Sin servidores, sin cuentas, sin anuncios.

## Fases siguientes
- Fase 2: modo karaoke (quitar la voz con inteligencia artificial dentro del teléfono),
  cambio de tono, repetir un pedazo (A-B), grabarse cantando.
- Fase 3: subtítulos y traducción al español sin internet para canciones en inglés.
- Fase 4: modo fiesta, widget, Android Auto, respaldo con un botón.

---
Todos los derechos reservados © 2026 Horacio Huescas García. Ver [LICENCIA.md](LICENCIA.md).
