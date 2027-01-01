package com.cabina18

import android.graphics.*
import android.os.SystemClock
import com.cabina18.CabinView.Companion.AMBER
import com.cabina18.CabinView.Companion.CHROME
import com.cabina18.CabinView.Companion.CREAM
import com.cabina18.CabinView.Companion.DIM
import com.cabina18.CabinView.Companion.H
import com.cabina18.CabinView.Companion.INK
import com.cabina18.CabinView.Companion.W
import com.cabina18.CabinView.Grip
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** El tablero por páginas: pestañas abajo, o deslizar de lado. La PC repite este dibujo en pc/tablero.go. */
internal class Dash(private val v: CabinView, private val cab: Cab) {
    private val src = Rect(); private val dst = RectF()

    // ---------- Dibujo ----------

    fun draw(c: Canvas) {
        if (cab.page == Page.MAIN) { v.img(c, R.drawable.bg2, 0f, 0f, W, Page.TABS); main(c) }
        else {
            v.img(c, R.drawable.bg3, 0f, 0f, W, Page.TABS)
            if (cab.page == Page.BRAKES) retarder(c)
            if (cab.page == Page.LIGHTS) { panel(c, 12f, 7f, 228f, 351f); knob(c, 120f, 137f); strobes(c, 714f, 7f, 189f, 344f) }
        }
        each { k, x, y, w, h -> if (k.button == Page.STROBE) strobes(c, x, y, w, h) else rocker(c, k, x, y, w, h) }
        tabs(c)
    }

    private inline fun each(f: (Control, Float, Float, Float, Float) -> Unit) {
        cab.page.rows.forEachIndexed { r, row -> row.forEachIndexed { i, k -> val (x, y, w, h) = cab.page.place(r, i); f(k, x, y, w, h) } }
        if (cab.page == Page.LIGHTS) EXTRA.forEachIndexed { i, k -> f(k, 20f + i * 102, 241f, 98f, 102f) }
    }

    private fun tabs(c: Canvas) {
        v.box(c, 0f, Page.TABS, W, H, 0f, INK); v.box(c, 0f, Page.TABS, W, Page.TABS + 1.5f, 0f, CHROME)
        for (i in 0..Page.entries.size) {
            val x = 6 + i * TAB; val on = i > 0 && cab.page.ordinal == i - 1
            v.key(c, x, 367f, TAB - 5, "", on, 39f)
            if (i == 0) { v.icon(c, R.drawable.ic_volante, x + 24, 387f, 26f, AMBER); v.text(c, "VOLANTE", x + 76, 387f, 18f, AMBER) }
            else v.text(c, Page.entries[i - 1].title, x + (TAB - 5) / 2, 387f, 17f, if (on) INK else CREAM)
        }
    }

    /** Botón de tablero de cualquier ancho: se estira entre las esquinas y la luz, que no se deforman. */
    private fun rocker(c: Canvas, k: Control, x: Float, y: Float, w: Float, h: Float) {
        val off = v.missing(k.button); val on = cab.lit(k.button) && !off
        v.box(c, x + 1, y + 5, x + w - 1, y + h + 5, 14f, 0x90000000.toInt())
        slices(c, if (on) R.drawable.rocker_on else R.drawable.rocker_off, x, y, w, h)
        val color = if (off) OFF else if (on) AMBER else CREAM
        val lines = k.label.split("\n"); val two = lines.size == 2
        v.icon(c, k.icon, x + w / 2, y + h * if (two) .39f else .46f, if (two) 30f else 34f, color)
        lines.forEachIndexed { i, s -> v.text(c, s, x + w / 2, y + h * (if (two) .6f + i * .155f else .74f), if (w < 100) 15.5f else 16.5f, color) }
    }
    private fun slices(c: Canvas, id: Int, x: Float, y: Float, w: Float, h: Float) {
        val b = v.bmp(id); val k = h / b.height; val s = (w - 270 * k) / 2 // 60 + 150 + 60 quedan fijos
        val from = intArrayOf(0, 60, 153, 303, 396, b.width); val wide = floatArrayOf(60 * k, s, 150 * k, s, 60 * k); var at = x
        for (i in 0..4) { src.set(from[i], 0, from[i + 1], b.height); dst.set(at, y, at + wide[i] + if (i < 4) .3f else 0f, y + h); c.drawBitmap(b, src, dst, v.pic); at += wide[i] }
    }
    private fun panel(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        v.box(c, l, t, r, b, 14f, 0xFF161617.toInt()); v.frame(c, l, t, r, b, 14f, 2.5f, CHROME)
    }

