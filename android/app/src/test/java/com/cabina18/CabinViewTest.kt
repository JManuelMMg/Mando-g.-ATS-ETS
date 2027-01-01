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
import android.os.Looper
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowChoreographer
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CabinViewTest {
    private val cab = Cab()
    private lateinit var v: CabinView
    private val k = 2f
    private val down = linkedMapOf<Int, Pair<Float, Float>>()

    @Before fun setup() {
        v = CabinView(Robolectric.buildActivity(android.app.Activity::class.java).get(), cab)
        size(1830, 824)
    }
    private fun size(w: Int, h: Int) { v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)); v.layout(0, 0, w, h) }
    private fun send(action: Int, id: Int) {
        val ids = down.keys.toList(); val i = ids.indexOf(id)
        val props = ids.map { MotionEvent.PointerProperties().apply { this.id = it } }.toTypedArray()
        val co = ids.map { MotionEvent.PointerCoords().apply { x = down[it]!!.first * k; y = down[it]!!.second * k } }.toTypedArray()
        val a = if (ids.size > 1 && action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_CANCEL) (if (action == MotionEvent.ACTION_DOWN) MotionEvent.ACTION_POINTER_DOWN else MotionEvent.ACTION_POINTER_UP) or (i shl MotionEvent.ACTION_POINTER_INDEX_SHIFT) else action
        v.onTouchEvent(MotionEvent.obtain(0, 0, a, ids.size, props, co, 0, 0, 1f, 1f, 0, 0, 0, 0))
    }
    /** Las medidas son las de la placa entera; con retardador se dibuja más chica. */
    private fun at(x: Float, y: Float) = if (cab.maxRetarder > 0 && v.screen == CabinView.Screen.CABIN && x > 406 && x < 739) 407 + (x - 407) * .836f to 17 + (y - 17) * .836f else x to y
    private fun press(id: Int, x: Float, y: Float) { down[id] = at(x, y); send(MotionEvent.ACTION_DOWN, id) }
    private fun drag(id: Int, x: Float, y: Float) { down[id] = at(x, y); send(MotionEvent.ACTION_MOVE, id) }
    private fun lift(id: Int) { send(MotionEvent.ACTION_UP, id); down.remove(id) }
    private fun shot(name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots").mkdirs(); File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `gas, volante y cambio a la vez`() {
        press(0, 868f, 313f); assertEquals(0f, cab.gas, .01f)
        drag(0, 868f, 313f - 168f); assertEquals(1f, cab.gas, .01f)
        press(1, 242f, 90f); drag(1, 372f, 220f); assertEquals(90f, cab.wheel.angle, .5f)
        press(2, 572f, 261f); drag(2, 678f, 261f); drag(2, 678f, 380f); assertEquals("4L", cab.shifter.gear)
        v.connected = true; shot("manejo")
        lift(0); assertEquals(0f, cab.gas, 0f); assertEquals(90f, cab.wheel.angle, .5f); assertEquals("4L", cab.shifter.gear)
        lift(1); lift(2); assertEquals("4L", cab.shifter.gear)
    }
    @Test fun `dos dedos en el gas no lo sueltan`() {
        press(0, 868f, 145f); press(1, 868f, 300f); lift(1); assertEquals(1f, cab.gas, .01f); lift(0); assertEquals(0f, cab.gas, 0f)
    }
    @Test fun `cambiar de pantalla suelta el gas`() {
        press(0, 868f, 145f); press(1, 362f, 36f)
        assertEquals(CabinView.Screen.DASH, v.screen); assertEquals(0f, cab.gas, 0f)
        drag(0, 868f, 100f); assertEquals(0f, cab.gas, 0f)
    }
    @Test fun `gesto cancelado por Android suelta todo`() {
        press(0, 868f, 145f); press(1, 242f, 220f); assertTrue(Btn.HORN in cab.held)
        send(MotionEvent.ACTION_CANCEL, 0); assertEquals(0f, cab.gas, 0f); assertTrue(cab.held.isEmpty())
    }
    @Test fun `tablero y botones`() {
        press(0, 660f, 60f); lift(0); assertTrue(cab.shifter.high)
        press(0, 500f, 60f); lift(0); assertTrue(cab.shifter.splitHigh)
        v.screen = CabinView.Screen.DASH; shot("tablero")
        press(0, 97f, 100f); lift(0); assertFalse(Btn.PARK in cab.on)
        press(0, 765f, 98f); lift(0); assertTrue(Btn.ENGINE in cab.on)
        press(0, 820f, 222f); lift(0); assertEquals(2, cab.jake)
        press(0, 336f, 296f); assertTrue(Btn.AIR_HORN in cab.held); shot("tablero_activo"); lift(0); assertTrue(cab.held.isEmpty())
        press(0, 60f, 388f); lift(0); assertEquals(CabinView.Screen.CABIN, v.screen)
    }
    @Test fun `pantallas de otras proporciones`() { shot("reposo"); size(2400, 1080); shot("20x9"); size(1920, 1200); shot("tableta") }
    private fun tap(x: Float, y: Float) { press(0, x, y); lift(0) }
    private fun idle(ms: Long) = Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    private fun openBoxes() { tap(126f, 375f); assertEquals(CabinView.Screen.BOXES, v.screen) }

    @Test fun `elegir cada caja y capturarla`() {
        var saved: Choice? = null
        v = CabinView(v.context, cab, {}) { saved = it }; size(1830, 824); v.connected = true
        openBoxes(); shot("selector")
        tap(150f, 140f); assertEquals(CabinView.Screen.MODELS, v.screen); shot("modelos-raiden")
        tap(460f, 320f); assertEquals(CabinView.Screen.VERSION, v.screen); shot("version"); tap(700f, 220f); assertEquals(5, cab.maxRetarder); assertEquals("21", cab.choice.model!!.number); assertEquals(CabinView.Screen.CABIN, v.screen); assertEquals(cab.choice, saved)
        tap(700f, 50f); press(0, 572f, 236f); drag(0, 454f, 236f); drag(0, 454f, 300f); assertEquals("L13", cab.gear); shot("caja-1")
        drag(0, 454f, 236f); assertEquals("cruzar neutral no lo manda", "L13", cab.gear); lift(0); assertEquals("N", cab.gear)
        openBoxes(); tap(450f, 140f); shot("modelos-automatica"); tap(650f, 30f); shot("modelos-automatica-2"); tap(650f, 30f); tap(100f, 90f); assertNull(cab.choice.model); assertEquals(Box.AUTOMATIC, cab.choice.box)
        tap(490f, 330f); assertEquals("D", cab.gear); shot("caja-2"); tap(490f, 200f)
        openBoxes(); tap(750f, 140f); tap(200f, 220f); assertEquals(Box.EATON10, cab.choice.box)
        tap(660f, 60f); press(0, 572f, 261f); drag(0, 678f, 261f); drag(0, 678f, 380f); assertEquals("10", cab.gear); shot("caja-3"); drag(0, 678f, 261f); lift(0)
        openBoxes(); tap(150f, 320f); tap(120f, 220f); assertEquals(Box.EATON13, cab.choice.box); shot("caja-4-bajo")
        tap(660f, 60f); tap(500f, 60f); press(0, 572f, 261f); drag(0, 572f, 130f); assertEquals("5H", cab.gear); shot("caja-4"); drag(0, 572f, 261f); lift(0)
        openBoxes(); tap(750f, 320f); shot("modelos-otras"); tap(460f, 100f); tap(200f, 220f); assertEquals("EATON 15", cab.choice.model!!.id)
        press(0, 572f, 236f); drag(0, 454f, 236f); drag(0, 454f, 300f); assertEquals("DR1", cab.gear); shot("caja-6"); drag(0, 454f, 236f); lift(0)
        openBoxes(); tap(450f, 320f); shot("version-18"); tap(100f, 220f); assertEquals(Choice.FACTORY, cab.choice); assertEquals(Choice.FACTORY, saved)
        // Un teléfono angosto.
        size(1280, 720); shot("angosto-caja-5"); cab.choose(Choice(Box.SEQUENTIAL)); shot("angosto-caja-1")
        cab.choose(Choice(Box.OTHER, Model.OTHERS[6])); shot("angosto-caja-6"); cab.choose(Choice(Box.AUTOMATIC)); shot("angosto-caja-2")
        v.screen = CabinView.Screen.BOXES; shot("angosto-selector"); tap(450f, 130f); shot("angosto-modelos")
    }
    @Test fun `con gas o marcha no abre el selector y lo dice`() {
        press(0, 868f, 145f); press(1, 126f, 375f); lift(1)
        assertEquals(CabinView.Screen.CABIN, v.screen); assertEquals(1f, cab.gas, .01f); assertTrue("gas" in v.notice); shot("aviso"); lift(0)
        press(0, 572f, 261f); drag(0, 572f, 130f); lift(0); tap(126f, 375f)
        assertEquals(CabinView.Screen.CABIN, v.screen); assertTrue("neutral" in v.notice)
    }
    @Test fun `secuencial con gas y volante a la vez`() {
        cab.choose(Choice(Box.SEQUENTIAL)); cab.toggleMode()
        press(0, 868f, 145f); press(1, 242f, 90f); drag(1, 372f, 220f)
        press(2, 653f, 182f); drag(2, 653f, 130f); drag(2, 653f, 120f); drag(2, 653f, 182f); drag(2, 653f, 130f); assertEquals("L2", cab.gear)
        drag(2, 653f, 290f); assertEquals("L1", cab.gear); lift(2); assertEquals(0f, cab.lever.y, 0f)
        assertEquals(1f, cab.gas, .01f); assertEquals(90f, cab.wheel.angle, .5f); lift(1); lift(0)
    }
    @Test fun `mantener N empareja y un toque corto no`() {
        ShadowChoreographer.setPaused(true) // en pantalla de verdad: sin ella Android no cuenta el tiempo del toque
        val a = Robolectric.buildActivity(android.app.Activity::class.java).setup().get(); a.setContentView(v); idle(50); size(1830, 824)
        cab.choose(Choice(Box.SEQUENTIAL)); tap(572f, 236f); idle(1000); assertEquals("", v.notice)
        press(0, 572f, 236f); idle(700); assertTrue("emparejada" in v.notice); lift(0)
    }
    @Test fun `atras sale de la eleccion paso a paso`() {
        assertFalse(v.back()); openBoxes(); tap(150f, 140f); assertTrue(v.back()); assertEquals(CabinView.Screen.BOXES, v.screen)
        tap(830f, 30f); assertEquals(CabinView.Screen.CABIN, v.screen)
    }
    @Test fun `la app recuerda la caja al abrir`() {
        ShadowChoreographer.setPaused(true)
        fun viewOf(a: MainActivity) = (a.findViewById<android.view.ViewGroup>(android.R.id.content)).getChildAt(0) as CabinView
        val a = Robolectric.buildActivity(MainActivity::class.java).setup()
        v = viewOf(a.get()); size(1830, 824)
        openBoxes(); tap(750f, 320f); tap(650f, 100f); a.pause().stop().destroy()
        assertEquals("6:MAXITORQUE 5", a.get().getSharedPreferences("cabina", 0).getString("caja", null))
        val b = Robolectric.buildActivity(MainActivity::class.java).setup()
        v = viewOf(b.get()); size(1830, 824); tap(653f, 280f); b.pause().stop().destroy()
        assertTrue("no recordó la caja", shownGear() == "R")
    }
    private fun shownGear(): String = (CabinView::class.java.getDeclaredField("cab").apply { isAccessible = true }.get(v) as Cab).gear
    @Test fun `la actividad abre y cierra`() {
        ShadowChoreographer.setPaused(true) // los cuadros avanzan a mano; si no, el bucle de dibujo no termina
        ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup()
        repeat(5) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, java.util.concurrent.TimeUnit.MILLISECONDS) }
        a.pause().stop().destroy()
    }
}
