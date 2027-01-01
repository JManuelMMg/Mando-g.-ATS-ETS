package com.cabina18

import org.junit.Assert.*
import org.junit.Test

/** Los 128 botones: máscara, pulsos y paquete. */
class ButtonsTest {
    /** Los mismos bytes están en pc/botones_test.go. */
    @Test fun `paquete version 4 exacto`() {
        val b = Packet.encode4(258, 0f, 1f, 0f, .5f, Mask(31, 33, 66, 128), Mask(13, 39), 1, 8, true, 3, 5, 2, 1, "L21")
        assertArrayEquals(byteArrayOf(67, 49, 56, 4, 0, 0, 1, 2, -128, 0, -1, -1, 0, 0, -128, 0,
            64, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 2, -128, 0, 0, 0,
            0, 0, 16, 0, 0, 0, 0, 64, 0, 0, 0, 0, 0, 0, 0, 0,
            1, 8, 1, 3, 5, 2, 1, 76, 50, 49, 0), b)
    }
    /** Los mismos bytes están en pc/botones_test.go. */
    @Test fun `paquete version 5 exacto`() {
        val b = Cab(turn = 720, fast = true).frame(16)
        assertEquals(Packet.SIZE5, b.size); assertEquals(listOf<Byte>(5, 78, 0, 0, 0, 72, 1), listOf(b[3]) + b.slice(55..60))
        for (t in Wheel.TURNS) assertEquals(t / 10, Cab(turn = t).frame(16)[59].toInt())
    }
    @Test fun `cada boton del 1 al 128 sale solo y con su numero, tocado o sostenido`() {
        for (n in 1..128) {
            assertEquals(listOf(n), Mask(n).list)
            val tapped = Cab(); tapped.pulses.press(n); assertEquals(listOf(n), pressed(tapped.frame(16)))
            val held = Cab(); held.held.add(n); assertEquals(listOf(n), pressed(held.frame(16))); held.releaseAll(); assertEquals(emptyList<Int>(), pressed(held.frame(16)))
        }
    }
}

/** Botones pisados en un paquete de la app. */
fun pressed(f: ByteArray): List<Int> = Mask().apply { for (i in 0..3) words[i] = java.nio.ByteBuffer.wrap(f).getInt(16 + 4 * i) }.list
