package com.vidayretiroconh.jubimusica

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.Player
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.LineaLetra
import com.vidayretiroconh.jubimusica.data.SeparadorVoz
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.playback.Sonido
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Autoprueba para el celular virtual de GitHub (solo existe en el armado de prueba, nunca en la app que instalas).
 * Prueba de verdad, con la versión final revuelta (R8): el modelo de IA del karaoke, el reproductor con 4 canales
 * y las barras de voz y música. Escribe los resultados en el registro con la etiqueta JUBI_AUTOPRUEBA.
 */
object AutoPrueba {
    private const val TAG = "JUBI_AUTOPRUEBA"
    private fun log(t: String) = Log.w(TAG, t)

    suspend fun correr(ctx: Context, vm: AppViewModel) {
        log("INICIO")
        var errores = 0
        // 1) una «canción» de 25 s: voz (tono que canta) al centro + música (bajo y golpes) a los lados
        val wav = File(ctx.cacheDir, "autoprueba.wav")
        withContext(Dispatchers.IO) { escribirCancion(wav, 25) }
        val c = Cancion("autoprueba", "prueba", "", Uri.fromFile(wav).toString(), "autoprueba.wav", "Canción de prueba", "Jubi", duracionMs = 25_000)

        // 2) separar con la IA
        val t0 = SystemClock.elapsedRealtime()
        var ultimo = ""
        // primero la calidad normal (una pasada) y luego la máxima (dos pasadas), para medir cuánto tarda cada una
        val error1 = SeparadorVoz.preparar(ctx, c.mediaUri, c.id, doble = false) { etapa, f -> val e = "$etapa ${(f * 100).toInt()}%"; if (e != ultimo && (f * 100).toInt() % 20 == 0) { ultimo = e; log("avance $e") } }
        val seg = (SystemClock.elapsedRealtime() - t0) / 1000.0
        log("karaoke normal (1 pasada): %.1f s para 25 s de canción · error=%s".format(seg, error1))
        // (la calidad máxima es la misma tubería dos veces; en el celular virtual tarda demasiado para medirla aquí)
        val error = error1
        if (error != null) { errores++; log("ERROR karaoke: $error") }
        else {
            val f = SeparadorVoz.archivo(ctx, c.id)
            val (voz, mus) = withContext(Dispatchers.IO) { energias(f) }
            log("OK karaoke en %.1f s · archivo %d KB · energía voz %.4f · música %.4f".format(seg, f.length() / 1024, voz, mus))
            if (voz <= 0.0 && mus <= 0.0) { errores++; log("ERROR karaoke: salió en silencio") }
        }

        // 3) reproducir la versión karaoke (4 canales) y mover las barras: como canción y como video
        if (error == null) {
            for (comoVideo in listOf(false, true)) {
                val cc = c.copy(esVideo = comoVideo)
                val nombre = if (comoVideo) "video" else "canción"
                val p = Reproductor.obtener(ctx)
                p.volume = 0f
                Reproductor.tocar(ctx, listOf(cc), 0)
                esperar { p.playbackState == Player.STATE_READY }
                Reproductor.cambiarKaraoke(ctx, 0, cc, SeparadorVoz.archivo(ctx, c.id))
                esperar { p.playbackState == Player.STATE_READY && p.isPlaying }
                delay(2000)
                val sonido = p.currentTracks.groups.filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected }
                    .joinToString { g -> (0 until g.length).filter { g.isTrackSelected(it) }.joinToString { "${g.getTrackFormat(it).channelCount}ch ${g.getTrackFormat(it).sampleMimeType}" } }
                log("[$nombre] reproductor: estado=${p.playbackState} sonando=${p.isPlaying} sonido elegido=$sonido canales al procesador=${Sonido.canalesEntrada} error=${p.playerError?.errorCodeName}")
                if (Sonido.canalesEntrada != 4 || p.playerError != null) { errores++; log("ERROR karaoke [$nombre]: no sonó la versión de 4 canales") }
                for ((v, m) in listOf(0f to 1f, 1f to 0f, 1.5f to 1.5f, .2f to 1f)) { Sonido.voz = v; Sonido.musica = m; delay(400) }
                log("[$nombre] barras movidas: sin errores=${p.playerError == null}")
                Reproductor.cambiarKaraoke(ctx, 0, cc, null)
                esperar { p.playbackState == Player.STATE_READY }
                delay(1200)
                log("[$nombre] regreso a la original: canales=${Sonido.canalesEntrada}")
                if (Sonido.canalesEntrada != 2) { errores++; log("ERROR karaoke [$nombre]: no regresó a la original") }
                p.stop(); p.clearMediaItems(); p.volume = 1f
            }
        }
        // 3b) afinador: con la voz separada, una letra atrasada se corrige sola
        if (error == null) runCatching {
            val env = com.vidayretiroconh.jubimusica.data.AfinadorLetra.envolvente(SeparadorVoz.archivo(ctx, c.id))
            val t0a = SystemClock.elapsedRealtime()
            val l = com.vidayretiroconh.jubimusica.data.Letra((0 until 6).map { com.vidayretiroconh.jubimusica.data.LineaLetra(1000L + it * 3333, "la la la la la") }, true)
            val af = if (env != null) com.vidayretiroconh.jubimusica.data.AfinadorLetra.afinar(l, env) else null
            log("afinador: env=${env?.size} cuadros · ${SystemClock.elapsedRealtime() - t0a} ms · líneas ${af?.lineas?.joinToString { it.tiempoMs.toString() }}")
        }.onFailure { errores++; log("ERROR afinador: $it") }
        SeparadorVoz.borrar(ctx, c.id)

