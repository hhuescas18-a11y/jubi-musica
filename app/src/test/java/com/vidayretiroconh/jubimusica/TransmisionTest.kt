package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.playback.Dlna
import com.vidayretiroconh.jubimusica.playback.Roku
import com.vidayretiroconh.jubimusica.playback.ServidorLocal
import com.vidayretiroconh.jubimusica.playback.Transmision
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import kotlin.concurrent.thread

/** «Mandar a…»: el servidor de canciones, las órdenes a teles DLNA y el karaoke sin voz para la tele. */
@RunWith(RobolectricTestRunner::class)
class TransmisionTest {
    private val log = StringBuilder()
    private fun anota(t: String) { log.append(t).append('\n'); File("build/capturas").mkdirs(); File("build/capturas/zz-transmision.txt").appendText(t + "\n") }

    private class Resp(val codigo: Int, val cab: Map<String, String>, val cuerpo: ByteArray)

    private fun pedir(url: String, metodo: String = "GET", rango: String? = null): Resp {
        val u = URL(url)
        Socket(u.host, u.port).use { s ->
            s.soTimeout = 5000
            val pet = "$metodo ${u.path} HTTP/1.1\r\nHost: x\r\n" + (rango?.let { "Range: $it\r\n" } ?: "") + "\r\n"
            s.getOutputStream().write(pet.toByteArray()); s.getOutputStream().flush()
            val i = BufferedInputStream(s.getInputStream())
            fun linea(): String { val b = StringBuilder(); while (true) { val c = i.read(); if (c < 0 || c == '\n'.code) break; b.append(c.toChar()) }; return b.toString().trimEnd('\r') }
            val codigo = linea().split(" ")[1].toInt()
            val cab = HashMap<String, String>()
            while (true) { val l = linea(); if (l.isEmpty()) break; cab[l.substringBefore(':').lowercase()] = l.substringAfter(':').trim() }
            return Resp(codigo, cab, i.readBytes())
        }
    }

    @Test fun servidor_sirve_con_rangos_y_llave() {
        val f = File.createTempFile("cancion", ".mp3")
        val datos = ByteArray(100_000) { (it * 31 % 251).toByte() }
        f.writeBytes(datos)
        val url = ServidorLocal.publicar("Hecha Pa' Mí.mp3", ServidorLocal.Entrada("audio/mpeg", ServidorLocal.deArchivo(f)), InetAddress.getLoopbackAddress())
        assertNotNull(url)
        val todo = pedir(url!!)
        assertEquals(200, todo.codigo); assertArrayEquals(datos, todo.cuerpo)
        assertEquals("audio/mpeg", todo.cab["content-type"])
        val r = pedir(url, rango = "bytes=1000-1999")
        assertEquals(206, r.codigo); assertEquals("bytes 1000-1999/100000", r.cab["content-range"])
        assertArrayEquals(datos.copyOfRange(1000, 2000), r.cuerpo)
        val cola = pedir(url, rango = "bytes=99000-")
        assertEquals(206, cola.codigo); assertEquals(1000, cola.cuerpo.size)
        val h = pedir(url, "HEAD")
        assertEquals(200, h.codigo); assertEquals(0, h.cuerpo.size); assertEquals("100000", h.cab["content-length"])
        // sin la llave correcta no se sirve nada
        val falsa = url.replace(Regex("/m/[0-9a-f]{32}/"), "/m/00000000000000000000000000000000/")
        assertEquals(404, pedir(falsa).codigo)
        assertEquals(404, pedir(url.substringBefore("/m/") + "/").codigo)
        ServidorLocal.apagar()
        anota("Servidor: completo 200 ✔, rango 206 ✔, final 206 ✔, HEAD ✔, llave falsa 404 ✔, apagado ✔")
    }

