package com.cabina18

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicReference

/** Conexión UDP con el programa de la PC. Busca sola o usa la IP escrita por el usuario. */
class Link(private val port: Int = PORT, private val onFound: (String) -> Unit = {}) {
    @Volatile private var host: InetAddress? = null
    @Volatile private var fixed: String? = null
    @Volatile private var lastOk = 0L
    @Volatile private var session: Session? = null
    /** Botones que tiene vJoy según la PC; 0 mientras no se sabe. */
    @Volatile var buttons = 0; private set
    /** Lo que dice el juego, según la PC; null si no se sabe. */
    @Volatile var game: Game? = null; private set
    private val next = AtomicReference<ByteArray?>()

    val connected get() = lastOk != 0L && now() - lastOk < 1000

    fun start(ip: String?) { stop(); fixed = ip?.ifBlank { null }; host = null; session = Session().also { it.start() } }
    fun stop() { session?.close(); session = null; lastOk = 0; buttons = 0; game = null }
    /** Solo importa el estado más reciente: si la red va lenta, los anteriores se descartan. */
    fun send(packet: ByteArray) { next.set(packet); session?.wake() }

    private inner class Session {
        private val socket = DatagramSocket().apply { broadcast = true; soTimeout = 250 }
        private val lock = Object()
        @Volatile private var open = true

        fun start() { Thread(::transmit, "cabina-tx").start(); Thread(::receive, "cabina-rx").start() }
        fun wake() = synchronized(lock) { lock.notify() }
        /** El hilo de envío manda lo último pendiente y cierra. */
        fun close() { open = false; wake() }

        private fun transmit() {
            var lastSearch = 0L
            while (true) {
                val p = next.getAndSet(null)
                val h = host
                if (p != null && h != null) out(p, h)
                if (!open) break
                if (!connected && now() - lastSearch > 1000) { lastSearch = now(); search() }
                synchronized(lock) { if (next.get() == null && open) lock.wait(200) }
            }
            socket.close()
        }

        private fun search() {
            val f = fixed
            if (f != null) { runCatching { InetAddress.getByName(f) }.onSuccess { host = it; out(ASK, it) }; return }
            val all = runCatching {
                NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
                    .flatMap { it.interfaceAddresses }.mapNotNull { it.broadcast }
            }.getOrDefault(emptyList())
            (all + InetAddress.getByName("255.255.255.255")).distinct().forEach { out(ASK, it) }
        }

        private fun out(b: ByteArray, to: InetAddress) { runCatching { socket.send(DatagramPacket(b, b.size, InetSocketAddress(to, port))) } }

        private fun receive() {
            val buf = ByteArray(64)
            while (open) {
                val d = DatagramPacket(buf, buf.size)
                try { socket.receive(d) } catch (e: SocketTimeoutException) { continue } catch (e: Exception) { if (!open) return; Thread.sleep(100); continue }
                when (String(buf, 0, minOf(d.length, 5), Charsets.US_ASCII)) {
                    "C18!" -> if (fixed == null && !connected && host != d.address) { host = d.address; onFound(d.address.hostAddress ?: "") }
                    "C18OK" -> if (d.address == host) { if (d.length > 5) buttons = buf[5].toInt() and 0xFF; game = Game.read(buf, 6, d.length); lastOk = now() }
                }
            }
        }
    }

    companion object {
        const val PORT = 28460
        private val ASK = "C18?".toByteArray()
        private fun now() = System.nanoTime() / 1_000_000
    }
}
