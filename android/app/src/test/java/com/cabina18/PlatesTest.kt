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
    private fun touch(a: Int, x: Float, y: Float) { v.onTouchEvent(MotionEvent.obtain(0, 0, a, x * k, y * k + oy, 0)) }
    private fun tap(x: Float, y: Float) { touch(MotionEvent.ACTION_DOWN, x, y); touch(MotionEvent.ACTION_UP, x, y) }
    private fun shot(name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots/placas").mkdirs(); File("build/shots/placas/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    /** Lleva la palanca en H de una Raiden a una casilla, desde 1, como un dedo: columna, neutral y marcha. */
    private fun gear(slot: Int) {
        val g = (CabinView::class.java.getDeclaredField("cab").apply { isAccessible = true }.get(v) as Cab).grid!!
        val x = 408 + g.columns[(slot - 1) / 2] * 329; val end = if (slot % 2 == 1) 150f else 300f
        touch(MotionEvent.ACTION_DOWN, 408 + g.x * 329, 101 + g.y * 242); touch(MotionEvent.ACTION_MOVE, 408 + g.x * 329, 222f)
        touch(MotionEvent.ACTION_MOVE, x, 222f); touch(MotionEvent.ACTION_MOVE, x, end); touch(MotionEvent.ACTION_UP, x, end)
    }
    private fun all() = Box.entries.flatMap { b -> if (b.isSequence) b.models.map { Choice(b, it) } else listOf(Choice(b)) }
    private fun name(c: Choice) = if (c.model == null) "${c.box.id}" else "${c.box.id}-${c.model!!.id.replace(' ', '-').lowercase()}"

    @Test fun `capturas de todas las cajas en los dos modos`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); show(c)
            if (c.stepped) { repeat(if (ch.box == Box.AUTOMATIC) 1 else (ch.model?.forward ?: ch.box.steps!!.first).size * 3 / 7) { tap(690f, 140f) } }
            else if (ch.box == Box.AUTOMATIC) tap(465f, 326f)
            else if (c.grid != null) { tap(637f, 40f); gear(4); assertNotEquals("N", c.gear) }
            assertTrue(name(ch), c.gear != "N" || ch.box.isH && !seq)
            val n = name(ch) + if (seq) "-secuencial" else "-palanca"
            shot(n); size(1280, 720); shot("angosto-$n")
        }
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c); shot("neutral"); gear(1); shot("reversa")
        show(c); tap(637f, 40f); shot("espera"); tap(637f, 40f); gear(8); assertEquals("L21", c.gear); shot("l21")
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
    private fun toNeutral() { touch(MotionEvent.ACTION_DOWN, 454f, 250f); touch(MotionEvent.ACTION_MOVE, 454f, 222f); touch(MotionEvent.ACTION_UP, 454f, 222f) }
    @Test fun `la Raiden 21 se maneja con la palanca en H`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c)
        val up = 31; val down = 32; val n = 2
        for (s in 2..8) { gear(s); assertEquals("L${s - 1}", c.gear); assertEquals(listOf(up), presses(c)) }
        // El rango se prepara con la marcha puesta y entra al pasar por neutral.
        tap(637f, 40f); assertEquals("L7", c.gear); assertEquals(emptyList<Int>(), presses(c))
        for (s in 2..8) { gear(s); assertEquals("L${s + 6}", c.gear); assertEquals(listOf(up), presses(c)) }
        tap(637f, 40f); for (s in 2..8) { gear(s); assertEquals("L${s + 13}", c.gear); assertEquals(listOf(up), presses(c)) }
        gear(7); assertEquals("L20", c.gear); assertEquals(listOf(down), presses(c))
        gear(4); assertEquals("L17", c.gear); assertEquals("saltar manda los que faltan", listOf(down, down, down), presses(c))
        repeat(3) { tap(637f, 80f) }; gear(1); assertEquals("RL", c.gear); assertEquals(listOf(n, down), presses(c))
        tap(637f, 40f); gear(1); assertEquals("RH", c.gear); assertEquals(listOf(down), presses(c))
    }
    @Test fun `en la H de cada Raiden se llega a todas las marchas`() {
        for (m in Model.RAIDEN) for (range in m.groups.indices) {
            val c = Cab(Choice(Box.SEQUENTIAL, m)); show(c); val seen = mutableListOf<String>()
            repeat(range) { tap(637f, 40f) }; assertEquals(range, c.grid!!.range)
            for (s in 1..m.slots) {
                gear(s); presses(c); val k = m.at(s, range)
                assertEquals("${m.id} $s", if (k == 0) "N" else if (k > 0) m.forward[k - 1] else m.reverse[-k - 1], c.gear)
                if (k != 0) assertTrue("$k en la placa", c.gear in m.labels(s))
                if (k > 0) seen += c.gear
            }
            val from = m.groups.take(range).sumOf { it.second }
            assertEquals(m.forward.subList(from, from + m.groups[range].second), seen)
            // Una casilla que no está dibujada no existe: la palanca se queda en neutral.
            if (m.slots % 2 == 1) { gear(m.slots + 1); assertEquals(m.id, "N", c.gear) }
            if (range == m.groups.size - 1) { gear(m.slots - 1); shot("h-${m.number}") }
        }
    }
    @Test fun `cada Raiden reparte sus marchas y rangos`() {
        assertEquals(listOf("5:6", "6:6", "10:5+5", "12:6+6", "13:7+6", "15:5+5+5", "18:6+6+6", "21:7+7+7", "22:8+7+7"),
            Model.RAIDEN.map { "${it.number}:${it.groups.joinToString("+") { g -> "${g.second}" }}" })
        val c = Cab(Choice(Box.SEQUENTIAL, Model.RAIDEN[1])); show(c)
        gear(2); assertEquals("RL", c.gear); gear(1); assertEquals("RH", c.gear); gear(3); assertEquals("L1", c.gear)
    }
    @Test fun `un dedo que cae en otra columna no mete la marcha de al lado`() {
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c); gear(2); assertEquals("L1", c.gear); presses(c)
        // Toca L6, arriba a la derecha, sin arrastrar y luego con un temblor: nunca reversa.
        tap(691f, 138f); assertEquals("L1", c.gear)
        touch(MotionEvent.ACTION_DOWN, 691f, 138f); touch(MotionEvent.ACTION_MOVE, 691f, 139f); touch(MotionEvent.ACTION_MOVE, 691f, 140f); touch(MotionEvent.ACTION_UP, 691f, 140f)
        assertEquals("L6", c.gear); assertFalse(2 in presses(c))
    }
    @Test fun `tocar una marcha de la placa no salta a ella`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); if (!c.stepped && c.grid == null || seq && ch.box.isSequence) continue
            show(c); for (x in 416..(if (ch.box == Box.SEQUENTIAL) 730 else 576) step 10) for (y in (if (c.grid == null) 45 else 105)..(if (ch.box == Box.SEQUENTIAL) 340 else 290) step 15) tap(x.toFloat(), y.toFloat())
            assertEquals("N", c.gear); repeat(50) { assertEquals(0, java.nio.ByteBuffer.wrap(c.frame(16)).getInt(16)) }
        }
    }
    @Test fun `mantener N empareja en todas las de subir y bajar`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); if (!c.stepped && c.grid == null) continue
            show(c) // puesta en pantalla: sin eso Android no cuenta el tiempo del toque
            Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(v)
            org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS); size(1830, 824)
            if (c.grid != null) { gear(3); toNeutral(); assertEquals("N", c.gear) } else { tap(690f, 140f); assertNotEquals("N", c.gear); c.shift(true) }
            val nx = if (ch.box == Box.SEQUENTIAL) 580f else 455f; val ny = if (c.grid != null) 222f else if (ch.box == Box.SEQUENTIAL) 305f else 340f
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