    @Test fun tele_dlna_recibe_las_ordenes() {
        val acciones = Collections.synchronizedList(mutableListOf<String>())
        val cuerpos = Collections.synchronizedList(mutableListOf<String>())
        val srv = ServerSocket(0, 10, InetAddress.getLoopbackAddress())
        val desc = """<?xml version="1.0"?><root xmlns="urn:schemas-upnp-org:device-1-0"><device>
            <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType><friendlyName>Tele de la sala</friendlyName>
            <manufacturer>Samsung</manufacturer><modelName>QN55</modelName><UDN>uuid:tele-1</UDN><serviceList>
            <service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType><controlURL>/upnp/control/AVTransport1</controlURL></service>
            <service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType><controlURL>/upnp/control/RenderingControl1</controlURL></service>
            </serviceList></device></root>"""
        thread(isDaemon = true) {
            while (!srv.isClosed) {
                val c = runCatching { srv.accept() }.getOrNull() ?: break
                c.use { s ->
                    val i = BufferedInputStream(s.getInputStream())
                    fun linea(inp: InputStream): String { val b = StringBuilder(); while (true) { val x = inp.read(); if (x < 0 || x == '\n'.code) break; b.append(x.toChar()) }; return b.toString().trimEnd('\r') }
                    val primera = linea(i)
                    val cab = HashMap<String, String>()
                    while (true) { val l = linea(i); if (l.isEmpty()) break; cab[l.substringBefore(':').lowercase()] = l.substringAfter(':').trim() }
                    val n = cab["content-length"]?.toInt() ?: 0
                    val cuerpo = ByteArray(n); var h = 0; while (h < n) { val r = i.read(cuerpo, h, n - h); if (r <= 0) break; h += r }
                    val texto = String(cuerpo)
                    val res = if (primera.startsWith("GET")) desc else {
                        val acc = cab["soapaction"]!!.substringAfter('#').trim('"'); acciones += acc; cuerpos += texto
                        val dentro = when (acc) {
                            "GetTransportInfo" -> "<CurrentTransportState>PLAYING</CurrentTransportState>"
                            "GetPositionInfo" -> "<TrackDuration>0:03:30</TrackDuration><RelTime>0:01:05</RelTime>"
                            "GetVolume" -> "<CurrentVolume>37</CurrentVolume>"
                            else -> ""
                        }
                        "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><u:${acc}Response xmlns:u=\"x\">$dentro</u:${acc}Response></s:Body></s:Envelope>"
                    }
                    // la descripción llega en trozos (como en muchas teles)
                    val o = s.getOutputStream()
                    if (primera.startsWith("GET")) {
                        o.write("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nContent-Type: text/xml\r\n\r\n".toByteArray())
                        res.toByteArray().toList().chunked(100).forEach { ch -> o.write("%x\r\n".format(ch.size).toByteArray()); o.write(ch.toByteArray()); o.write("\r\n".toByteArray()) }
                        o.write("0\r\n\r\n".toByteArray())
                    } else {
                        val b = res.toByteArray()
                        o.write("HTTP/1.1 200 OK\r\nContent-Length: ${b.size}\r\nContent-Type: text/xml\r\n\r\n".toByteArray()); o.write(b)
                    }
                    o.flush()
                }
            }
        }
        val t = Dlna.describir("http://127.0.0.1:${srv.localPort}/description.xml")
        assertNotNull(t); t!!
        assertEquals("Tele de la sala", t.nombre); assertEquals("Samsung QN55", t.modelo)
        assertEquals("http://127.0.0.1:${srv.localPort}/upnp/control/AVTransport1", t.transporte)
        assertTrue(Dlna.tocar(t, "http://192.168.1.5:4000/m/abc/x.mp3", "audio/mpeg", "Hecha Pa' Mí", "Grupo Frontera & Grupo Firme", "http://192.168.1.5:4000/m/def/p.jpg", 195_000))
        assertEquals(listOf("Stop", "SetAVTransportURI", "Play"), acciones.toList())
        val set = cuerpos[1]
        assertTrue("el nombre va escapado dos veces dentro del SOAP", set.contains("Hecha Pa&amp;apos; Mí"))
        assertTrue(set.contains("Grupo Frontera &amp;amp; Grupo Firme"))
        assertTrue(set.contains("&lt;upnp:class&gt;object.item.audioItem.musicTrack&lt;/upnp:class&gt;"))
        assertTrue(set.contains("duration=&quot;0:03:15.000&quot;"))
        assertEquals("PLAYING", Dlna.estado(t))
        assertEquals(65_000L to 210_000L, Dlna.posicion(t))
        assertEquals(37, Dlna.volumen(t))
        assertTrue(Dlna.ponerVolumen(t, 50)); assertTrue(Dlna.irA(t, 125_000)); assertTrue(Dlna.pausa(t))
        assertTrue(cuerpos.any { it.contains("<Target>0:02:05</Target>") })
        assertTrue(cuerpos.any { it.contains("<DesiredVolume>50</DesiredVolume>") })
        srv.close()
        anota("Tele DLNA de prueba: descripción en trozos ✔, Stop→SetAVTransportURI→Play ✔, nombres con acentos y apóstrofo ✔, estado/posición/volumen ✔, adelantar a 2:05 ✔")
    }

