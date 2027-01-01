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

/** El retardador por niveles, en la placa y en el tablero, y la pregunta de la versión. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RetarderTest {
    private val raiden21 = Choice(Box.SEQUENTIAL)
    private val allison12 = Choice(Box.AUTOMATIC, Model.AUTOMATICS.first { it.id == "ALLISON 12" })
    private lateinit var v: CabinView

    @Before fun setup() { ShadowChoreographer.setPaused(true) }
    private fun show(c: Cab) {
        v = CabinView(Robolectric.buildActivity(android.app.Activity::class.java).get(), c); v.connected = true; c.buttons = 128; size(1830, 824)
    }
    private fun size(w: Int, h: Int) { v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)); v.layout(0, 0, w, h) }
    private fun tap(x: Float, y: Float) { for (a in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) v.onTouchEvent(MotionEvent.obtain(0, 0, a, x * 2, y * 2, 0)) }
    private fun shot(name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots/paginas").mkdirs(); File("build/shots/paginas/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    /** Botones que ve el juego, en orden; nunca dos del retardador a la vez. */
    private fun presses(c: Cab, frames: Int = 400): List<Int> {
        val out = mutableListOf<Int>(); var old = emptyList<Int>()
        repeat(frames) { val b = pressed(c.frame(16)); assertTrue("$b", b.count { it in 24..25 || it in 45..50 } <= 1); out += b - old.toSet(); old = b }
        return out
    }

    @Test fun `cada nivel de 0 a 5 va directo`() {
        val c = Cab(raiden21); assertEquals(5, c.maxRetarder)
        for (n in listOf(3, 5, 1, 0, 4, 2)) { c.setRetarder(n); assertEquals(n, c.retarder); assertEquals(listOf(45 + n), presses(c)) }
        c.setRetarder(9); assertEquals("no pasa del máximo", 5, c.retarder)
    }
    @Test fun `mas y menos mueven un nivel y paran en los topes`() {
        val c = Cab(raiden21); c.stepRetarder(false); assertEquals(0, c.retarder); repeat(7) { c.stepRetarder(true) }; assertEquals(5, c.retarder)
        c.stepRetarder(false); assertEquals(4, c.retarder); assertEquals(List(5) { 25 } + 24, presses(c))
    }
    @Test fun `del 6 en adelante sube desde el 5`() {
        val c = Cab(allison12); assertEquals(10, c.maxRetarder)
        c.setRetarder(8); assertEquals(listOf(50, 25, 25, 25), presses(c)); c.setRetarder(10); assertEquals(listOf(25, 25), presses(c))
        c.setRetarder(7); assertEquals(listOf(24, 24, 24), presses(c)); c.setRetarder(5); assertEquals(listOf(50), presses(c)); c.setRetarder(6); assertEquals(listOf(25), presses(c))
        c.setRetarder(2); c.setRetarder(7); c.setRetarder(1); assertEquals("solo cuenta lo último", 1, c.retarder); assertEquals(46, presses(c).last())
    }
    @Test fun `al cambiar de caja queda en 0`() {
        val c = Cab(raiden21); c.setRetarder(4); presses(c); assertNull(c.choose(Choice(Box.AUTOMATIC))); assertEquals(0, c.retarder); assertEquals(listOf(45), presses(c))
        assertEquals(0, c.maxRetarder); c.setRetarder(3); assertEquals(0, c.retarder); presses(c)
        assertNull(c.choose(raiden21)); assertEquals("ya estaba en 0", emptyList<Int>(), presses(c))
        c.buttons = 32; repeat(2) { c.stepRetarder(true) }; presses(c); c.choose(Choice.FACTORY, 0); assertEquals("sin el botón 45 baja de uno en uno", listOf(24, 24), presses(c))
        c.toggleMode(); assertEquals(0, c.retarder)
    }
    @Test fun `el paquete lleva el nivel y el maximo`() {
        val c = Cab(allison12); c.setRetarder(7); val f = c.frame(16); assertEquals(7, f[51].toInt()); assertEquals(10, f[52].toInt())
    }
    @Test fun `los niveles son los de la tabla y los que dependen de la version se preguntan`() {
        fun of(id: String) = Model.AUTOMATICS.first { it.id == id }.retarders
        assertEquals(34, Model.AUTOMATICS.size); assertEquals(listOf(3, 6), of("ALLISON 4000 / 4500")); assertEquals(listOf(10), of("ALLISON 8")); assertEquals(listOf(2), of("VOLVO I-SHIFT 12 (2 REV.)"))
        assertEquals(listOf(0), of("DETROIT DT12")); assertEquals(listOf(0, 5), of("SCANIA OPTICRUISE 14")); assertEquals(listOf(0, 3), Choice(Box.EATON10).retarders); assertEquals(listOf(0, 3, 4), Choice(Box.EATON18).retarders)
        assertEquals(listOf("6", "12", "13", "21"), Model.RAIDEN.filter { it.retarders.size > 1 }.map { it.number }); assertEquals(listOf(5), Model.RAIDEN.last().retarders)
        for (m in Model.RAIDEN + Model.AUTOMATICS + Model.OTHERS) assertEquals(m.id, m.retarders.size > 1, m.note != "")
    }
    @Test fun `la respuesta se guarda por caja`() {
        val c = Cab(); c.choose(Choice.FACTORY, 4); c.choose(Choice(Box.EATON10), 3); c.choose(raiden21, 0)
        val d = Cab(Choice.FACTORY, versions = Versions.load(Versions.save(c.versions))); assertEquals(4, d.maxRetarder); assertEquals(0, d.levels(raiden21)); assertEquals(0, d.levels(Choice(Box.EATON13)))
        for (bad in listOf(null, "", "x", "5=", "=3;;", "5=7", "5=a")) assertEquals("$bad", 0, Cab(Choice.FACTORY, versions = Versions.load(bad)).maxRetarder)
    }
    @Test fun `en la placa, tocar una barra, mas y menos`() {
        val c = Cab(raiden21); show(c); val w = 321f / 6
        for (n in listOf(3, 0, 5)) { tap(414 + (n + .5f) * w, 365f); assertEquals(n, c.retarder); assertEquals(listOf(45 + n), presses(c)) }
        tap(711f, 280f); assertEquals(4, c.retarder); tap(711f, 70f); assertEquals(5, c.retarder); assertEquals(listOf(24, 25), presses(c)); assertEquals("N", c.gear)
        // El tablero comparte el nivel, en la principal y en FRENOS Y EJES.
        v.screen = CabinView.Screen.DASH; c.page = Page.MAIN; Page.MAIN.place(2, 2).let { tap(it[0] + 40, it[1] + 50) }; assertEquals(4, c.retarder); assertEquals(listOf(24), presses(c))
        tap(492.4f + 184 * 2.5f / 6, 185f); assertEquals(2, c.retarder); assertEquals(listOf(47), presses(c)); shot("main-retardador"); tap(492.4f + 184 * 4.5f / 6, 185f); presses(c)
        c.page = Page.BRAKES; tap(187f, 200f); assertEquals(5, c.retarder); tap(36f, 124f); assertEquals(0, c.retarder); tap(137f, 124f); assertEquals(3, c.retarder); assertEquals(48, presses(c).last())
        shot("brakes-retardador"); size(1280, 720); shot("angosto-brakes-retardador")
    }
    @Test fun `con seis y diez niveles se acierta a cada barra`() {
        for (m in Model.AUTOMATICS.filter { it.retarders.max() > 5 }) {
            val ch = Choice(Box.AUTOMATIC, m); val max = m.retarders.max(); val c = Cab(ch, versions = mapOf(ch.save() to max)); show(c)
            for (n in 0..max) { tap(414 + (n + .5f) * 321 / (max + 1), 365f); assertEquals(n, c.retarder) }; assertEquals("N", c.gear)
            v.screen = CabinView.Screen.DASH; c.page = Page.BRAKES; presses(c)
            for (n in 0..max) { tap(20 + (n + .5f) * 200 / (max + 1), 124f); assertEquals(n, c.retarder) }; c.setRetarder(6); shot("brakes-$max")
        }
    }
    @Test fun `sin retardador no hay barras y el tablero sigue mandando 24 y 25 mantenidos`() {
        val c = Cab(Choice.FACTORY); show(c); v.screen = CabinView.Screen.DASH
        for ((i, b) in listOf(2 to 24, 3 to 25)) { val p = Page.MAIN.place(2, i); v.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, (p[0] + 40) * 2, (p[1] + 50) * 2, 0)); assertEquals(listOf(b), pressed(c.frame(900))); v.dropFingers(); assertEquals(emptyList<Int>(), pressed(c.frame(16))) }
        assertEquals(0, c.retarder); c.page = Page.BRAKES; shot("brakes-sin")
    }
    @Test fun `con pocos botones en vJoy las barras se apagan pero mas y menos sirven`() {
        val c = Cab(raiden21); show(c); c.buttons = 32; tap(600f, 365f); assertEquals(0, c.retarder); assertTrue("128" in v.notice)
        tap(711f, 70f); assertEquals(1, c.retarder); assertEquals(listOf(25), presses(c)); shot("placa-vjoy-32")
    }
    @Test fun `la pregunta aparece, se puede volver y se responde`() {
        val c = Cab(); show(c); tap(126f, 375f); tap(450f, 320f); assertEquals(CabinView.Screen.VERSION, v.screen)
        tap(830f, 30f); assertEquals(CabinView.Screen.BOXES, v.screen); tap(450f, 320f); tap(450f, 220f); assertEquals(CabinView.Screen.CABIN, v.screen); assertEquals(3, c.maxRetarder)
        tap(126f, 375f); tap(450f, 140f); tap(780f, 90f); assertEquals("todavía no cambia", Choice.FACTORY, c.choice); shot("version-automatica"); assertTrue(v.back()); assertEquals(CabinView.Screen.MODELS, v.screen)
        tap(780f, 90f); tap(700f, 220f); assertEquals(6, c.maxRetarder); assertEquals("ALLISON 4000 / 4500", c.choice.model!!.id)
    }
    @Test fun `la automatica con modelo no inventa la reversa`() {
        val dt = Cab(Choice(Box.AUTOMATIC, Model.AUTOMATICS.first { it.number == "DT12" })); show(dt); tap(449f, 250f); assertEquals("R", dt.gear); tap(670f, 240f); tap(670f, 340f); tap(566f, 250f); assertEquals("D", dt.gear)
        assertEquals(listOf(1, 31, 32, 3), presses(dt)); assertFalse(dt.stepped)
    }
}