        // 3b) ADN: se estudia de verdad, se guarda y se reconoce; un archivo de versión vieja NO cuenta como listo
        runCatching {
            val sd = com.vidayretiroconh.jubimusica.data.ServicioAdn
            val viejo = com.vidayretiroconh.jubimusica.data.AdnCancion.archivo(ctx, c.id)
            viejo.parentFile?.mkdirs()
            java.io.DataOutputStream(java.util.zip.GZIPOutputStream(viejo.outputStream())).use { it.writeInt(2) }
            if (sd.tiene(ctx, c.id)) { errores++; log("ERROR adn: un ADN de versión vieja contó como listo") }
            val t0d = SystemClock.elapsedRealtime()
            val adn = sd.basico(ctx, c)
            val ms = SystemClock.elapsedRealtime() - t0d
            val leido = sd.leer(ctx, c.id)
            log("adn: estudiado en $ms ms · golpes=${adn?.golpesT?.size} · listo=${sd.tiene(ctx, c.id)} · se lee=${leido != null}")
            if (adn == null || leido == null || !sd.tiene(ctx, c.id)) { errores++; log("ERROR adn: no se estudió o no se guardó") }
            viejo.delete()
        }.onFailure { errores++; log("ERROR adn: $it") }

        // 3c) huella de sonido: el mismo archivo debe reconocerse; uno distinto, no
        runCatching {
            val t0h = SystemClock.elapsedRealtime()
            val h1 = com.vidayretiroconh.jubimusica.data.Huella.calcular(ctx, Uri.fromFile(wav))
            val ms = SystemClock.elapsedRealtime() - t0h
            val otra = File(ctx.cacheDir, "autoprueba2.wav"); withContext(Dispatchers.IO) { escribirCancion(otra, 25, semilla = 99, tono = 330.0) }
            val h2 = com.vidayretiroconh.jubimusica.data.Huella.calcular(ctx, Uri.fromFile(otra))
            val igual = if (h1 != null) com.vidayretiroconh.jubimusica.data.Huella.comparar(h1, h1) else null
            val distinta = if (h1 != null && h2 != null) com.vidayretiroconh.jubimusica.data.Huella.comparar(h2, h1) else null
            log("huella: ${h1?.size} cuadros en $ms ms · misma=${igual?.parecido} · distinta=${distinta?.parecido}")
            if (h1 == null || igual == null) { errores++; log("ERROR huella: no reconoció el mismo archivo") }
            if (distinta != null) { errores++; log("ERROR huella: confundió dos canciones distintas") }
            otra.delete()
        }.onFailure { errores++; log("ERROR huella: $it") }

