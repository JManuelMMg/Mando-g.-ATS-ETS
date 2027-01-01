package com.cabina18

import org.junit.Assert.*
import org.junit.Test

class GearboxTest {
    private fun raiden(n: Int) = Model.RAIDEN.first { it.number == "$n" }
    private fun Cab.up() = shift(true)
    private fun Cab.down() = shift(false)
    private fun buttons(f: ByteArray) = java.nio.ByteBuffer.wrap(f).getInt(16)

    /** Botones que ve el juego, en orden: cada vez que uno pasa de suelto a pisado. */
    private fun Cab.presses(frames: Int = 2000): List<Int> {
        val out = mutableListOf<Int>(); var old = 0
        repeat(frames) { val b = buttons(frame(16)); for (n in 1..32) if (b and bit(n) != 0 && old and bit(n) == 0) out += n; old = b }
        return out
    }

    private fun walk(c: Choice) {
        val m = c.model!!; val cab = Cab(c)
        assertEquals("N", cab.gear)
        for (g in m.forward) { cab.up(); assertEquals(g, cab.gear) }
        cab.up(); assertEquals("pasó del tope", m.forward.last(), cab.gear)
        for (g in m.forward.dropLast(1).reversed() + "N" + m.reverse) { cab.down(); assertEquals(g, cab.gear) }
        cab.down(); assertEquals("pasó del tope", m.reverse.last(), cab.gear)
        for (g in m.reverse.dropLast(1).reversed() + "N") { cab.up(); assertEquals(g, cab.gear) }
        // Ningún cambio se pierde, y en los topes no se manda nada.
        val f = m.forward.size; val r = m.reverse.size
        assertEquals(List(f) { 31 } + List(f + r) { 32 } + List(r) { 31 }, cab.presses())
    }
    @Test fun `secuencial y otras, todas las marchas de cada modelo`() {
        Model.RAIDEN.forEach { walk(Choice(Box.SEQUENTIAL, it)) }; Model.OTHERS.forEach { walk(Choice(Box.OTHER, it)) }
    }
    @Test fun `cantidades y nombres de los modelos`() {
        assertEquals(listOf("5" to "6/1", "6" to "6/2", "10" to "10/1", "12" to "12/2", "13" to "13/1", "15" to "15/1", "18" to "18/1", "21" to "21/2", "22" to "22/1"),
            Model.RAIDEN.map { it.number to "${it.forward.size}/${it.reverse.size}" })
        assertEquals("L21", raiden(21).forward.last()); assertEquals(listOf("RL", "RH"), raiden(21).reverse); assertEquals(listOf("R"), raiden(22).reverse)
        assertEquals(listOf("EATON 9" to "9/2", "EATON 11" to "11/3", "EATON 15" to "15/3", "MAXITORQUE 5" to "5/1", "MAXITORQUE 6" to "6/5", "MAXITORQUE 10" to "10/5", "MAXITORQUE 12" to "12/5"),
            Model.OTHERS.map { it.id to "${it.forward.size}/${it.reverse.size}" })
        assertEquals("21", Choice(Box.SEQUENTIAL).model!!.number)
    }