    @Test fun ssdp_y_tiempos() {
        val r = "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nLocation: http://192.168.1.20:9197/dmr\r\nST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
        assertEquals("http://192.168.1.20:9197/dmr", Dlna.ubicacion(r))
        assertEquals(205_000L, Dlna.aMs("0:03:25"))
        assertEquals(3_725_000L, Dlna.aMs("01:02:05.500"))
        assertEquals(null, Dlna.aMs("NOT_IMPLEMENTED"))
        assertEquals("0:01:05", Dlna.hhmmss(65_400))
        // nunca se habla con aparatos fuera de casa
        assertTrue(runCatching { Dlna.http("http://8.8.8.8/x", "GET", emptyMap(), null) }.isFailure)
        anota("SSDP y tiempos ✔; se niega a hablar fuera de tu red ✔")
    }

    @Test fun karaoke_sin_voz_para_la_tele() {
        // WAV de 4 canales: voz izq, voz der, música izq, música der
        val n = 5000
        val f = File.createTempFile("karaoke4", ".wav")
        val datos = ByteBuffer.allocate(n * 8).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until n) { datos.putShort(1000); datos.putShort(2000); datos.putShort((i % 3000).toShort()); datos.putShort((-(i % 3000)).toShort()) }
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt(36 + n * 8).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(4)
            .putInt(44100).putInt(44100 * 8).putShort(8).putShort(16).put("data".toByteArray()).putInt(n * 8)
        f.writeBytes(h.array() + datos.array())
        val sal = File.createTempFile("karaoke2", ".wav").also { it.delete() }
        Transmision.soloMusica(f, "x", sal)
        val b = ByteBuffer.wrap(sal.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(44 + n * 4, sal.length().toInt())
        assertEquals(2, b.getShort(22).toInt()); assertEquals(44100, b.getInt(24)); assertEquals(n * 4, b.getInt(40))
        for (i in listOf(0, 1, 1234, n - 1)) {
            assertEquals((i % 3000).toShort(), b.getShort(44 + i * 4))
            assertEquals((-(i % 3000)).toShort(), b.getShort(44 + i * 4 + 2))
        }
        anota("Karaoke para la tele: 4 canales → 2 de solo música, sin la voz ✔")
    }

    @Test fun tele_roku_recibe_las_ordenes() {
        val rutas = Collections.synchronizedList(mutableListOf<String>())
        val srv = ServerSocket(0, 10, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            while (!srv.isClosed) {
                val c = runCatching { srv.accept() }.getOrNull() ?: break
                c.use { s ->
                    val i = BufferedInputStream(s.getInputStream())
                    fun linea(): String { val b = StringBuilder(); while (true) { val x = i.read(); if (x < 0 || x == '\n'.code) break; b.append(x.toChar()) }; return b.toString().trimEnd('\r') }
                    val primera = linea()
                    while (linea().isNotEmpty()) {}
                    val ruta = primera.split(" ")[1]
                    rutas += primera.substringBefore(' ') + " " + ruta
                    val cuerpo = when {
                        ruta == "/query/device-info" -> "<device-info><device-id>X1</device-id><vendor-name>HKPRO</vendor-name><friendly-model-name>40\" Roku TV</friendly-model-name><user-device-name>40\" HKPRO Roku TV</user-device-name><is-tv>true</is-tv></device-info>"
                        ruta == "/query/media-player" -> "<player error=\"false\" state=\"play\"><plugin id=\"15985\" name=\"Play on Roku\"/><position>12345 ms</position><duration>200000 ms</duration></player>"
                        else -> ""
                    }.toByteArray()
                    s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: ${cuerpo.size}\r\n\r\n".toByteArray() + cuerpo)
                }
            }
        }
        val base = "http://127.0.0.1:${srv.localPort}/"
        val t = Roku.describir(base)
        assertNotNull(t); t!!
        assertEquals("40\" HKPRO Roku TV", t.nombre); assertEquals("HKPRO 40\" Roku TV", t.modelo)
        assertTrue(Roku.tocar(t, "http://192.168.1.5:4000/m/abc/Hecha Pa' Mí.m4a", "audio/mp4", "Hecha Pa' Mí", "Grupo Frontera", "http://192.168.1.5:4000/m/d/p.jpg"))
        val orden = rutas.last { it.startsWith("POST /input/15985") }
        assertTrue(orden, orden.contains("t=a") && orden.contains("songFormat=aac") && orden.contains("songName=Hecha+Pa%27+M%C3%AD"))
        assertTrue(orden.contains("u=http%3A%2F%2F192.168.1.5%3A4000%2Fm%2Fabc%2FHecha+Pa%27+M%C3%AD.m4a"))
        assertTrue(orden.contains("albumArtUrl="))
        val e = Roku.estado(t)
        assertEquals(Roku.Estado("play", 12345, 200000), e)
        assertTrue(Roku.playPausa(t)); assertTrue(Roku.volumen(t, true))
        assertTrue(rutas.contains("POST /keypress/Play") && rutas.contains("POST /keypress/VolumeUp"))
        assertEquals("mp4", Roku.formato("video/mp4")); assertEquals("mp3", Roku.formato("audio/mpeg")); assertEquals("wav", Roku.formato("audio/wav"))
        srv.close()
        anota("Tele Roku de prueba: nombre «40\" HKPRO Roku TV» ✔, abrir canción en «Play on Roku» con acentos ✔, estado play 0:12 de 3:20 ✔, pausa y volumen ✔")
    }

