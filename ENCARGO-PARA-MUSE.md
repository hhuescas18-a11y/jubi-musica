# Encargo para Muse · Jubi Música (Fase 1)

Hola, Muse. Claude es el arquitecto de esta app y ya escribió todo el código.
Tu trabajo es solo subirlo a GitHub, armar el instalable y reportar. No cambies código.
Si algo falla, copia el error COMPLETO y entrégaselo a Horacio para que se lo pase a Claude.

## Paso 1. Repositorio
1. En la cuenta de GitHub de Horacio, crear un repositorio NUEVO y PRIVADO llamado `jubi-musica`.
2. Subir TODO el contenido de la carpeta `JubiMusica` tal cual (incluida la carpeta oculta
   `.github/workflows/armar-apk.yml`; sin ella no se arma nada). Rama: `main`.

## Paso 2. Secretos (la llave de firma)
Horacio te dará el archivo `llave-jubi-musica.zip`. Con sus datos, en el repositorio:
Settings → Secrets and variables → Actions → New repository secret. Crear exactamente:
- `JUBI_KEYSTORE_BASE64` → el contenido completo de `jubi-musica.jks.base64.txt` (una sola línea larga)
- `JUBI_KEYSTORE_PASSWORD` → la «Contrasena del almacen» de `datos-llave.txt`
- `JUBI_KEY_ALIAS` → `jubi`
- `JUBI_KEY_PASSWORD` → la «Contrasena de la llave» de `datos-llave.txt`
Nunca subas la llave ni las contraseñas como archivos al repositorio.

## Paso 3. Armar
Pestaña Actions → «Armar Jubi Música» → Run workflow → main.
Esperar a que termine (palomita verde). Debe aparecer en Releases el archivo `JubiMusica-v1.apk`
(si dice «prueba» en el nombre, los secretos no quedaron bien: revisa el Paso 2).

## Paso 4. Reporte para Horacio
- Si salió verde: el enlace a la sección Releases.
- Si salió rojo: abre el paso que falló y copia todo el texto del error, desde la primera
  línea que diga «e:» o «error» hasta el final. Ese texto es para Claude.

## Paso 5. Prueba en el Samsung (con Horacio)
1. Instalar el APK. Abrir: Jubi saluda, pide nombre y carpeta.
2. Crear la carpeta «Jubi Música» dentro de «Music» y elegirla.
3. Agregar 3 canciones con el botón y 1 con «Compartir» desde Mis archivos.
4. Revisar: ¿suena con la pantalla apagada? ¿aparecen controles en la pantalla de bloqueo?
   ¿apareció la letra y avanza sola? ¿al tocar un renglón brinca la canción?
5. Crear una carpeta con color, dibujo y foto. Agregar canciones. Cerrar y abrir la app.
6. Anotar todo lo que no funcione o no guste, con captura de pantalla. Eso va para Claude.
