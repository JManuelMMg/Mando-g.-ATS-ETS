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
import java.io.File

/** El tablero por páginas, tocando la pantalla. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DashTest {
    private val cab = Cab()
    private lateinit var v: CabinView
    private var k = 2f; private var oy = 0f

    @Before fun setup() {
        v = CabinView(Robolectric.buildActivity(android.app.Activity::class.java).get(), cab); v.connected = true; v.buttons = 128
        size(1830, 824); v.screen = CabinView.Screen.DASH
    }
    private fun size(w: Int, h: Int) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)); v.layout(0, 0, w, h)
        k = minOf(w / 915f, h / 412f); oy = (h - 412 * k) / 2
    }
    private fun touch(a: Int, x: Float, y: Float) { v.onTouchEvent(MotionEvent.obtain(0, 0, a, x * k, y * k + oy, 0)) }
    private fun down(x: Float, y: Float) = touch(MotionEvent.ACTION_DOWN, x, y)
    private fun move(x: Float, y: Float) = touch(MotionEvent.ACTION_MOVE, x, y)
    private fun up(x: Float, y: Float) = touch(MotionEvent.ACTION_UP, x, y)
    private fun tap(x: Float, y: Float) { down(x, y); up(x, y) }
    private fun shot(name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots/paginas").mkdirs(); File("build/shots/paginas/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun tab(i: Int) = tap(65f + i * 129.5f, 388f)
    /** Botones que ve el juego, en orden. */
    private fun presses(frames: Int = 60): List<Int> {
        val out = mutableListOf<Int>(); var old = emptyList<Int>()
        repeat(frames) { val b = pressed(cab.frame(16)); out += b - old.toSet(); old = b }
        return out
    }
    private fun center(p: Page, b: Int): Pair<Float, Float> {
        p.rows.forEachIndexed { r, row -> val i = row.indexOfFirst { it.button == b }; if (i >= 0) return p.place(r, i).let { it[0] + it[2] / 2 to it[1] + it[3] / 2 } }
        error("$b no está en $p")
    }

    @Test fun `cada pestaña abre su pagina y se ve`() {
        assertEquals(Page.MAIN, cab.page)
        for (p in Page.entries) { tab(p.ordinal + 1); assertEquals(p, cab.page); shot(p.name.lowercase()); size(1280, 720); shot("angosto-${p.name.lowercase()}"); size(1830, 824) }
        // Todo encendido, para revisar los dos estados.
        for (p in Page.entries) { p.rows.forEach { it.forEach { c -> cab.held.add(c.button) } }; cab.setWipers(3); cab.setJake(2); cab.setBeam(2); cab.page = p; shot("${p.name.lowercase()}-encendida") }
        cab.held.clear(); presses(200); v.buttons = 32
        for (p in Page.entries) { cab.page = p; shot("${p.name.lowercase()}-vjoy-32") }
        tab(0); assertEquals(CabinView.Screen.CABIN, v.screen)
        tap(362f, 36f); assertEquals("desde la cabina siempre abre la principal", Page.MAIN, cab.page)
    }
    @Test fun `cada boton de cada pagina manda el suyo`() {
        val seen = sortedSetOf<Int>()
        for (p in Page.entries) for (row in p.rows) for (c in row) {
            cab.page = p; val (x, y) = center(p, c.button)
            if (c.kind == Kind.HOLD) { down(x, y); assertEquals("${c.button}", listOf(c.button), pressed(cab.frame(500))); assertEquals(listOf(c.button), pressed(cab.frame(500))); up(x, y); assertEquals(emptyList<Int>(), pressed(cab.frame(16))) }
            else { down(x, y); assertEquals("cuenta al levantar", emptyList<Int>(), pressed(cab.frame(16))); up(x, y); assertEquals(listOf(c.button), presses()) }
            seen += c.button
        }
        cab.page = Page.LIGHTS; tap(70f, 290f); tap(172f, 290f); assertEquals(listOf(19, 38), presses().sorted()); seen += 38
        for (n in 33..37) seen += n; for (n in 45..50) seen += n; for (n in 42..44) seen += n // deslizadores y perilla, en sus pruebas
        assertEquals("los 72 nuevos tienen control", (33..104).toList(), seen.filter { it > 32 })
    }
    @Test fun `los botones y su forma de tocarse son los del pedido`() {
        val hold = listOf(41, 51, 53) + (57..62) + (64..71) + 92
        Page.entries.flatMap { it.rows.toList().flatten() }.filter { it.button > 32 }.forEach { assertEquals("${it.button}", it.button in hold, it.kind == Kind.HOLD) }
        // Los delicados solo están en JUEGO.
        for (b in listOf(94, 98, 100, 102, 103, 104)) assertEquals(listOf(Page.GAME), Page.entries.filter { p -> p.rows.any { r -> r.any { it.button == b } } })
    }
    private fun slide(l: Float, w: Float, y: Float, n: Int, from: Int, to: Int, mid: () -> Unit = {}) {
        fun x(i: Int) = l + (i + .5f) * w / (n + 1)
        down(x(from), y); move((x(from) + x(to)) / 2, y); move(x(to), y + 20); mid(); up(x(to), y + 20)
    }
    @Test fun `el limpiaparabrisas se desliza o se toca`() {
        for ((page, l, w, y) in listOf(listOf(Page.MAIN, 499.4f, 170f, 68f), listOf(Page.LIGHTS, 26f, 188f, 160f))) for (n in listOf(3, 1, 4, 0, 2)) {
            cab.page = page as Page; l as Float; w as Float; y as Float
            tap(l + (n + .5f) * w / 5, y); assertEquals(n, cab.wipers); assertEquals(listOf(33 + n), presses()); assertTrue(cab.lit(33 + n))
            slide(l, w, y, 4, n, 4 - n) { assertEquals("se manda al soltar", n, cab.wipers); assertEquals(emptyList<Int>(), presses()) }
            assertEquals(4 - n, cab.wipers); assertEquals(page, cab.page); assertEquals("un solo toque", listOf(37 - n), presses())
        }
        cab.page = Page.LIGHTS; cab.setWipers(2); presses(); tap(70f, 290f); assertEquals(1, cab.wipers); repeat(2) { tap(70f, 290f) }; assertEquals(0, cab.wipers); repeat(5) { tap(172f, 290f) }; assertEquals(0, cab.wipers)
    }
    @Test fun `el freno de motor se desliza`() {
        for ((page, l, w, y) in listOf(listOf(Page.MAIN, 700f, 194f, 215f), listOf(Page.BRAKES, 26f, 188f, 302f))) {
            cab.page = page as Page; l as Float; w as Float; y as Float
            slide(l, w, y, 3, 0, 3); assertEquals(3, cab.jake); assertEquals(listOf(26, 26, 26), presses())
            slide(l, w, y, 3, 3, 1); assertEquals(1, cab.jake); assertEquals(listOf(27, 27), presses()); tap(l + w / 8, y); assertEquals(0, cab.jake); assertEquals(listOf(27), presses()); assertEquals(page, cab.page)
        }
        down(720f, 215f); move(880f, 215f); touch(MotionEvent.ACTION_CANCEL, 880f, 215f); assertEquals("cancelado no cambia", 0, cab.jake); assertTrue(v.sliding.isEmpty())
    }
    @Test fun `la perilla de luces gira entre sus cuatro estados`() {
        cab.page = Page.LIGHTS
        fun at(deg: Int) = Math.toRadians(deg.toDouble()).let { 366 + 86 * Math.sin(it).toFloat() to 182 - 88 * Math.cos(it).toFloat() }
        fun go(deg: Int) = at(deg).let { (x, y) -> tap(x, y) }
        go(-33); assertEquals(1, cab.beam); assertEquals(listOf(43), presses()); go(33); assertEquals(2, cab.beam); assertEquals(listOf(44), presses())
        go(100); assertEquals(3, cab.beam); assertEquals(listOf(17), presses()); assertTrue(cab.lit(17)); shot("lights-altas"); go(100); assertEquals("ya estaban", emptyList<Int>(), presses())
        go(-100); assertEquals(0, cab.beam); assertEquals("apaga las altas y luego todo", listOf(17, 42), presses()); assertFalse(cab.lit(17))
        go(100); assertEquals("altas van sobre bajas", listOf(44, 17), presses())
        for (want in listOf(0, 1, 2, 3)) { tap(366f, 182f); assertEquals("tocar el centro avanza", want, cab.beam) }; presses(200)
        // Girar con el dedo alrededor.
        at(100).let { (x, y) -> down(x, y) }; for (d in 90 downTo -100 step 10) at(d).let { (x, y) -> move(x, y) }; assertEquals(3, cab.beam); up(0f, 0f); assertEquals(0, cab.beam); assertEquals(Page.LIGHTS, cab.page); assertEquals(listOf(17, 42), presses())
        // En la principal, LUCES avanza de uno en uno con el botón 16.
        cab.page = Page.MAIN; for (want in listOf(1, 2, 0)) { center(Page.MAIN, 16).let { (x, y) -> tap(x, y) }; assertEquals(want, cab.beam); assertEquals(listOf(16), presses()) }
        v.buttons = 32; cab.page = Page.LIGHTS; go(33); assertEquals(0, cab.beam); assertTrue("128" in v.notice)
    }
    @Test fun `estrobos y camaras recuerdan lo ultimo`() {
        cab.page = Page.LIGHTS; tap(800f, 200f); assertEquals(listOf(39), presses()); assertTrue(cab.lit(39))
        cab.page = Page.MAIN; center(Page.MAIN, 39).let { (x, y) -> tap(x, y) }; assertEquals(listOf(39), presses()); assertFalse(cab.lit(39))
        center(Page.MAIN, 16).let { (x, y) -> tap(x, y) }; presses(); assertEquals(1, cab.lights); assertTrue(cab.lit(16))
        cab.page = Page.VIEWS; for (b in listOf(84, 91)) { center(Page.VIEWS, b).let { (x, y) -> tap(x, y) }; presses(); assertEquals(listOf(b), (84..91).filter(cab::lit)) }
    }
    @Test fun `deslizar cambia de pagina sin activar nada`() {
        cab.page = Page.VIEWS; val (x, y) = center(Page.VIEWS, 86)
        down(x, y); move(x - 60, y); assertEquals(Page.VIEWS, cab.page); move(x - 100, y + 5); assertEquals(Page.GAME, cab.page); move(x - 250, y); up(x - 250, y)
        assertEquals(Page.GAME, cab.page); assertEquals(emptyList<Int>(), presses())
        down(x, y); move(x - 120, y); up(x - 120, y); assertEquals("no hay más", Page.GAME, cab.page); assertEquals(emptyList<Int>(), presses())
        down(x, y); move(x + 120, y); up(x + 120, y); assertEquals(Page.VIEWS, cab.page)
        down(x, y); move(x + 95, y + 90); up(x + 95, y + 90); assertEquals("en diagonal no", Page.VIEWS, cab.page); presses()
    }
    @Test fun `lo sostenido se suelta siempre`() {
        val (x, y) = center(Page.BRAKES, 53)
        fun hold() { v.screen = CabinView.Screen.DASH; cab.page = Page.BRAKES; down(x, y); assertEquals(listOf(53), pressed(cab.frame(16))) }
        fun free(why: String) { assertEquals(why, emptyList<Int>(), pressed(cab.frame(16))); up(x, y); assertEquals(why, emptyList<Int>(), presses()) }
        hold(); up(x, y); free("al levantar")
        hold(); move(x + 120, y); assertEquals(Page.LIGHTS, cab.page); free("al deslizar")
        hold(); val two = MotionEvent.PointerProperties(); two.id = 0; val b = MotionEvent.PointerProperties().apply { id = 1 }
        fun at(px: Float, py: Float) = MotionEvent.PointerCoords().apply { this.x = px * k; this.y = py * k }
        v.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_POINTER_DOWN or (1 shl 8), 2, arrayOf(two, b), arrayOf(at(x, y), at(600f, 388f)), 0, 0, 1f, 1f, 0, 0, 0, 0))
        assertEquals(Page.CAB, cab.page); free("al tocar otra pestaña con otro dedo")
        hold(); v.screen = CabinView.Screen.CABIN; free("al volver al volante")
        hold(); touch(MotionEvent.ACTION_CANCEL, x, y); free("al cancelar Android")
        hold(); assertEquals("al salir de la app", emptyList<Int>(), pressed(cab.lastFrame())); v.dropFingers(); free("al salir de la app")
        hold(); v.connected = false; free("al perder la señal"); v.connected = true; free("y no vuelve solo")
    }
    @Test fun `lo que vJoy no tiene se ve apagado, no manda nada y lo dice`() {
        v.buttons = 64; cab.page = Page.CAB
        center(Page.CAB, 64).let { (x, y) -> down(x, y); assertEquals(listOf(64), pressed(cab.frame(16))); up(x, y) }
        center(Page.CAB, 65).let { (x, y) -> tap(x, y) }; center(Page.CAB, 77).let { (x, y) -> tap(x, y) }
        assertEquals(emptyList<Int>(), presses()); assertTrue(v.notice, "128" in v.notice)
        v.buttons = 32; cab.page = Page.MAIN; tap(650f, 68f); assertEquals(0, cab.wipers); assertEquals(emptyList<Int>(), presses())
        v.buttons = 0; tap(655f, 68f); assertEquals("sin saberlo, todo sirve", listOf(37), presses())
    }
}