    @Test fun roku_en_modo_limitado_se_explica() {
        // una Roku con «Control por aplicaciones móviles» limitado: contesta, pero rechaza teclas (403) y no tiene Play on Roku
        val srv = ServerSocket(0, 10, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            while (!srv.isClosed) {
                val c = runCatching { srv.accept() }.getOrNull() ?: break
                c.use { s ->
                    val i = BufferedInputStream(s.getInputStream())
                    fun linea(): String { val b = StringBuilder(); while (true) { val x = i.read(); if (x < 0 || x == '\n'.code) break; b.append(x.toChar()) }; return b.toString().trimEnd('\r') }
                    val primera = linea()
                    while (linea().isNotEmpty()) {}
                    val ruta = primera.split(" ")[1]
                    val (cod, cuerpo) = when {
                        ruta == "/query/device-info" -> 200 to "<device-info><device-id>X1</device-id><user-device-name>Sala</user-device-name><software-version>14.5.4</software-version><ecp-setting-mode>limited</ecp-setting-mode><has-play-on-roku>false</has-play-on-roku></device-info>"
                        ruta.startsWith("/keypress") || ruta == "/query/media-player" -> 403 to ""
                        else -> 200 to ""
                    }
                    val b = cuerpo.toByteArray()
                    s.getOutputStream().write("HTTP/1.1 $cod X\r\nContent-Length: ${b.size}\r\n\r\n".toByteArray() + b)
                }
            }
        }
        val base = "http://127.0.0.1:${srv.localPort}"
        val r = Roku.revisar(base)
        assertEquals(200, r.codigoInfo); assertEquals("Sala", r.nombre); assertEquals("limited", r.modoControl)
        assertEquals(false, r.tienePlayOnRoku); assertEquals(403, r.codigoReproductor); assertEquals("14.5.4", r.version)
        val t = Roku.Tele("X1", "Sala", "Roku", base)
        assertEquals(403, Roku.teclaCodigo(t, "Play"))
        assertEquals(403 to null, Roku.consultar(t))
        assertEquals(200, Roku.instalarPlayOnRoku(t))
        srv.close()
        assertEquals(-1, Roku.teclaCodigo(t, "Play"))       // apagada: no contesta
        anota("Roku en modo limitado: se detecta el bloqueo (403), la falta de Play on Roku y el sistema 14.5.4; si no contesta, se distingue (−1) ✔")
    }

    @Test fun temporizador_baja_el_volumen_de_la_tele() {
        val T = Transmision
        T.demo(emptyList(), Transmision.Estado(aparato = Transmision.Aparato("t:1", "Tele", "x", Transmision.Tipo.TELE, true), sonando = true, volumen = .8f))
        try {
            T.atenuar(.5f); assertEquals(.4f, T.estado.value.volumen, .001f)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(400, java.util.concurrent.TimeUnit.MILLISECONDS)
            T.atenuar(.25f); assertEquals(.2f, T.estado.value.volumen, .001f)
            // mientras baja, si subes el volumen se respeta como tu nuevo volumen
            T.ponerVolumen(.6f); assertEquals(.15f, T.estado.value.volumen, .001f)
            T.atenuar(1f); assertEquals(.6f, T.estado.value.volumen, .001f)
            anota("Temporizador en la tele: baja 0.8 → 0.4 → 0.2, respeta tu cambio de volumen y regresa a tu volumen al terminar ✔")
        } finally { T.demo(emptyList(), Transmision.Estado()) }
    }

