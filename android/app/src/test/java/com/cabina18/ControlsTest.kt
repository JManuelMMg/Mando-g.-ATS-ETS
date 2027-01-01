package com.cabina18

import org.junit.Assert.*
import org.junit.Test

class ControlsTest {
    private val s = Shifter()
    /** Lleva el dedo como una persona: neutral, columna, marcha. */
    private fun shift(x: Float, y: Float) { s.move(s.x, .5f); s.move(x, .5f); s.move(x, y); s.release() }

    @Test fun `todas las marchas de la placa`() {
        val low = mapOf((.18f to .1f) to "R·L", (.18f to .9f) to "LO·L", (.5f to .1f) to "1L", (.5f to .9f) to "2L", (.82f to .1f) to "3L", (.82f to .9f) to "4L")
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
        assertEquals(450f, w.angle, .01f)
    }
    @Test fun `volante vuelve al centro al soltar y no antes`() {
        val w = Wheel(); w.grab(0f); w.move(90f); w.tick(1f); assertEquals(90f, w.angle, 0f)
        w.release(); w.tick(.05f); assertEquals(30f, w.angle, .01f); w.tick(.05f); assertEquals(0f, w.angle, 0f)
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
