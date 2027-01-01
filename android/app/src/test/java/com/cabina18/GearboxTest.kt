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
        assertEquals(listOf("5" to "6/1", "6" to "6/2", "10" to "10/1", "12" to "12/2", "13" to "13/1", "15" to "15/1", "18" to "18/1", "21" to "21/2", "22" to "22/1", "18 + RET" to "20/1"),
            Model.RAIDEN.map { it.number to "${it.forward.size}/${it.reverse.size}" })
        assertEquals("L21", raiden(21).forward.last()); assertEquals(listOf("RL", "RH"), raiden(21).reverse); assertEquals(listOf("R"), raiden(22).reverse)
        assertEquals(listOf("EATON 9" to "9/2", "EATON 11" to "11/3", "EATON 15" to "15/3", "MAXITORQUE 5" to "5/1", "MAXITORQUE 6" to "6/5", "MAXITORQUE 10" to "10/5", "MAXITORQUE 12" to "12/5", "EATON 8LL" to "10/3", "FULLER RT 18" to "18/2",
            "MACK T-306" to "6/1", "MACK T-309" to "9/2", "MACK T-310" to "10/2", "MACK T-313" to "13/2", "MACK T-318" to "18/3"),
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
        val c = Cab(Choice(Box.SEQUENTIAL), setOf(Box.SEQUENTIAL)); c.up(); c.up(); c.frame(16)
        assertEquals(bit(31), buttons(c.lastFrame())); assertEquals(listOf(31), c.presses())
    }
    @Test fun `pausar con la H de la 21 cruzando neutral la deja en N`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); val g = c.grid!!
        g.move(.38f, .5f); g.move(.38f, .8f); c.followGrid(); assertEquals("L5", c.gear); assertEquals(List(5) { 31 }, c.presses())
        c.releaseAll(); assertEquals("con la marcha puesta se queda", "L5", c.gear); assertEquals(emptyList<Int>(), c.presses())
        g.move(.38f, .5f); c.lastFrame(); assertEquals("N", c.gear); assertEquals(listOf(2), c.presses())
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
        val all = Box.entries.flatMap { b -> b.models.map { Choice(b, it) } + Choice(b) }
        all.forEach { assertEquals(it, Choice.load(it.save())); assertTrue(it.save(), it.model === Choice.load(it.save()).model) }
        assertEquals("un modelo de automática que ya no está", Choice(Box.AUTOMATIC), Choice.load("2:ALLISON 99"))
        listOf(null, "", "9", "1", "1:RAIDEN 7", "x:y", "6:RAIDEN 21").forEach { assertEquals(Choice.FACTORY, Choice.load(it)) }
    }
    /** Los mismos bytes están en pc/protocol_test.go. */
    @Test fun `paquete version 2 exacto`() {
        val b = Packet.encode2(258, 0f, 1f, 0f, .5f, bit(32) or bit(1), 1, "L21")
        assertArrayEquals(byteArrayOf(67, 49, 56, 2, 0, 0, 1, 2, -128, 0, -1, -1, 0, 0, -128, 0, -128, 0, 0, 1, 1, 76, 50, 49, 0), b)
        assertArrayEquals(byteArrayOf(5, 76, 79, 0xB7.toByte(), 76), Packet.encode2(0, 0f, 0f, 0f, 0f, 0, 5, "LO·L").copyOfRange(20, 25))
    }
    private fun walk(cab: Cab, forward: List<String>, reverse: List<String>) {
        for (g in forward + forward.last()) { cab.up(); assertEquals(g, cab.gear) }
        for (g in forward.dropLast(1).reversed() + "N" + reverse + reverse.last()) { cab.down(); assertEquals(g, cab.gear) }
        cab.neutral(); assertEquals("N", cab.gear)
        // Solo 31, 32 y 2, sin perder ninguno.
        assertEquals(List(forward.size) { 31 } + List(forward.size + reverse.size) { 32 } + 2, cab.presses())
    }
    @Test fun `modo secuencial de las H, marchas, limites y solo botones 31, 32 y 2`() {
        walk(Cab(Choice(Box.EATON10), setOf(Box.EATON10)), (1..10).map { "$it" }, listOf("RL", "RH"))
        walk(Cab(Choice(Box.EATON13), setOf(Box.EATON13)), "L 1 2 3 4 5L 5H 6L 6H 7L 7H 8L 8H".split(" "), listOf("RL", "RH"))
        walk(Cab(Choice(Box.EATON18), setOf(Box.EATON18)), "LL LH 1L 1H 2L 2H 3L 3H 4L 4H 5L 5H 6L 6H 7L 7H 8L 8H".split(" "), "R1L R1H R2L R2H".split(" "))
    }
    @Test fun `en secuencial la H no manda nada aunque se mueva`() {
        for (b in listOf(Box.EATON10, Box.EATON13, Box.EATON18)) {
            val c = Cab(Choice(b), setOf(b)); c.shifter.toggleRange(); c.shifter.toggleSplit(); c.shifter.go(4)
            assertEquals(0, buttons(c.frame(16)))
        }
    }
    @Test fun `automatica en secuencial muestra M y no un numero`() {
        val c = Cab(Choice(Box.AUTOMATIC), setOf(Box.AUTOMATIC)); assertEquals("N", c.gear)
        c.up(); c.up(); c.down(); assertEquals("M", c.gear); assertNotNull(c.toggleMode()); c.resync(); assertEquals("N", c.gear)
        assertEquals(listOf(2), c.presses())
    }
    @Test fun `cambiar de modo borra lo pendiente y lo sostenido`() {
        val c = Cab(); c.shifter.toggleRange(); c.shifter.toggleSplit(); c.held.add(Btn.HORN); c.toggle(Btn.LIGHTS)
        assertNull(c.toggleMode()); assertEquals(emptyList<Int>(), c.presses(100)); c.up(); c.neutral()
        assertNull(c.toggleMode()); assertEquals(emptyList<Int>(), c.presses(100)); assertFalse(c.shifter.high)
        c.shifter.go(3); assertNotNull(c.toggleMode()); assertFalse(c.sequential)
    }
    @Test fun `los modos guardados, y lo dañado vuelve a palanca`() {
        assertEquals(setOf(Box.SEQUENTIAL, Box.EATON18), Modes.load(Modes.save(setOf(Box.EATON18, Box.SEQUENTIAL))))
        listOf(null, "", "9", "x,,").forEach { assertEquals(emptySet<Box>(), Modes.load(it)) }
    }
    @Test fun `los grupos de la placa cubren todas las marchas`() {
        (Model.RAIDEN + Model.AUTOMATICS + Model.OTHERS).forEach { assertEquals(it.id, it.forward.size, it.groups.sumOf { g -> g.second }) }
        assertEquals(listOf("BAJAS" to 7, "MEDIAS" to 7, "ALTAS" to 7), raiden(21).groups)
    }
    @Test fun `cada marcha secuencial cae en su casilla de la H`() {
        fun cells(b: Box) = b.steps!!.first.joinToString(" ") { g -> b.place(g)!!.let { "${it.first}${if (it.second) "+" else ""}" } }
        assertEquals("2 3 4 5 6 2+ 3+ 4+ 5+ 6+", cells(Box.EATON10)); assertEquals("2 3 4 5 6 3+ 3+ 4+ 4+ 5+ 5+ 6+ 6+", cells(Box.EATON13))
        assertEquals("2 2 3 3 4 4 5 5 6 6 3+ 3+ 4+ 4+ 5+ 5+ 6+ 6+", cells(Box.EATON18))
        assertEquals(listOf(1 to false, 1 to false, 1 to true, 1 to true), Box.EATON18.steps!!.second.map { Box.EATON18.place(it) }); assertNull(Box.EATON18.place("N"))
    }
    /** Los mismos bytes están en pc/cajas_test.go. */
    @Test fun `paquete version 3 exacto`() {
        val b = Packet.encode3(258, 0f, 1f, 0f, .5f, bit(31), 1, 8, true, "L21")
        assertArrayEquals(byteArrayOf(67, 49, 56, 3, 0, 0, 1, 2, -128, 0, -1, -1, 0, 0, -128, 0, 64, 0, 0, 0, 1, 8, 1, 76, 50, 49, 0), b)
        val f = Cab(Choice(Box.SEQUENTIAL)).frame(16); assertEquals(Packet.SIZE5, f.size); assertEquals(listOf<Byte>(5, 1, 8, 0, 'N'.code.toByte()), listOf(f[3], f[48], f[49], f[50], f[55]))
    }
    /** Un paquete real por cada marcha de cada caja y modo; pc/cajas_test.go los lee con PAQUETES. */
    @Test fun `paquetes de todas las marchas para la PC`() {
        val out = java.io.ByteArrayOutputStream()
        for (b in Box.entries) for (m in if (b.isSequence) b.models else b.models + null) for (seq in listOf(false, true)) {
            fun cab() = Cab(Choice(b, m), if (seq) setOf(b) else emptySet())
            fun Cab.put() = repeat(3) { out.write(frame(150)) }
            if (b.isSequence || cab().stepped) { val c = cab(); repeat(30) { c.up(); c.put() }; repeat(40) { c.down(); c.put() }; c.neutral(); c.put() }
            else if (b == Box.AUTOMATIC) { val c = cab(); for (g in listOf("R", "N", "D")) { c.select(g); c.put() }; c.manual(true); c.put() }
            else for (high in listOf(false, true)) for (split in listOf(false, true)) for (slot in 1..6) {
                val c = cab(); if (high) c.shifter.toggleRange(); c.shifter.go(slot); if (split) c.shifter.toggleSplit(); c.put()
            }
        }
        // Cada nivel de retardador y cada página.
        for (b in Box.entries) for (m in b.models + null) for (n in Choice(b, m).retarders) {
            val c = Cab(Choice(b, m), versions = mapOf(Choice(b, m).save() to n)); assertEquals(n, c.maxRetarder)
            for (to in 0..n) { c.setRetarder(to); c.page = Page.entries[to % 6]; repeat(3) { out.write(c.frame(150)) } }
        }
        // Cada giro del volante, con los dos regresos y en los dos topes.
        for (t in Wheel.TURNS) for (fast in listOf(false, true)) for (d in listOf(0f, 170f, -170f)) {
            val c = Cab(turn = t, fast = fast); c.page = Page.GAME; c.wheel.grab(0f); var at = 0f; repeat(if (d == 0f) 0 else 4) { at += d; c.wheel.move((at + 180).mod(360f) - 180) }; out.write(c.frame(150))
        }
        assertEquals(0, out.size() % Packet.SIZE5)
        java.io.File("build/paquetes.bin").apply { parentFile!!.mkdirs(); writeBytes(out.toByteArray()) }
    }
    @Test fun `todas las marchas caben en el paquete`() {
        (Model.RAIDEN + Model.AUTOMATICS + Model.OTHERS).flatMap { it.forward + it.reverse }.forEach { assertTrue(it, it.length <= 4) }
    }
}