    @Test fun aparato_google_directo() = kotlinx.coroutines.runBlocking {
        val C = com.vidayretiroconh.jubimusica.playback.CastDirecto
        // el mensaje de Cast se arma y se lee igual
        val b = C.codificar("sender-x", "receiver-0", "urn:x-cast:com.google.cast.media", "{\"type\":\"PLAY\",\"á\":1}")
        assertEquals(listOf("sender-x", "receiver-0", "urn:x-cast:com.google.cast.media", "{\"type\":\"PLAY\",\"á\":1}"), C.decodificar(b))
        // un Nest simulado
        val vistos = Collections.synchronizedList(mutableListOf<String>())
        val srv = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            val s = srv.accept()
            val ent = java.io.DataInputStream(s.getInputStream()); val sal = java.io.DataOutputStream(s.getOutputStream())
            fun manda(ns: String, j: String) { val m = C.codificar("web-5", "sender-cocoteando", ns, j); synchronized(sal) { sal.writeInt(m.size); sal.write(m); sal.flush() } }
            while (true) {
                val n = runCatching { ent.readInt() }.getOrNull() ?: break
                val m = ByteArray(n); ent.readFully(m)
                val (_, dst, ns, txt) = C.decodificar(m)
                val j = org.json.JSONObject(txt); val tipo = j.optString("type"); val rid = j.optInt("requestId")
                vistos += "$dst:$tipo"
                when (tipo) {
                    "GET_STATUS" -> if (ns.endsWith("receiver")) manda(ns, "{\"type\":\"RECEIVER_STATUS\",\"requestId\":$rid,\"status\":{\"applications\":[{\"appId\":\"CC1AD845\",\"transportId\":\"web-5\",\"sessionId\":\"s1\"}],\"volume\":{\"level\":0.35}}}")
                        else manda(ns, "{\"type\":\"MEDIA_STATUS\",\"requestId\":$rid,\"status\":[{\"mediaSessionId\":3,\"playerState\":\"PLAYING\",\"currentTime\":12.5,\"playbackRate\":1.0,\"supportedMediaCommands\":12303}]}")
                    "LOAD" -> manda(ns, "{\"type\":\"MEDIA_STATUS\",\"requestId\":$rid,\"status\":[{\"mediaSessionId\":3,\"playerState\":\"PAUSED\",\"currentTime\":${j.optDouble("currentTime")},\"media\":{\"duration\":195.0}}]}")
                    "SET_PLAYBACK_RATE" -> manda(ns, "{\"type\":\"MEDIA_STATUS\",\"requestId\":$rid,\"status\":[{\"mediaSessionId\":3,\"playerState\":\"PLAYING\",\"currentTime\":13.0,\"playbackRate\":${j.optDouble("playbackRate")}}]}")
                    "SET_VOLUME", "PLAY", "PAUSE", "SEEK", "STOP" -> manda(ns, "{\"type\":\"MEDIA_STATUS\",\"requestId\":$rid,\"status\":[]}")
                }
            }
        }
        val c = com.vidayretiroconh.jubimusica.playback.CastDirecto("127.0.0.1", srv.localPort) { h, p -> Socket(h, p) }
        assertTrue(c.conectar()); assertTrue(c.abrirReproductor())
        assertTrue(c.cargar("http://192.168.1.5/m/k/a.mp3", "audio/mpeg", "Hecha Pa' Mí", "Grupo Frontera", null, 195_000, 4000))
        assertEquals("PAUSED", c.ultimo?.estado); assertEquals(4000L, c.ultimo?.posMs); assertEquals(195_000L, c.ultimo?.duracionMs)
        val e = c.consultar()!!
        assertEquals("PLAYING", e.estado); assertEquals(12_500L, e.posMs); assertTrue(e.puedeVelocidad)
        assertTrue(c.velocidad(1.0225))
        assertEquals(.35f, c.volumenActual()!!, .001f)
        c.tocar(); c.brincar(30_000); c.volumen(.5f); c.terminar()
        val esperados = listOf("receiver-0:CONNECT", "receiver-0:GET_STATUS", "web-5:CONNECT", "web-5:LOAD", "web-5:GET_STATUS", "web-5:SET_PLAYBACK_RATE", "web-5:PLAY", "web-5:SEEK", "receiver-0:SET_VOLUME", "receiver-0:STOP")
        esperados.forEach { assertTrue("faltó $it en ${vistos.toList()}", vistos.contains(it)) }
        srv.close()
        anota("Aparato de Google directo (simulado): conectar, abrir reproductor, cargar en pausa, leer posición 0:12.5, velocidad 1.0225, volumen, brincar y cerrar ✔")
    }
}
