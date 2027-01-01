package com.cabina18

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View.MeasureSpec
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.io.File

/** Placas de las cajas y el modo PALANCA / SECUENCIAL, tocando la pantalla. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlatesTest {
    private lateinit var v: CabinView
    private var k = 2f; private var oy = 0f

    @Before fun setup() { ShadowChoreographer.setPaused(true) }
    private fun show(c: Cab, w: Int = 1830, h: Int = 824) {
        v = CabinView(Robolectric.buildActivity(android.app.Activity::class.java).get(), c); v.connected = true; size(w, h)
    }
    private fun size(w: Int, h: Int) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)); v.layout(0, 0, w, h)
        k = minOf(w / 915f, h / 412f); oy = (h - 412 * k) / 2
    }
    /** Las medidas son las de la placa entera; con retardador se dibuja más chica. */
    private fun touch(a: Int, x0: Float, y0: Float) {
        val c = CabinView::class.java.getDeclaredField("cab").apply { isAccessible = true }.get(v) as Cab; val small = c.maxRetarder > 0 && x0 > 406
        val x = if (small) 407 + (x0 - 407) * .836f else x0; val y = if (small) 17 + (y0 - 17) * .836f else y0
        v.onTouchEvent(MotionEvent.obtain(0, 0, a, x * k, y * k + oy, 0))
    }
    private fun tap(x: Float, y: Float) { touch(MotionEvent.ACTION_DOWN, x, y); touch(MotionEvent.ACTION_UP, x, y) }
    private fun shot(name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots/placas").mkdirs(); File("build/shots/placas/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    /** Lleva la palanca en H de una Raiden a una casilla, desde 1, como un dedo: columna, neutral y marcha. */
    private fun gear(slot: Int) {
        val g = (CabinView::class.java.getDeclaredField("cab").apply { isAccessible = true }.get(v) as Cab).grid!!
        val x = 408 + g.columns[(slot - 1) / 2] * 329; val end = if (slot % 2 == 1) 150f else 300f
        touch(MotionEvent.ACTION_DOWN, 408 + g.x * 329, 128 + g.y * 216); touch(MotionEvent.ACTION_MOVE, 408 + g.x * 329, 236f)
        touch(MotionEvent.ACTION_MOVE, x, 236f); touch(MotionEvent.ACTION_MOVE, x, end); touch(MotionEvent.ACTION_UP, x, end)
    }
    private fun all() = Box.entries.flatMap { b -> b.models.map { Choice(b, it) } + if (b.isSequence) emptyList() else listOf(Choice(b)) }
    private fun name(c: Choice) = if (c.model == null) "${c.box.id}" else "${c.box.id}-${c.model!!.id.replace(Regex("[^A-Za-z0-9]+"), "-").lowercase()}"

    @Test fun `capturas de todas las cajas en los dos modos`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); show(c)
            if (c.stepped) { repeat(if (ch.box == Box.AUTOMATIC) 1 else (ch.model?.forward ?: ch.box.steps!!.first).size * 3 / 7) { tap(680f, if (ch.box == Box.AUTOMATIC && ch.model != null) 235f else 140f) } }
            else if (ch.box == Box.AUTOMATIC) if (ch.model == null) tap(465f, 326f) else tap(566f, 250f)
            else if (c.grid != null) { val m = ch.model!!; tap(700f, 50f); gear((2..m.slots).first { s -> m.at(s, c.grid!!.range) != 0 && s > 2 }); assertNotEquals("N", c.gear) }
            assertTrue(name(ch), c.gear != "N" || ch.box.isH && !seq)
            val n = name(ch) + if (seq) "-secuencial" else "-palanca"
            c.setRetarder((c.maxRetarder + 1) / 2); shot(n); size(1280, 720); shot("angosto-$n")
        }
        // Las H también pueden llevar retardador, según la versión.
        for (b in listOf(Box.EATON10, Box.EATON13, Box.EATON18)) for (seq in listOf(false, true)) {
            val n = Choice(b).retarders.max(); val c = Cab(Choice(b), if (seq) setOf(b) else emptySet(), mapOf(Choice(b).save() to n)); show(c); c.setRetarder(2)
            shot("${b.id}-ret-$seq"); size(1280, 720); shot("angosto-${b.id}-ret-$seq")
        }
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c); shot("neutral"); gear(1); shot("reversa")
        show(c); gear(3); tap(700f, 50f); shot("espera")
    }

    @Test fun `el interruptor cambia el modo de cada caja y se guarda`() {
        val saved = mutableListOf<String>(); val c = Cab()
        v = CabinView(Robolectric.buildActivity(android.app.Activity::class.java).get(), c, {}) { saved += Modes.save(c.modes) }; size(1830, 824)
        tap(358f, 375f); assertTrue(c.sequential)
        assertNull(c.choose(Choice(Box.SEQUENTIAL))); assertFalse("cada caja guarda el suyo", c.sequential)
        // La Raiden lo lleva dentro de la placa; tocar el que ya está puesto no hace nada.
        tap(358f, 375f); tap(490f, 366f); assertFalse(c.sequential); tap(650f, 366f); assertTrue(c.sequential); tap(650f, 366f); assertEquals(listOf("5", "1,5"), saved)
        tap(490f, 366f); assertFalse(c.sequential); assertEquals("5", saved.last()); tap(650f, 366f)
        c.choose(Choice.FACTORY); assertTrue(c.sequential); tap(358f, 375f); assertEquals("1", saved.last())
    }
    @Test fun `el modo no cambia con marcha o gas`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c)
        gear(2); assertEquals("L1", c.gear); tap(650f, 366f); assertFalse(c.sequential); assertTrue("neutral" in v.notice && "modo" in v.notice)
        toNeutral(); assertEquals("N", c.gear); c.gas = .2f; tap(650f, 366f); assertFalse(c.sequential); assertTrue("gas" in v.notice)
        c.gas = 0f; tap(650f, 366f); assertTrue(c.sequential)
    }
    private fun toNeutral() { touch(MotionEvent.ACTION_DOWN, 454f, 264f); touch(MotionEvent.ACTION_MOVE, 454f, 236f); touch(MotionEvent.ACTION_UP, 454f, 236f) }
    private fun split(high: Boolean) = tap(440f, if (high) 60f else 105f)
    private fun range(high: Boolean) = tap(610f, if (high) 60f else 105f)
    @Test fun `la Raiden 21 se maneja como la Eaton 18, con rango y splitter`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c)
        val up = 31; val down = 32; val n = 2
        gear(2); assertEquals("L1", c.gear); assertEquals(listOf(up), presses(c))
        split(true); assertEquals("el splitter cambia al momento", "L2", c.gear); assertEquals(listOf(up), presses(c))
        split(true); assertEquals("tocar la puesta no hace nada", emptyList<Int>(), presses(c))
        split(false); assertEquals("L1", c.gear); assertEquals(listOf(down), presses(c)); split(true); presses(c)
        gear(3); assertEquals("L4", c.gear); assertEquals("salta la que falta", listOf(up, up), presses(c))
        split(false); gear(7); assertEquals("L11", c.gear); presses(c)
        // El rango se prepara con la marcha puesta y entra al pasar por neutral.
        range(true); assertEquals("L11", c.gear); assertEquals(emptyList<Int>(), presses(c)); split(true); assertEquals("L12", c.gear); presses(c)
        split(false); gear(2); assertEquals("L13", c.gear); assertEquals(listOf(down) + listOf(up, up), presses(c))
        gear(6); assertEquals("L21", c.gear); presses(c); split(true); assertEquals("la 21 no tiene par", "L21", c.gear); assertEquals(emptyList<Int>(), presses(c)); shot("l21")
        gear(7); assertEquals("casilla vacía en HI", "N", c.gear); assertEquals(listOf(n), presses(c))
        gear(1); assertEquals("RH", c.gear); assertEquals(listOf(down, down), presses(c)); range(false); gear(1); assertEquals("RL", c.gear)
    }
    @Test fun `la PC recibe el rango y el splitter de la Raiden sin apretar los botones 7 y 8`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c); val a = c.frame(16); split(true); range(true); val b = c.frame(16)
        assertFalse(a.contentEquals(b)); assertEquals(emptyList<Int>(), presses(c)); assertTrue(c.lit(7) && c.lit(8)); split(false); range(false); assertFalse(c.lit(7) || c.lit(8))
        val e = Cab(Choice(Box.OTHER, Model.OTHERS.first { it.id == "EATON 8LL" })); show(e); tap(700f, 50f); assertFalse(e.lit(7))
    }
    @Test fun `en la H de cada Raiden y Eaton se llega a todas las marchas`() {
        for (ch in all().filter { it.box.isSequence && it.model!!.lever }) {
            val m = ch.model!!; val seen = mutableSetOf<String>(); val back = mutableSetOf<String>()
            for (r in 0 until m.ranges) for (high in listOf(false, true)) {
                if (high && !m.splits) continue
                val c = Cab(ch); show(c); if (high) split(true)
                repeat(r) { tap(700f, 50f) }; assertEquals(r, c.grid!!.range); assertEquals(high, c.grid!!.high)
                for (s in 1..m.slots) {
                    gear(s); presses(c); val k = m.at(s, r, high)
                    assertEquals("${m.id} $s", if (k == 0) "N" else if (k > 0) m.forward[k - 1] else m.reverse[-k - 1], c.gear)
                    if (k != 0) assertTrue("$k en la placa", c.gear in m.labels(s, high))
                    if (k > 0) seen += c.gear else if (k < 0) back += c.gear
                }
                // Una casilla que no está dibujada no existe: la palanca se queda en neutral.
                if (m.slots % 2 == 1) { gear(m.slots + 1); assertEquals(m.id, "N", c.gear) }
                if (r == m.ranges - 1) { gear(m.slots - 1); shot("h-${name(ch)}") }
            }
            assertEquals(m.forward.toSet(), seen); assertEquals(m.id, m.reverse.toSet(), back)
        }
    }
    @Test fun `cada Raiden reparte sus marchas en pares y rangos`() {
        fun n(m: Model, r: Int) = (2..m.slots).flatMap { listOf(m.at(it, r), m.at(it, r, true)) }.filter { it > 0 }.toSet().size
        assertEquals(listOf("5:6", "6:6", "10:6+4", "12:6+6", "13:8+5", "15:8+7", "18:10+8", "21:12+9", "22:12+10", "18 + RET:10+10"),
            Model.RAIDEN.map { m -> "${m.number}:${(0 until m.ranges).joinToString("+") { "${n(m, it)}" }}" })
        val c = Cab(Choice(Box.SEQUENTIAL, Model.RAIDEN[1])); show(c)
        gear(1); assertEquals("RL", c.gear); split(true); assertEquals("RH", c.gear); gear(2); assertEquals("L2", c.gear)
    }
    @Test fun `las Eaton 9, 11 y 15 llevan splitter y rango`() {
        fun h(n: String) = Model.OTHERS.first { it.id == n }.let { m -> listOf(false, true).joinToString(" | ") { h -> (1..m.slots).joinToString(" ") { m.labels(it, h).joinToString("/") } } }
        assertEquals("RH/RL /L 5/1 7/3 | RH/RL /L 6/2 8/4", h("EATON 9"))
        assertEquals("R3/R1 /LL1 /L 5/1 7/3 | R3/R2 /LL1 /LL2 6/2 8/4", h("EATON 11"))
        assertEquals("RH/RDR /DR1 /DR3 6/DR4 8/DR5 10/4 | RH/RL /DR2 /1 7/2 9/3 10/5", h("EATON 15"))
        assertEquals("la 8LL sigue solo con rango", List(2) { "R3/R2/R1 5/1/LL 6/2/L 7/3/ 8/4/" }.joinToString(" | "), h("EATON 8LL"))
        val c = Cab(Choice(Box.OTHER, Model.OTHERS[1])); show(c); gear(1); assertEquals("R1", c.gear); assertEquals(listOf(32), presses(c))
        split(true); assertEquals("el splitter también divide la reversa", "R2", c.gear); assertEquals(listOf(32), presses(c)); range(true); gear(1); assertEquals("R3", c.gear); assertEquals(listOf(32), presses(c))
        gear(4); assertEquals("6", c.gear); assertEquals(listOf(2) + List(9) { 31 }, presses(c)); split(false); assertEquals("5", c.gear); assertEquals(listOf(32), presses(c))
        assertTrue(c.lit(7)); assertFalse(c.lit(8)); range(false); gear(2); assertEquals("LL1", c.gear); presses(c); split(true); assertEquals("no tiene par", "LL1", c.gear); assertEquals(emptyList<Int>(), presses(c))
    }
    @Test fun `un dedo que cae en otra columna no mete la marcha de al lado`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c); gear(2); assertEquals("L1", c.gear); presses(c)
        // Toca L11, arriba a la derecha, sin arrastrar y luego con un temblor: nunca reversa.
        tap(691f, 138f); assertEquals("L1", c.gear)
        touch(MotionEvent.ACTION_DOWN, 691f, 138f); touch(MotionEvent.ACTION_MOVE, 691f, 139f); touch(MotionEvent.ACTION_MOVE, 691f, 140f); touch(MotionEvent.ACTION_UP, 691f, 140f)
        assertEquals("L11", c.gear); assertFalse(2 in presses(c))
    }
    @Test fun `tocar una marcha de la placa no salta a ella`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); if (!c.stepped && c.grid == null || seq && ch.box.isSequence) continue
            val auto = ch.box == Box.AUTOMATIC && ch.model != null
            show(c); for (x in 416..(if (c.grid != null) 730 else 576) step 10) for (y in (if (c.grid == null) 45 else 105)..(if (c.grid != null) 340 else if (auto) 275 else 290) step 15) tap(x.toFloat(), y.toFloat())
            assertEquals("N", c.gear); repeat(50) { assertEquals(0, java.nio.ByteBuffer.wrap(c.frame(16)).getInt(16)) }
        }
    }
    @Test fun `mantener N empareja en todas las de subir y bajar`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); if (!c.stepped && c.grid == null) continue
            val auto = ch.box == Box.AUTOMATIC && ch.model != null; show(c) // puesta en pantalla: sin eso Android no cuenta el tiempo del toque
            Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(v)
            org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS); size(1830, 824)
            if (c.grid != null) { gear(3); toNeutral(); assertEquals("N", c.gear) } else { tap(680f, if (auto) 235f else 140f); assertNotEquals("N", c.gear); c.shift(true) }
            val lever = ch.box.isSequence && ch.model!!.lever
            val nx = if (lever) 580f else 455f; val ny = if (c.grid != null) 236f else if (lever) 305f else 340f
            touch(MotionEvent.ACTION_DOWN, nx, ny)
            org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS)
            assertEquals(name(ch), "Caja emparejada en N", v.notice); touch(MotionEvent.ACTION_UP, nx, ny)
            assertEquals("N", c.gear); assertEquals(listOf(2), presses(c))
        }
    }
    @Test fun `el selector automatico se arrastra como palanca`() {
        val c = Cab(Choice(Box.AUTOMATIC)); show(c)
        touch(MotionEvent.ACTION_DOWN, 465f, 206f); touch(MotionEvent.ACTION_MOVE, 465f, 250f); assertEquals("N", c.gear)
        touch(MotionEvent.ACTION_MOVE, 465f, 300f); assertEquals("D", c.gear); touch(MotionEvent.ACTION_MOVE, 465f, 200f); touch(MotionEvent.ACTION_MOVE, 465f, 90f)
        touch(MotionEvent.ACTION_UP, 465f, 90f); assertEquals("R", c.gear)
        assertEquals(listOf(3, 2, 1), presses(c)); tap(549f, 87f); assertEquals("repite la marcha puesta", listOf(1), presses(c))
    }
    @Test fun `los selectores de la placa van directo a H, L, HI y LO`() {
        val c = Cab(); show(c); val s = { c.shifter }
        repeat(2) { tap(440f, 60f); assertTrue(s().splitHigh) }; repeat(2) { tap(440f, 105f); assertFalse(s().splitHigh) }
        repeat(2) { tap(610f, 60f); assertTrue(s().high) }; shot("selectores"); repeat(2) { tap(610f, 105f); assertFalse(s().high) }
        tap(520f, 80f); assertTrue(s().splitHigh); tap(690f, 80f); assertTrue(s().high) // el dibujo alterna
        // La de 13 solo divide en rango alto; la de 10 no tiene splitter.
        val b = Cab(Choice(Box.EATON13)); show(b); tap(440f, 60f); assertFalse(b.shifter.splitHigh); tap(610f, 60f); tap(440f, 60f); assertTrue(b.shifter.splitHigh)
        val a = Cab(Choice(Box.EATON10)); show(a); tap(440f, 60f); assertFalse(a.shifter.splitHigh); tap(610f, 60f); assertTrue(a.shifter.high)
    }
    @Test fun `el selector de rango va directo a cada rango`() {
        for (ch in all().filter { it.box.isSequence && it.model!!.lever && it.model!!.ranges > 1 }) {
            val c = Cab(ch); show(c); val n = c.grid!!.ranges
            for (i in listOf(n - 1, 0, n - 1) + (0 until n)) { tap(610f, 43f + (n - 1 - i + .5f) * 78 / n); assertEquals(name(ch), i, c.grid!!.range) }
            assertEquals("N", c.gear); assertEquals(emptyList<Int>(), presses(c))
        }
    }
    private fun presses(c: Cab): List<Int> {
        val out = mutableListOf<Int>(); var old = 0
        repeat(200) { val b = java.nio.ByteBuffer.wrap(c.frame(16)).getInt(16); for (n in 1..32) if (b and bit(n) != 0 && old and bit(n) == 0) out += n; old = b }
        return out
    }
    @Test fun `la app recuerda el modo al abrir`() {
        fun cabOf(a: MainActivity): Cab { v = a.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as CabinView; size(1830, 824); return CabinView::class.java.getDeclaredField("cab").apply { isAccessible = true }.get(v) as Cab }
        val a = Robolectric.buildActivity(MainActivity::class.java).setup(); cabOf(a.get()); tap(358f, 375f); a.pause().stop().destroy()
        val b = Robolectric.buildActivity(MainActivity::class.java).setup(); val c = cabOf(b.get()); b.pause().stop().destroy()
        assertTrue(c.sequential); assertEquals(Choice.FACTORY, c.choice)
    }
}