        // 3d) «Mandar a…»: el servidor entrega la canción por el Wi-Fi (con rangos) y la búsqueda no truena
        runCatching {
            val S = com.vidayretiroconh.jubimusica.playback.ServidorLocal
            val url = S.publicar("prueba.wav", com.vidayretiroconh.jubimusica.playback.ServidorLocal.Entrada("audio/wav", S.deUri(ctx, Uri.fromFile(wav).toString())))
            if (url == null) { log("tele: sin Wi-Fi en el celular virtual (se omite el servidor)") }
            else {
                val u = java.net.URL(url)
                val (codigo, bytes) = withContext(Dispatchers.IO) {
                    java.net.Socket(u.host, u.port).use { sk ->
                        sk.soTimeout = 5000
                        sk.getOutputStream().write("GET ${u.path} HTTP/1.1\r\nHost: x\r\nRange: bytes=100-1099\r\n\r\n".toByteArray())
                        val todo = sk.getInputStream().readBytes()
                        val txt = String(todo, Charsets.ISO_8859_1)
                        val cod = txt.substringAfter(' ').take(3).toIntOrNull() ?: 0
                        cod to (todo.size - (txt.indexOf("\r\n\r\n") + 4))
                    }
                }
                log("tele: servidor en ${u.host} respondió $codigo con $bytes bytes")
                if (codigo != 206 || bytes != 1000) { errores++; log("ERROR tele: el servidor no entregó bien el pedazo") }
            }
            S.apagar()
            val google = com.vidayretiroconh.jubimusica.playback.Transmision.googleDisponible(ctx)
            var teles = 0
            withContext(Dispatchers.IO) { com.vidayretiroconh.jubimusica.playback.Dlna.buscar(2000) { teles++ } }
            log("tele: servicios de Google=${google} · teles DLNA encontradas=$teles")
        }.onFailure { errores++; log("ERROR tele: $it") }