    @Test fun `N queda despues de los cambios pendientes y mantenerlo los olvida`() {
        val a = Cab(Choice(Box.SEQUENTIAL)); repeat(3) { a.up() }; a.neutral(); a.up()
        assertEquals("L1", a.gear); assertEquals(listOf(31, 31, 31, 2, 31), a.presses())
        val b = Cab(Choice(Box.SEQUENTIAL)); repeat(9) { b.up() }; b.frame(16); b.resync()
        assertEquals("N", b.gear); assertEquals(listOf(31, 2), b.presses())
    }
    @Test fun `los cambios nunca se pisan entre si`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); c.up(); c.down(); c.down(); c.neutral(); c.up()
        repeat(200) { assertTrue(Integer.bitCount(buttons(c.frame(16))) <= 1) }
    }
    @Test fun `pausar a mitad de un pulso no lo repite al volver`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); c.up(); c.up(); c.frame(16)
        assertEquals(bit(31), buttons(c.lastFrame())); assertEquals(listOf(31), c.presses())
    }
    @Test fun `un empujon es un solo cambio`() {
        val l = PushLever()
        assertEquals(listOf(0, 1, 0, 0, 0, 0), listOf(-.3f, -.6f, -1f, -.45f, -.55f, -.9f).map(l::move))
        assertEquals(0, l.move(-.1f)); assertEquals(1, l.move(-.7f)); assertEquals("salto de arriba abajo", -1, l.move(.8f))
        l.release(); assertEquals(0f, l.y, 0f); assertEquals(-1, l.move(1f))
    }

    @Test fun `automatica manda R, N, D y manual sin inventar la marcha`() {
        val c = Cab(Choice(Box.AUTOMATIC)); assertEquals("N", c.gear)
        c.select("D"); c.manual(true); c.manual(true); c.manual(false); assertEquals("D", c.gear)
        c.select("N"); c.select("R"); assertEquals("R", c.gear)
        assertEquals(listOf(3, 31, 31, 32, 2, 1), c.presses())
    }

    private fun Shifter.go(button: Int) { move(x, .5f); val cx = Shifter.COLS[(button - 1) / 2]; move(cx, .5f); move(cx, if (button % 2 == 1) .1f else .9f); release() }
    private fun Shifter.home() { move(x, .5f); release() }

    @Test fun `eaton 10`() {
        val s = Shifter(Box.EATON10)
        listOf("RL", "1", "2", "3", "4", "5").forEachIndexed { i, g -> s.go(i + 1); assertEquals(g, s.gear); assertEquals(bit(i + 1), s.buttons()) }
        s.toggleRange(); assertEquals("espera al neutral", "5", s.gear); assertTrue(s.waiting); s.toggleSplit()
        listOf("RH", "6", "7", "8", "9", "10").forEachIndexed { i, g -> s.go(i + 1); assertEquals(g, s.gear); assertEquals(bit(i + 1) or bit(7), s.buttons()) }
    }
    @Test fun `eaton 13 solo divide de 5 a 8`() {
        val s = Shifter(Box.EATON13)
        listOf("RL", "L", "1", "2", "3", "4").forEachIndexed { i, g -> s.go(i + 1); s.toggleSplit(); assertFalse(s.splitActive); assertEquals(g, s.gear); assertEquals(bit(i + 1), s.buttons()) }
        s.toggleRange(); assertEquals("4", s.gear)
        for (b in 3..6) { s.go(b); assertEquals("${b + 2}L", s.gear); s.toggleSplit(); assertEquals("${b + 2}H", s.gear); assertEquals(bit(b) or bit(7) or bit(8), s.buttons()); s.toggleSplit() }
        s.toggleSplit(); s.go(1); assertEquals("RH", s.gear); assertEquals(bit(1) or bit(7), s.buttons())
        s.go(2); assertEquals("L no existe en rango alto", "N", s.gear)
        s.home(); s.toggleRange(); s.toggleRange(); s.go(3); assertEquals("el rango bajo devuelve el splitter a L", "5L", s.gear)
    }

    @Test fun `cambiar de caja solo suelto y en neutral`() {
        val c = Cab(); c.gas = .1f
        assertNotNull(c.choose(Choice(Box.AUTOMATIC))); assertEquals(Box.EATON18, c.choice.box); c.gas = 0f
        c.shifter.toggleRange(); c.shifter.go(2); assertEquals("N", c.gear); assertNotNull("palanca fuera de neutral", c.choose(Choice(Box.AUTOMATIC)))
        c.shifter.home(); c.shifter.toggleSplit(); c.held.add(Btn.HORN); c.toggle(Btn.LIGHTS); c.brake = 1f
        assertNull(c.choose(Choice(Box.SEQUENTIAL)))
        assertEquals("N", c.gear); assertEquals(0, buttons(c.frame(16))); assertEquals(0f, c.brake, 0f)
        c.up(); assertNotNull(c.choose(Choice.FACTORY)); c.neutral()
        assertNull(c.choose(Choice.FACTORY)); assertEquals(emptyList<Int>(), c.presses(100)); assertFalse(c.shifter.high)
        c.choose(Choice(Box.AUTOMATIC)); c.select("D"); assertNotNull(c.choose(Choice.FACTORY))
    }
    @Test fun `la eleccion se guarda y lo dañado vuelve a fabrica`() {
        val all = Box.entries.flatMap { b -> if (b.isSequence) b.models.map { Choice(b, it) } else listOf(Choice(b)) }
        all.forEach { assertEquals(it, Choice.load(it.save())); assertTrue(it.save(), it.model === Choice.load(it.save()).model) }
        listOf(null, "", "9", "1", "1:RAIDEN 7", "x:y", "6:RAIDEN 21").forEach { assertEquals(Choice.FACTORY, Choice.load(it)) }
    }
    /** Los mismos bytes están en pc/protocol_test.go. */
    @Test fun `paquete version 2 exacto`() {
        val b = Packet.encode2(258, 0f, 1f, 0f, .5f, bit(32) or bit(1), 1, "L21")
        assertArrayEquals(byteArrayOf(67, 49, 56, 2, 0, 0, 1, 2, -128, 0, -1, -1, 0, 0, -128, 0, -128, 0, 0, 1, 1, 76, 50, 49, 0), b)
        assertArrayEquals(byteArrayOf(5, 76, 79, 0xB7.toByte(), 76), Packet.encode2(0, 0f, 0f, 0f, 0f, 0, 5, "LO·L").copyOfRange(20, 25))
    }
    @Test fun `todas las marchas caben en el paquete`() {
        (Model.RAIDEN + Model.OTHERS).flatMap { it.forward + it.reverse }.forEach { assertTrue(it, it.length <= 4) }
    }
}
