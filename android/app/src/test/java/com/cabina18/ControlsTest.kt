package com.cabina18

import org.junit.Assert.*
import org.junit.Test

class ControlsTest {
    private val s = Shifter()
    /** Lleva el dedo como una persona: neutral, columna, marcha. */
    private fun shift(x: Float, y: Float) { s.move(s.x, .5f); s.move(x, .5f); s.move(x, y); s.release() }

    @Test fun `todas las marchas de la placa`() {
        val low = mapOf((.18f to .1f) to "R1L", (.18f to .9f) to "LO·L", (.5f to .1f) to "1L", (.5f to .9f) to "2L", (.82f to .1f) to "3L", (.82f to .9f) to "4L")
        low.forEach { (p, g) -> shift(p.first, p.second); assertEquals(g, s.gear) }
        s.toggleRange(); s.toggleSplit()
        val high = mapOf((.5f to .1f) to "5H", (.5f to .9f) to "6H", (.82f to .1f) to "7H", (.82f to .9f) to "8H")
        high.forEach { (p, g) -> shift(p.first, p.second); assertEquals(g, s.gear) }
    }
    @Test fun `el rango espera al neutral`() {
        shift(.82f, .9f); s.toggleRange()
        assertTrue(s.waiting); assertEquals("4L", s.gear); assertEquals(0, s.buttons() and bit(Btn.RANGE))
        shift(.5f, .1f)
        assertFalse(s.waiting); assertEquals("5L", s.gear); assertEquals(bit(Btn.G1) or bit(Btn.RANGE), s.buttons())
    }
    @Test fun `un salto rapido entre marchas opuestas pasa por neutral`() {
        shift(.5f, .1f); s.toggleRange(); s.move(.5f, .9f)
        assertEquals("6L", s.gear)
    }
    @Test fun `el splitter cambia con marcha puesta`() { shift(.5f, .1f); s.toggleSplit(); assertEquals("1H", s.gear) }
    @Test fun `no entra marcha entre columnas`() { s.move(.34f, .5f); s.move(.34f, .1f); assertEquals("N", s.gear) }
    @Test fun `LO no existe en rango alto`() { s.toggleRange(); shift(.18f, .9f); assertEquals("N", s.gear); assertEquals(bit(Btn.RANGE), s.buttons()) }
    @Test fun `soltar en neutral centra la palanca`() { s.move(.7f, .5f); s.release(); assertEquals(.5f, s.x, 0f) }

    @Test fun `volante cruza el corte de 180 grados y tiene tope`() {
        val w = Wheel(); w.grab(170f); w.move(-170f); assertEquals(20f, w.angle, .01f)
        repeat(20) { w.move(-170f + 90f * (it + 1) - 360f * (((it + 1) * 90 + 10) / 360)) }
        assertEquals(270f, w.angle, .01f)
    }
    @Test fun `volante vuelve al centro al soltar y no antes`() {
        for ((fast, left) in listOf(false to 55f, true to 30f)) {
            val w = Wheel(fast = fast); w.grab(0f); w.move(90f); w.tick(1f); assertEquals("agarrado no vuelve", 90f, w.angle, 0f)
            w.release(); w.tick(.05f); assertEquals(left, w.angle, .01f); w.tick(.1f); assertEquals(0f, w.angle, 0f)
            w.grab(0f); w.move(-90f); w.release(); w.tick(.05f); assertEquals(-left, w.angle, .01f); w.tick(.1f); assertEquals(0f, w.angle, 0f)
        }
    }
    /** Gira como un dedo, de 10 en 10 grados. */
    private fun Wheel.spin(deg: Int) { var at = 0f; grab(0f); repeat(kotlin.math.abs(deg) / 10) { at += if (deg > 0) 10 else -10; move(((at + 180).mod(360f)) - 180) } }
    private fun axis(f: ByteArray) = java.nio.ByteBuffer.wrap(f).getShort(8).toInt() and 0xFFFF
    @Test fun `tope y centro en los cuatro giros, con los dos regresos`() {
        for (turn in Wheel.TURNS) for (fast in listOf(false, true)) for (side in listOf(1, -1)) {
            val c = Cab(turn = turn, fast = fast); val w = c.wheel; val end = turn / 2f; val name = "$turn $fast $side"
            assertEquals(name, 32768, axis(c.frame(16)))
            w.spin(side * (turn / 4 / 10 * 10)); assertEquals("el dibujo gira lo que el dedo", side * (turn / 4 / 10 * 10f), w.angle, .01f)
            assertEquals(name, 32767.5f + side * w.angle * side / end * 32767.5f, axis(c.frame(0)).toFloat(), 1f); w.release()
            while (!w.resting) w.tick(.016f)
            w.spin(side * (turn / 2 + 90)); assertEquals(name, side * end, w.angle, 0f); assertEquals("100 % del eje", if (side > 0) 65535 else 0, axis(c.frame(16)))
            w.release(); val need = end / (if (fast) 1200f else 700f); var t = 0f
            while (!w.resting) { w.tick(.01f); t += .01f }
            assertEquals(name, need, t, .011f); assertEquals(name, 32768, axis(c.frame(16)))
        }
    }
    @Test fun `el giro y el regreso solo cambian con el volante suelto y centrado`() {
        val c = Cab(); val w = c.wheel; assertEquals(540, w.turn); assertFalse(w.fast); assertEquals(700f, w.speed, 0f)
        w.grab(0f); assertNotNull("agarrado en el centro", c.setWheel(turn = 900)); w.move(90f); assertNotNull(c.setWheel(fast = true))
        w.release(); assertNotNull("suelto pero girado", c.setWheel(turn = 900)); assertEquals(540, w.turn); assertFalse(w.fast)
        w.tick(1f); assertNull(c.setWheel(turn = 900)); assertNull(c.setWheel(fast = true)); assertEquals(900, w.turn); assertEquals(1200f, w.speed, 0f); assertFalse(w.set(turn = 500))
        for (bad in listOf(0, 450, -540)) assertEquals("guardado dañado", 540, Cab(turn = bad).wheel.turn)
    }
    @Test fun `pulsos dobles se distinguen`() {
        val p = Pulses(); p.press(Btn.JAKE_UP, 2)
        val seen = (1..40).map { p.tick(16) != Mask() }
        assertEquals(2, seen.zipWithNext().count { (a, b) -> a && !b }); assertEquals(Mask(), p.tick(16))
    }
    @Test fun `paquete exacto`() {
        val b = Packet.encode(258, 0f, 1f, 0f, .5f, bit(32) or bit(1))
        assertArrayEquals(byteArrayOf(67, 49, 56, 1, 0, 0, 1, 2, -128, 0, -1, -1, 0, 0, -128, 0, -128, 0, 0, 1), b)
        assertEquals(0xFF.toByte(), Packet.encode(0, 450f, 0f, 0f, 0f, 0)[8])
    }
}
