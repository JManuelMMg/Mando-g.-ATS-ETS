package com.cabina18

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class LinkTest {
    private fun until(what: String, ms: Long = 3000, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!ok()) { if (System.currentTimeMillis() > end) fail(what); Thread.sleep(10) }
    }

    @Test fun `conecta, envia y nota la caida`() {
        DatagramSocket(0, InetAddress.getLoopbackAddress()).use { pc ->
            pc.soTimeout = 2000
            fun read() = DatagramPacket(ByteArray(64), 64).also { pc.receive(it) }
            val link = Link(pc.localPort); link.start("127.0.0.1")
            val ask = read(); assertEquals("C18?", String(ask.data, 0, ask.length))
            assertFalse(link.connected)
            val frame = Cab().apply { gas = 1f }.frame(16)
            link.send(frame); val got = read()
            assertArrayEquals(frame, got.data.copyOf(got.length))
            pc.send(DatagramPacket("C18OK".toByteArray(), 5, got.socketAddress))
            until("no conectó") { link.connected }; assertEquals("una PC que no lo dice", 0, link.buttons)
            pc.send(DatagramPacket("C18OK@".toByteArray(), 6, got.socketAddress)); until("no leyó los botones") { link.buttons == 64 }
            assertNull(link.game); val news = "C18OK@J".toByteArray() + byteArrayOf(0, 0, 0, 2, 0, 0, 0, 2, 0)
            pc.send(DatagramPacket(news, news.size, got.socketAddress)); until("no leyó el juego") { link.game?.get(Game.ENGINE) == true }
            pc.send(DatagramPacket("C18OK@".toByteArray(), 6, got.socketAddress)); until("el juego se cerró") { link.game == null }
            until("no notó la caída") { !link.connected }
            link.stop()
        }
    }

    /** Punta a punta con el programa real de la PC: CABINA_PC=ruta del ejecutable. */
    @Test fun `con el programa de la PC`() {
        val exe = System.getenv("CABINA_PC"); assumeTrue(exe != null)
        val log = File.createTempFile("cabina", ".txt")
        val pc = ProcessBuilder(exe, "-prueba", "-botones", "64").redirectErrorStream(true).redirectOutput(log).start()
        try {
            Thread.sleep(300)
            val link = Link(); link.start("127.0.0.1")
            val cab = Cab(); cab.shifter.toggleRange(); cab.toggle(Btn.ENGINE); cab.gas = 1f
            cab.shifter.move(.5f, .5f); cab.shifter.move(.5f, .1f)
            until("no conectó") { link.send(cab.frame(16)); link.connected }; assertEquals(64, link.buttons)
            link.stop()
            until("la PC no soltó los controles") { "desconectado" in log.readText() }
            val lines = log.readText().lines().filter { it.startsWith("volante") }
            assertTrue(lines.toString(), lines.first().let { "gas 65535" in it && it.endsWith("botones 3 7 15") })
            assertTrue(lines.last().let { "volante 32768" in it && it.endsWith("botones -") })
        } finally { pc.destroy() }
    }
}
