package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.fiesta.ServidorFiesta
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * La Fiesta Cocoteando por dentro: el servidor que manda la letra a los invitados.
 * Se prueba de verdad, con conexiones reales, que solo deja leer y que todo llega.
 */
class FiestaTest {

    private lateinit var s: ServidorFiesta
    private val cambios = LinkedBlockingQueue<String>()
    private var puerto = 0
    private val abiertos = ArrayList<Socket>()

    @Before fun prender() {
        val dir = listOf(File("src/main/assets/fiesta"), File("app/src/main/assets/fiesta")).first { it.exists() }
        s = ServidorFiesta(object : ServidorFiesta.Proveedor {
            override fun archivo(nombre: String) = File(dir, nombre).takeIf { it.exists() }?.readBytes()
            override fun portada(id: String): ByteArray? = if (id == "c1") byteArrayOf(1, 2, 3) else null
            override fun reloj() = System.nanoTime() / 1_000_000
            override fun cambio(tipo: String, dato: Any?) { cambios.add(tipo) }
        })
        assertTrue(s.encender("ABC234", 0))
        puerto = s.puerto
    }

    @After fun apagar() { abiertos.forEach { runCatching { it.close() } }; s.apagar() }

    private fun pedir(ruta: String, metodo: String = "GET", cuerpo: String? = null): Pair<Int, String> {
        val c = URL("http://127.0.0.1:$puerto$ruta").openConnection() as HttpURLConnection
        c.requestMethod = metodo
        if (cuerpo != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(cuerpo.toByteArray()) } }
        val code = c.responseCode
        val txt = runCatching { (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: "" }.getOrDefault("")
        return code to txt
    }

    /** Abre la conexión en vivo de un invitado y regresa una cola con los eventos (nombre|datos). */
    private fun escuchar(codigo: String, id: String, nombre: String = ""): LinkedBlockingQueue<String> {
        val q = LinkedBlockingQueue<String>()
        val so = Socket("127.0.0.1", puerto); abiertos += so
        so.getOutputStream().write("GET /e?c=$codigo&id=$id&n=${URLEncoder.encode(nombre, "UTF-8")} HTTP/1.1\r\nHost: x\r\nAccept: text/event-stream\r\n\r\n".toByteArray())
        Thread {
            runCatching {
                val r = BufferedReader(InputStreamReader(so.getInputStream(), Charsets.UTF_8))
                var ev = ""
                while (true) {
                    val l = r.readLine() ?: break
                    when {
                        l.startsWith("event: ") -> ev = l.removePrefix("event: ")
                        l.startsWith("data: ") -> { q.add(ev + "|" + l.removePrefix("data: ")); ev = "" }
                    }
                }
                q.add("CERRADO|")
            }
        }.start()
        return q
    }

    private fun esperar(q: LinkedBlockingQueue<String>, evento: String, seg: Long = 3): String? {
        val hasta = System.currentTimeMillis() + seg * 1000
        while (System.currentTimeMillis() < hasta) {
            val x = q.poll(100, TimeUnit.MILLISECONDS) ?: continue
            if (x.startsWith("$evento|")) return x.substringAfter('|')
        }
        return null
    }

    @Test fun f1_la_pagina_se_sirve_con_candados() {
        val c = URL("http://127.0.0.1:$puerto/?c=ABC234").openConnection() as HttpURLConnection
        assertEquals(200, c.responseCode)
        assertTrue(c.getHeaderField("Content-Security-Policy")!!.contains("default-src 'self'"))
        assertEquals("DENY", c.getHeaderField("X-Frame-Options"))
        assertTrue(c.inputStream.bufferedReader().readText().contains("DJ Cocoteando"))
        // nada fuera de la carpeta de la fiesta
        assertEquals(404, pedir("/a/../AndroidManifest.xml").first)
        assertEquals(404, pedir("/a/%2e%2e/x.png").first)
        assertEquals(404, pedir("/nada").first)
        assertEquals(200, pedir("/a/jubi_fiesta.png").first)
    }

    @Test fun f2_codigo_equivocado_no_recibe_nada() {
        val q = escuchar("ZZZZZZ", "intruso1")
        assertTrue("debe avisar que no hay fiesta", esperar(q, "nada") != null)
        s.publicarCancion("{\"id\":\"c1\",\"ti\":\"Secreta\"}")
        assertEquals(null, esperar(q, "cancion", 1))
        assertEquals(404, pedir("/por?c=ZZZZZZ&id=c1").first)
        assertEquals(404, pedir("/r?c=ZZZZZZ&id=intruso1&e=%F0%9F%8D%BB", "POST").first)
    }

    @Test fun f3_el_invitado_recibe_cancion_y_tiempo_al_instante() {
        s.publicarCancion("{\"id\":\"c1\",\"ti\":\"Noche de cocos\"}")
        s.publicarTiempo("{\"p\":1000,\"e\":5,\"s\":true,\"r\":1,\"d\":0}")
        val q = escuchar("ABC234", "lalo1", "Lalo")
        assertTrue(esperar(q, "info")!!.contains("\"n\":1"))
        assertTrue(esperar(q, "cancion")!!.contains("Noche de cocos"))
        assertTrue(esperar(q, "tiempo")!!.contains("\"p\":1000"))
        s.publicarTiempo("{\"p\":42000,\"e\":9,\"s\":false,\"r\":1,\"d\":0}")
        assertTrue(esperar(q, "tiempo")!!.contains("\"p\":42000"))
        assertEquals(1, s.conectados)
        assertEquals("Lalo", s.invitados["lalo1"]?.nombre)
        // la portada solo con el código bueno
        assertEquals(200, pedir("/por?c=ABC234&id=c1").first)
    }

