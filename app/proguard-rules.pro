# ── Jubi Música: reglas de protección del código ──
# Todo el código propio se renombra y se mete en un solo paquete sin nombres (más difícil de copiar o leer).
-repackageclasses ''
-allowaccessmodification
# Se quitan los nombres de archivo y números de línea del código fuente
-renamesourcefileattribute x
-keepattributes !SourceFile,!LineNumberTable

# Los registros de depuración no viajan en la versión oficial
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Media3, ML Kit, Compose y Coil traen sus propias reglas. Por si acaso:
-keep class androidx.media3.decoder.** { *; }
-keep class androidx.media3.exoplayer.audio.** { *; }
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**

# El motor de IA del karaoke llama a sus clases desde código nativo: no se renombran
-keep class ai.onnxruntime.** { *; }

# «Mandar a…»: Google busca esta clase por su nombre (está en el manifiesto)
-keep class com.vidayretiroconh.jubimusica.playback.OpcionesCast { *; }