        // 3b) los efectos de la tarjeta gráfica: cada programa de luz debe compilar en un Android de verdad
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val S = com.vidayretiroconh.jubimusica.ui.components.Sombreadores
            for ((nombre, fuente) in S.TODOS) {
                runCatching { android.graphics.RuntimeShader(fuente) }
                    .onSuccess { log("efecto $nombre: compila OK") }
                    .onFailure { errores++; log("ERROR efecto $nombre no compila: ${it.message?.take(300)}") }
            }
        } else log("efectos: Android ${android.os.Build.VERSION.SDK_INT} (sin programas de luz; se usa el respaldo)")

        // 4) deja la app con canciones de ejemplo para que el «robot» de toques la recorra
        vm.demo(DEMO, CARPETAS, DEMO[0], LETRA, 20_000, sonando = false)
        // sin efectos de fondo: el celular virtual no tiene tarjeta gráfica y los dibuja lentísimo
        vm.cambiarAjustes { it.copy(nombre = "Ana", bienvenidaHecha = true, ultimaVersionVista = com.vidayretiroconh.jubimusica.ui.screens.Versiones.actual.numero, efecto = com.vidayretiroconh.jubimusica.data.Efecto.NINGUNO) }
        vm.pila.clear(); vm.pila += Pantalla.Inicio
        log(if (errores == 0) "FIN TODO BIEN" else "FIN CON $errores ERRORES")
    }

    private suspend fun esperar(maxMs: Long = 8000, cond: () -> Boolean) {
        val fin = SystemClock.elapsedRealtime() + maxMs
        while (!cond() && SystemClock.elapsedRealtime() < fin) delay(100)
    }

    private fun escribirCancion(f: File, seg: Int, semilla: Long = 5, tono: Double = 220.0) {
        val fs = 44100; val n = fs * seg
        val b = ByteBuffer.allocate(44 + n * 4).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 4).put("WAVE".toByteArray()).put("fmt ".toByteArray())
            .putInt(16).putShort(1).putShort(2).putInt(fs).putInt(fs * 4).putShort(4).putShort(16)
            .put("data".toByteArray()).putInt(n * 4)
        val rnd = java.util.Random(semilla)
        val melodia = if (semilla == 5L) listOf(0, 4, 7, 5, 9, 7, 4, 2) else listOf(0, 2, 3, 5, 7, 8, 10, 12, 3, 7)
        var fase = 0.0
        for (i in 0 until n) {
            val t = i / fs.toDouble()
            val nota = tono * Math.pow(2.0, (melodia[(t * 1.5).toInt() % melodia.size]) / 12.0) * (1 + .01 * sin(2 * PI * 5.5 * t))
            fase += 2 * PI * nota / fs
            val voz = .22 * (sin(fase) + .4 * sin(2 * fase) + .2 * sin(3 * fase)) * (if ((t * 1.5) % 1 < .85) 1.0 else .1)
            val bajo = .18 * sin(2 * PI * 55 * t)
            val golpe = if ((t * 2) % 1 < .04) .25 * (rnd.nextDouble() * 2 - 1) else 0.0
            val l = (voz + bajo + golpe).coerceIn(-1.0, 1.0); val r = (voz + bajo * .8 - golpe).coerceIn(-1.0, 1.0)
            b.putShort((l * 32000).toInt().toShort()).putShort((r * 32000).toInt().toShort())
        }
        f.writeBytes(b.array())
    }

    /** Energía promedio de la voz y de la música en el archivo de karaoke (4 canales). */
    private fun energias(f: File): Pair<Double, Double> {
        RandomAccessFile(f, "r").use { r ->
            val bytes = ByteArray((r.length() - 44).toInt().coerceAtMost(44100 * 8 * 10)); r.seek(44); r.readFully(bytes)
            val s = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            var v = 0.0; var m = 0.0; val cuadros = s.remaining() / 4
            for (i in 0 until cuadros) {
                val a = s.get(i * 4) / 32768.0; val b = s.get(i * 4 + 2) / 32768.0
                v += a * a; m += b * b
            }
            return sqrt(v / cuadros) to sqrt(m / cuadros)
        }
    }

    private fun cancion(id: String, t: String, ar: String, dur: Long, video: Boolean, ms: Long, veces: Int, fav: Boolean) =
        Cancion(id, t, "", "", "x.mp3", t, ar, duracionMs = dur, esVideo = video, vecesEscuchada = veces, msEscuchado = ms, favorita = fav)

    private val DEMO = listOf(
        cancion("1", "Te Metiste", "Ariel Camacho y Los Plebes Del Rancho", 217_000, true, 3_725_000, 14, true),
        cancion("2", "Sonne", "Rammstein", 272_000, true, 2_150_000, 9, false),
        cancion("3", "Ya Supérame", "Grupo Firme", 198_000, false, 1_480_000, 7, true),
        cancion("4", "Te Hubieras Ido Antes", "Julión Álvarez y su Norteño Banda", 231_000, false, 960_000, 5, false),
        cancion("5", "Amor Tumbado", "Natanael Cano", 174_000, false, 305_000, 2, false),
    )
    private val CARPETAS = listOf(
        Carpeta("a", "Para el camino", 0xFF3D6FE0, "🚗", null, listOf("1", "3", "4"), 0),
        Carpeta("b", "Corridos", 0xFF7A1F2B, "🤠", null, listOf("1", "5"), 1),
    )
    private val LETRA = Letra(
        listOf("No hay un momento que no esté pensando en ti", "Y te metiste como el agua entre mis manos", "Para quedarte siempre, siempre junto a mí")
            .mapIndexed { i, t -> LineaLetra(i * 6000L, t) },
        sincronizada = true,
    )
}
