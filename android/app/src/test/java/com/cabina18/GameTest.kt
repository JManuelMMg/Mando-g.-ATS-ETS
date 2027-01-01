package com.cabina18

import org.junit.Assert.*
import org.junit.Test

/** La app se pone como está el juego, y lo que se toca en la app no salta de regreso mientras el juego contesta. */
class GameTest {
    private val all = (1 shl 18) - 1
    private fun game(vararg on: Int, known: Int = all, level: Int = 0) = Game(known, on.fold(0) { a, b -> a or (1 shl b) }, level)
    private fun Cab.run(ms: Int): List<Int> {
        val out = mutableListOf<Int>(); var old = emptySet<Int>()
        repeat(ms / 16) { val f = java.nio.ByteBuffer.wrap(frame(16)); val now = (1..128).filter { f.getInt(16 + (it - 1) / 32 * 4) ushr (it - 1) % 32 and 1 == 1 }.toSet(); out += now - old; old = now }
        return out
    }

    @Test fun `cada interruptor sigue al juego en los dos sentidos y sin mandar nada`() {
        for ((what, b) in Game.SWITCHES) {
            val c = Cab(); c.game = game(); assertEquals(emptyList<Int>(), c.run(32)); assertFalse("$b", c.lit(b))
            c.game = game(what, Game.LOW_BEAM); assertEquals(emptyList<Int>(), c.run(32)); assertTrue("$b encendido en el juego", c.lit(b))
            c.game = game(); assertEquals(emptyList<Int>(), c.run(32)); assertFalse("$b apagado en el juego", c.lit(b))
        }
    }
    @Test fun `luces, direccionales, limpiaparabrisas y retardador siguen al juego`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); assertEquals(5, c.maxRetarder)
        fun see(g: Game) { c.game = g; assertEquals(emptyList<Int>(), c.run(32)) }
        see(game(Game.PARKING_LIGHT)); assertEquals(1, c.beam); see(game(Game.PARKING_LIGHT, Game.LOW_BEAM)); assertEquals(2, c.beam)
        see(game(Game.PARKING_LIGHT, Game.LOW_BEAM, Game.HIGH_BEAM)); assertEquals(3, c.beam); see(game()); assertEquals(0, c.beam)
        see(game(Game.LEFT)); assertEquals(Btn.LEFT, c.signal); see(game(Game.RIGHT)); assertEquals(Btn.RIGHT, c.signal)
        see(game(Game.LEFT, Game.RIGHT, Game.HAZARD)); assertEquals(0, c.signal); assertTrue(c.lit(18)); see(game()); assertEquals(0, c.signal)
        see(game(Game.RETARDER, level = 3)); assertEquals(3, c.retarder); see(game(Game.RETARDER, level = 9)); assertEquals("no pasa del tope de la caja", 5, c.retarder); see(game()); assertEquals(0, c.retarder)
        see(game(Game.WIPERS)); assertEquals(1, c.wipers); assertFalse("anda, pero no dice el nivel", c.wipersKnown); assertFalse((33..37).any(c::lit))
        c.setWipers(3); c.run(1500); assertEquals(3, c.wipers); assertTrue(c.wipersKnown); see(game()); assertEquals(0, c.wipers); assertTrue(c.lit(33))
    }
    @Test fun `un toque espera la respuesta del juego`() {
        val c = Cab(); c.game = game(); c.run(32); assertFalse(c.lit(Btn.ENGINE))
        c.toggle(Btn.ENGINE); assertEquals(listOf(Btn.ENGINE), c.run(600)); assertTrue("todavía no contesta", c.lit(Btn.ENGINE))
        c.game = game(Game.ENGINE); c.run(2000); assertTrue(c.lit(Btn.ENGINE))
        // Si el juego no hizo caso, por ejemplo porque el botón no está asignado, la app lo muestra.
        c.toggle(Btn.ENGINE); c.run(600); assertFalse(c.lit(Btn.ENGINE)); c.run(800); assertTrue(c.lit(Btn.ENGINE))
        // Ya encendido desde el teclado: un toque en la app lo apaga.
        c.toggle(Btn.ENGINE); c.game = game(); c.run(2000); assertFalse(c.lit(Btn.ENGINE))
    }
    @Test fun `los que mandan varios toques esperan a que salgan todos`() {
        val c = Cab(Choice(Box.AUTOMATIC, Model.AUTOMATICS.first { it.id == "ALLISON 8" })); c.game = game(); c.run(32)
        c.setRetarder(10); assertEquals(listOf(50, 25, 25, 25, 25, 25), c.run(1800)); assertEquals(10, c.retarder)
        c.game = game(Game.RETARDER, level = 10); c.run(2000); assertEquals(10, c.retarder)
        c.setBeam(3); c.run(900); assertEquals(3, c.beam); c.game = game(Game.LOW_BEAM, Game.PARKING_LIGHT, Game.HIGH_BEAM); c.run(2000); assertEquals(3, c.beam)
        c.setBeam(0); assertEquals(listOf(Btn.HIGH, Page.LIGHTS_OFF), c.run(600))
    }
    @Test fun `lo que el juego no dice queda como se toco`() {
        val c = Cab(); c.toggle(40); c.toggle(Btn.ENGINE); c.turnSignal(Btn.LEFT); c.setBeam(2); c.run(2000)
        c.game = game(known = 0); c.run(2000); assertTrue(c.lit(40) && c.lit(Btn.ENGINE)); assertEquals(Btn.LEFT, c.signal); assertEquals(2, c.beam)
        c.game = game(); c.run(32); assertTrue("la luz interior no se sabe", c.lit(40)); assertTrue("el aire tampoco", c.lit(Btn.TRAILER)); assertFalse(c.lit(Btn.ENGINE))
        c.game = null; c.toggle(Btn.ENGINE); c.run(3000); assertTrue("sin juego, como antes", c.lit(Btn.ENGINE))
    }
    /** Los mismos bytes están en pc/juego_test.go. */
    @Test fun `lee el final de la respuesta`() {
        val b = "C18OK".toByteArray() + byteArrayOf(64, 'J'.code.toByte(), 0, 3, -33, -1, 0, 1, 0, 2, 3); val g = Game.read(b, 6, b.size)!!
        assertEquals(true, g[Game.ENGINE]); assertEquals(false, g[Game.PARK]); assertNull(g[Game.LIFT_AXLE]); assertEquals(3, g.retarder)
        assertNull("una PC anterior", Game.read(b, 6, 6)); assertNull(Game.read(b, 6, 15)); b[6] = 0; assertNull(Game.read(b, 6, b.size))
    }
}