    @Test fun f4_reacciones_con_limite_y_solo_emojis_de_la_casa() {
        val q = escuchar("ABC234", "ana1", "Ana")
        esperar(q, "info")
        val e = URLEncoder.encode("🍻", "UTF-8")
        assertEquals(200, pedir("/r?c=ABC234&id=ana1&e=$e", "POST").first)
        assertEquals("muy seguido", 429, pedir("/r?c=ABC234&id=ana1&e=$e", "POST").first)
        assertTrue(esperar(q, "reac")!!.contains("Ana"))
        Thread.sleep(550)
        assertEquals("emoji raro", 400, pedir("/r?c=ABC234&id=ana1&e=${URLEncoder.encode("<script>", "UTF-8")}", "POST").first)
        // los emojis nuevos (con varias partes, como ❤️‍🔥) también son de la casa
        assertEquals(200, pedir("/r?c=ABC234&id=ana1&e=${URLEncoder.encode("❤️‍🔥", "UTF-8")}", "POST").first)
        Thread.sleep(550)
        s.reacciones = false
        Thread.sleep(550)
        assertEquals(403, pedir("/r?c=ABC234&id=ana1&e=$e", "POST").first)
        // los efectos: solo nombres limpios; sin proveedor de efectos, no hay nada que dar
        assertEquals(404, pedir("/sh/FUEGO").first)
        assertEquals(404, pedir("/sh/..%2Fsecreto").first)
    }

    @Test fun f5_pedidos_uno_a_la_vez_y_limpios() {
        escuchar("ABC234", "beto1", "Beto").also { esperar(it, "info") }
        assertEquals(400, pedir("/p?c=ABC234&id=beto1", "POST", "{\"c\":\"\"}").first)
        assertEquals(200, pedir("/p?c=ABC234&id=beto1", "POST", "{\"c\":\"Luna de playa\\n<b>\",\"d\":\"Ana \\\"la reina\\\"\"}").first)
        assertEquals(429, pedir("/p?c=ABC234&id=beto1", "POST", "{\"c\":\"Otra\"}").first)
        val p = s.pedidosPendientes.single()
        assertEquals("Luna de playa <b>", p.cancion)
        assertEquals("Ana \"la reina\"", p.dedica)
        assertEquals("Beto", p.nombre)
        s.quitarPedido(p.num)
        assertEquals(200, pedir("/p?c=ABC234&id=beto1", "POST", "{\"c\":\"Otra\"}").first)
        s.pedidos = false
        assertEquals(403, pedir("/p?c=ABC234&id=otro9", "POST", "{\"c\":\"X\"}").first)
    }

    @Test fun f6_sacar_y_cerrar_la_puerta() {
        val q = escuchar("ABC234", "pesado1", "Pesado")
        esperar(q, "info")
        val bueno = escuchar("ABC234", "bueno1", "Bueno"); esperar(bueno, "info")
        s.sacar("pesado1")
        assertTrue(esperar(q, "nada")!!.contains("sacado"))
        val otraVez = escuchar("ABC234", "pesado1", "Pesado")
        assertTrue("no puede volver", esperar(otraVez, "nada")!!.contains("sacado"))
        s.puertaCerrada = true
        val nuevo = escuchar("ABC234", "nuevo1", "Nuevo")
        assertTrue(esperar(nuevo, "nada")!!.contains("cerrada"))
        val regresa = escuchar("ABC234", "bueno1", "Bueno")
        assertTrue("quien ya estaba sí regresa", esperar(regresa, "info") != null)
    }

    @Test fun f7_terminar_manda_la_despedida_y_el_link_viejo_la_sigue_ensenando() {
        val q = escuchar("ABC234", "lupe1", "Lupe")
        esperar(q, "info")
        s.terminar("{\"dur\":60000,\"can\":3,\"inv\":2,\"reac\":5,\"top\":\"Noche\"}")
        assertTrue(esperar(q, "fin")!!.contains("\"can\":3"))
        val tarde = escuchar("ABC234", "tarde1", "Tarde")
        assertTrue("quien llega tarde ve la despedida", esperar(tarde, "fin")!!.contains("\"top\":\"Noche\""))
        // y una fiesta nueva tiene otro código
        assertTrue(s.encender("NUEVO2", 0))
        assertTrue(esperar(escuchar("ABC234", "tarde2"), "fin") != null)
        assertTrue(esperar(escuchar("NUEVO2", "tarde3"), "info") != null)
    }

    @Test fun f8_texto_json_siempre_seguro() {
        assertEquals("\"a\\\"b\\\\c\\nd\"", ServidorFiesta.texto("a\"b\\c\nd"))
        assertEquals("\"x\\u2028y\"", ServidorFiesta.texto("x\u2028y"))
        assertEquals("Hola", ServidorFiesta.limpiar("  Ho\nla  ", 18))
        assertEquals(6, ServidorFiesta.codigoNuevo().length)
        assertFalse(ServidorFiesta.codigoNuevo().any { it in "O0I1L" })
    }
}
