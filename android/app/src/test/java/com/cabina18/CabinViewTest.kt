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
    private fun press(id: Int, x: Float, y: Float) { down[id] = x to y; send(MotionEvent.ACTION_DOWN, id) }
    private fun drag(id: Int, x: Float, y: Float) { down[id] = x to y; send(MotionEvent.ACTION_MOVE, id) }
    private fun lift(id: Int) { send(MotionEvent.ACTION_UP, id); down.remove(id) }
    private fun shot(name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots").mkdirs(); File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `gas, volante y cambio a la vez`() {
        press(0, 868f, 313f); assertEquals(0f, cab.gas, .01f)
        drag(0, 868f, 313f - 168f); assertEquals(1f, cab.gas, .01f)
        press(1, 242f, 90f); drag(1, 372f, 220f); assertEquals(90f, cab.wheel.angle, .5f)
        press(2, 572f, 251f); drag(2, 678f, 251f); drag(2, 678f, 380f); assertEquals("4L", cab.shifter.gear)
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
        press(0, 820f, 250f); lift(0); assertEquals(2, cab.jake)
        press(0, 250f, 330f); assertTrue(Btn.AIR_HORN in cab.held); shot("tablero_activo"); lift(0); assertTrue(cab.held.isEmpty())
        press(0, 620f, 340f); lift(0); assertEquals(CabinView.Screen.CABIN, v.screen)
    }
    @Test fun `pantallas de otras proporciones`() { shot("reposo"); size(2400, 1080); shot("20x9"); size(1920, 1200); shot("tableta") }
    @Test fun `la actividad abre y cierra`() {
        ShadowChoreographer.setPaused(true) // los cuadros avanzan a mano; si no, el bucle de dibujo no termina
        ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup()
        repeat(5) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, java.util.concurrent.TimeUnit.MILLISECONDS) }
        a.pause().stop().destroy()
    }
}