    /** Estrobos en ámbar, apagados oscuro y encendidos brillante. */
    private fun strobes(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val off = v.missing(Page.STROBE); val on = cab.lit(Page.STROBE) && !off; val p = v.p
        v.box(c, x + 1, y + 5, x + w - 1, y + h + 5, 14f, 0x90000000.toInt())
        p.style = Paint.Style.FILL; p.color = Color.BLACK
        p.shader = LinearGradient(0f, y, 0f, y + h, if (on) 0xFFFFD27A.toInt() else 0xFF4A3410.toInt(), if (on) 0xFFF09A1C.toInt() else 0xFF2A1D08.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(x, y, x + w, y + h, 14f, 14f, p); p.shader = null
        v.frame(c, x, y, x + w, y + h, 14f, 2.5f, if (off) OFF else AMBER)
        val color = if (off) OFF else if (on) INK else AMBER; val big = w > 120
        v.icon(c, R.drawable.ic_estrobo, x + w / 2, y + h * .42f, if (big) 104f else 38f, color)
        v.text(c, "ESTROBOS", x + w / 2, y + h * if (big) .68f else .74f, if (big) 34f else 17f, color)
    }

    /** Perilla del limpiaparabrisas: cada nivel se toca directo. */
    private fun knob(c: Canvas, x: Float, y: Float) {
        v.icon(c, R.drawable.ic_limpia, x, y - 104, 26f, if (cab.lit(Btn.WIPERS)) AMBER else CREAM)
        v.text(c, "LIMPIAPARABRISAS", x, y + 89, 17f, CREAM)
        for (i in 0..Page.WIPER_LEVELS) {
            val a = angle(i); val px = x + sin(a) * 68; val py = y + 4 - cos(a) * 66; val on = i == cab.wipers; val off = v.missing(Page.WIPER_OFF + i)
            v.box(c, px - 24, py - 21.5f, px + 24, py + 21.5f, 10f, if (on && !off) AMBER else 0xFF2B2C2F.toInt())
            v.frame(c, px - 24, py - 21.5f, px + 24, py + 21.5f, 10f, 1.5f, if (off) OFF else if (on) AMBER else CHROME)
            v.text(c, if (i == 0) "OFF" else "$i", px, py, if (i == 0) 18f else 24f, if (off) OFF else if (on) INK else CREAM)
        }
        v.shadow(c, x, y + 8, 46f); val p = v.p; p.style = Paint.Style.FILL; p.color = 0xFFD5D7D9.toInt(); c.drawCircle(x, y + 4, 35f, p)
        v.img(c, R.drawable.knob, x - 33, y - 29, 66f, 66f)
        c.save(); c.rotate(Math.toDegrees(angle(cab.wipers).toDouble()).toFloat(), x, y + 4); v.box(c, x - 2.5f, y - 25, x + 2.5f, y - 6, 2.5f, AMBER); c.restore()
    }
    private fun angle(i: Int) = Math.toRadians(-116.0 + i * 58).toFloat()

    /** Retardador: el mismo nivel que en la placa. */
    private fun retarder(c: Canvas) {
        panel(c, 12f, 7f, 228f, 351f); v.text(c, "RETARDADOR", 120f, 27f, 20f, CREAM)
        val n = cab.maxRetarder
        v.key(c, 22f, 44f, 62f, "", cab.lit(Btn.RET_DOWN), 62f); v.key(c, 156f, 44f, 62f, "", Btn.RET_UP in cab.held, 62f)
        v.text(c, "−", 53f, 75f, 44f, CREAM); v.text(c, "+", 187f, 75f, 44f, CREAM)
        if (n == 0) {
            listOf("La caja elegida no", "lleva retardador.", "", "Si tu camión sí lo trae,", "− y + mueven su nivel.").forEachIndexed { i, s -> v.text(c, s, 120f, 150f + i * 26, 20f, if (i < 2) CREAM else DIM) }
            return
        }
        v.text(c, "${cab.retarder}", 120f, 70f, 58f, if (cab.retarder > 0) AMBER else CREAM); v.text(c, "DE $n", 120f, 104f, 15f, DIM)
        for (i in 0..n) level(i, n).let { v.bar(c, it[0], it[1], it[2], it[3], i, n) }
    }
    /** Sitio de la barra de un nivel en el panel. */
    private fun level(i: Int, n: Int): FloatArray {
        val cols = if (n < 6) 2 else 3; val rows = (n + cols) / cols; val w = 200f / cols; val h = 228f / rows
        return floatArrayOf(22 + i % cols * w, 120 + i / cols * h, w - 5, h - 6)
    }

    private fun main(c: Canvas) {
        valve(c, 3f, "FRENO DE PARQUEO", Btn.PARK, R.drawable.park, v.vivid)
        valve(c, 179f, "AIRE DEL REMOLQUE", Btn.TRAILER, R.drawable.trail, v.pic)
        panel(c, 488.8f, 7f, 680f, 234f); knob(c, 584.4f, 131f)
        val run = Btn.ENGINE in cab.on
        v.shadow(c, 762f, 90f, 68f); v.img(c, if (run) R.drawable.motor_on else R.drawable.motor_off, 704f, 27f, 116f, 116f)
        v.text(c, "MOTOR", 762f, 85f, 20f, Color.WHITE)
        if (run) { v.text(c, "EN", 861f, 75f, 17f, AMBER); v.text(c, "MARCHA", 861f, 94f, 17f, AMBER) } else v.text(c, "APAGADO", 861f, 85f, 17f, CREAM)
        v.text(c, "FRENO DE MOTOR", 702f, 186f, 16f, CREAM, align = Paint.Align.LEFT)
        for (i in 0..3) v.key(c, 702 + i * 49f, 200f, 43f, if (i == 0) "OFF" else "$i", cab.jake == i, 44f)
        v.text(c, "CRUCERO", 702f, 281f, 16f, CREAM, align = Paint.Align.LEFT)
        v.key(c, 702f, 295f, 52f, "−", cab.lit(Btn.CRUISE_DOWN), 44f); v.key(c, 760f, 295f, 74f, if (Btn.CRUISE in cab.on) "ON" else "OFF", Btn.CRUISE in cab.on, 44f); v.key(c, 840f, 295f, 52f, "+", cab.lit(Btn.CRUISE_UP), 44f)
    }
    private fun valve(c: Canvas, y: Float, name: String, b: Int, id: Int, paint: Paint) {
        val on = b in cab.on; val k = if (on) 54f else 47f
        v.text(c, name, 97f, y + 22, 17f, CREAM)
        v.shadow(c, 97f, y + 88 + if (on) 11 else 3, k * .95f); v.img(c, id, 97 - k, y + 88 - k, 2 * k, 2 * k, paint)
        v.text(c, if (on) "PUESTO" else "SUELTO", 97f, y + 155, 17f, if (on) AMBER else CREAM)
    }

    // ---------- Dedos ----------

    fun grab(x: Float, y: Float): Grip? {
        if (y >= Page.TABS) {
            val i = ((x - 3) / TAB).toInt().coerceIn(0, Page.entries.size)
            return v.tap { if (i == 0) v.screen = CabinView.Screen.CABIN else go(i - 1) }
        }
        return swipe(x, y, control(x, y))
    }
    private fun go(i: Int) { val to = Page.entries.getOrNull(i) ?: return; if (to != cab.page) { v.dropFingers(); cab.page = to } }

    /** Deslizar de lado, rápido, cambia de página; si no, el dedo es del control que tocó. */
    private fun swipe(x0: Float, y0: Float, g: Grip?): Grip {
        val start = SystemClock.uptimeMillis(); var gone = false
        return Grip({ x, y ->
            val dx = x - x0
            if (!gone && abs(dx) > 90 && abs(dx) > 2 * abs(y - y0) && SystemClock.uptimeMillis() - start < 600) { gone = true; go(cab.page.ordinal + if (dx < 0) 1 else -1) }
            else if (!gone) g?.move?.invoke(x, y)
        }, { g?.let { (it.drop ?: it.up)() } }) { if (!gone) g?.up?.invoke() }
    }

    /** Los toques cuentan al levantar el dedo, para que deslizar no active nada. Lo que se mantiene, al tocar. */
    private fun press(b: Int, action: () -> Unit): Grip? {
        if (v.missing(b)) { v.say("vJoy no tiene el botón $b: pon 128"); return null }
        v.tick(); return Grip(drop = {}) { action() }
    }
    private fun touch(k: Control): Grip? = if (k.button in Btn.RET_DOWN..Btn.RET_UP && cab.maxRetarder > 0) step(k.button == Btn.RET_UP) else if (k.kind == Kind.HOLD && !v.missing(k.button)) v.hold(k.button) else press(k.button) { cab.tap(k) }

    private fun step(up: Boolean): Grip? = if (cab.maxRetarder == 0) v.hold(if (up) Btn.RET_UP else Btn.RET_DOWN) else press(0) { cab.stepRetarder(up) }

    private fun control(x: Float, y: Float): Grip? {
        each { k, l, t, w, h -> if (x in l - 4..l + w + 4 && y in t - 4..t + h + 4) return touch(k) }
        if (cab.page == Page.LIGHTS) return if (x >= 708) press(Page.STROBE) { cab.toggle(Page.STROBE) } else if (x < 232) wiper(x - 120, y - 141) else null
        if (cab.page == Page.BRAKES && x < 232) {
            if (y < 113) return if (x < 90) step(false) else if (x > 150) step(true) else null
            val n = cab.maxRetarder; if (n == 0) return null
            val i = (0..n).find { k -> level(k, n).let { x < it[0] + it[2] + 3 && y < it[1] + it[3] + 3 } } ?: return null
            val b = Cab.RETARDER_0 + minOf(i, Cab.DIRECT); return press(b) { cab.setRetarder(i) }
        }
        if (cab.page != Page.MAIN) return null
        return when {
            x < 187 -> (if (y < 181) Btn.PARK else Btn.TRAILER).let { b -> press(b) { cab.toggle(b) } }
            x < 687 -> wiper(x - 584.4f, y - 135)
            y < 167 -> press(Btn.ENGINE) { cab.toggle(Btn.ENGINE) }
            y < 262 -> press(Btn.JAKE_UP) { cab.setJake(((x - 699) / 49).toInt().coerceIn(0, 3)) }
            x < 757 -> v.hold(Btn.CRUISE_DOWN)
            x < 837 -> press(Btn.CRUISE) { cab.toggle(Btn.CRUISE) }
            else -> v.hold(Btn.CRUISE_UP)
        }
    }
    /** El nivel cuyo rótulo está hacia donde cae el dedo; el centro de la perilla no hace nada. */
    private fun wiper(dx: Float, dy: Float): Grip? {
        if (hypot(dx, dy) < 28 || dy > 66) return null
        val a = atan2(dx, -dy); val i = (0..Page.WIPER_LEVELS).minByOrNull { abs(a - angle(it)) }!!
        return press(Page.WIPER_OFF + i) { cab.setWipers(i) }
    }

    companion object {
        private const val TAB = 129.5f
        /** Color de lo que no puede funcionar. */
        const val OFF = 0xFF55565A.toInt()
        private val EXTRA = listOf(Control(Page.WIPER_BACK, "BAJAR\nUN NIVEL", R.drawable.ic_rm, Kind.TAP), Control(Btn.WIPERS, "SIGUIENTE\nNIVEL", R.drawable.ic_limpia, Kind.TAP))
    }
}
