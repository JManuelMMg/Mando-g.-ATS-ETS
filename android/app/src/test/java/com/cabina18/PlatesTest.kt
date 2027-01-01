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
    private fun all() = Box.entries.flatMap { b -> if (b.isSequence) b.models.map { Choice(b, it) } else listOf(Choice(b)) }
    private fun name(c: Choice) = if (c.model == null) "${c.box.id}" else "${c.box.id}-${c.model!!.id.replace(' ', '-').lowercase()}"

    @Test fun `capturas de todas las cajas en los dos modos`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); show(c)
            if (c.stepped) { repeat(if (ch.box == Box.AUTOMATIC) 1 else (ch.model?.forward ?: ch.box.steps!!.first).size * 3 / 7) { tap(690f, 140f) } }
            else if (ch.box == Box.AUTOMATIC) tap(465f, 326f)
            assertTrue(name(ch), c.gear != "N" || ch.box.isH && !seq)
            val n = name(ch) + if (seq) "-secuencial" else "-palanca"
            shot(n); size(1280, 720); shot("angosto-$n")
        }
        val c = Cab(Choice(Box.SEQUENTIAL)); show(c); shot("neutral"); tap(660f, 310f); shot("reversa")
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
        tap(690f, 140f); assertEquals("L1", c.gear); tap(650f, 366f); assertFalse(c.sequential); assertTrue("neutral" in v.notice && "modo" in v.notice)
        tap(590f, 300f); c.gas = .2f; tap(650f, 366f); assertFalse(c.sequential); assertTrue("gas" in v.notice)
        c.gas = 0f; tap(650f, 366f); assertTrue(c.sequential)
    }
    @Test fun `tocar una marcha de la placa no salta a ella`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); if (!c.stepped || seq && ch.box.isSequence) continue
            show(c); for (x in 416..(if (ch.box == Box.SEQUENTIAL) 630 else 576) step 10) for (y in 45..(if (ch.box == Box.SEQUENTIAL) 262 else 290) step 15) tap(x.toFloat(), y.toFloat())
            assertEquals("N", c.gear); repeat(50) { assertEquals(0, java.nio.ByteBuffer.wrap(c.frame(16)).getInt(16)) }
        }
    }
    @Test fun `mantener N empareja en todas las de subir y bajar`() {
        for (ch in all()) for (seq in listOf(false, true)) {
            val c = Cab(ch, if (seq) setOf(ch.box) else emptySet()); if (!c.stepped) continue
            show(c) // puesta en pantalla: sin eso Android no cuenta el tiempo del toque
            Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(v)
            org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS); size(1830, 824)
            tap(690f, 140f); assertNotEquals("N", c.gear)
            c.shift(true); val nx = if (ch.box == Box.SEQUENTIAL) 580f else 455f; val ny = if (ch.box == Box.SEQUENTIAL) 305f else 340f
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
