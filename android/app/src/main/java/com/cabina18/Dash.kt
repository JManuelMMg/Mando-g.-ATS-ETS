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
            if (cab.page == Page.LIGHTS) { panel(c, 12f, 7f, 228f, 351f); panel(c, 236f, 7f, 496f, 351f)
                v.icon(c, R.drawable.ic_limpia, 120f, 40f, 38f, if (cab.wipers > 0) AMBER else CREAM); v.text(c, "LIMPIAPARABRISAS", 120f, 76f, 20f, CREAM)
                state(c, 120f, 113f, 34f, level("limpia", cab.wipers), v.missing(Page.WIPER_OFF), unknown = "limpia" !in v.sliding && !cab.wipersKnown); wipers(c, WIDE, 188f, 160f)
                beam(c); strobes(c, 714f, 7f, 189f, 344f) }
            if (cab.page == Page.GAME) wheelSettings(c)
        }
        each { k, x, y, w, h -> rocker(c, k, x, y, w, h) }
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
        val color = if (off) OFF else if (on) INK else AMBER
        v.icon(c, R.drawable.ic_estrobo, x + w / 2, y + h * .42f, 104f, color)
        v.text(c, "ESTROBOS", x + w / 2, y + h * .68f, 34f, color)
    }

    /** El nivel que se ve: el del dedo, o el que quedó. */
    private fun level(name: String, now: Int) = v.sliding[name] ?: now
    private fun state(c: Canvas, x: Float, y: Float, size: Float, n: Int, off: Boolean = false, align: Paint.Align = Paint.Align.CENTER, unknown: Boolean = false) =
        v.text(c, if (unknown) "ENCENDIDO" else if (n == 0) "APAGADO" else "NIVEL $n", x, y, size, if (off) OFF else if (n > 0) AMBER else DIM, align = align)
    /** Nombre a la izquierda y estado a la derecha, arriba de un deslizador chico. */
    private fun head(c: Canvas, s: String, l: Float, r: Float, y: Float, n: Int, off: Boolean = false) { v.text(c, s, l, y, 16f, CREAM, align = Paint.Align.LEFT); state(c, r, y, 16f, n, off, Paint.Align.RIGHT) }
    private fun wipers(c: Canvas, l: Float, w: Float, y: Float) = v.slide(c, "limpia", l, w, y, cab.wipers, Page.WIPER_LEVELS, v.missing(Page.WIPER_OFF))
    private fun jake(c: Canvas, l: Float, w: Float, y: Float) = v.slide(c, "motor", l, w, y, cab.jake, 3, false)
    private fun retarderSlide(c: Canvas, l: Float, w: Float, y: Float) = v.slide(c, "retardador", l, w, y, cab.retarder, cab.maxRetarder, v.missing(Cab.RETARDER_0))

    /** Perilla metida en una pieza: gira hasta [deg]. */
    private fun knob(c: Canvas, x: Float, y: Float, r: Float, deg: Float) {
        v.shadow(c, x, y + 4, r * 1.35f); val p = v.p; p.style = Paint.Style.FILL; p.color = 0xFFD5D7D9.toInt(); c.drawCircle(x, y, r, p)
        v.img(c, R.drawable.knob, x - r * .94f, y - r * .94f, r * 1.88f, r * 1.88f)
        c.save(); c.rotate(deg, x, y); v.box(c, x - r * .07f, y - r * .85f, x + r * .07f, y - r * .3f, r * .07f, AMBER); c.restore()
    }
    /** Perilla de luces: gira entre OFF, POSICIÓN, BAJAS y ALTAS. Sin el botón 42 en vJoy quedan ALTAS (17) y el centro (16). */
    private fun beam(c: Canvas) {
        val off = v.missing(Page.LIGHTS_OFF); val now = level("luces", cab.beam)
        v.icon(c, if (now == 3) R.drawable.ic_altas else R.drawable.ic_luces, BX, 32f, 30f, if (now > 0) AMBER else CREAM); v.text(c, "LUCES", BX, 60f, 20f, CREAM)
        for (i in 0..3) {
            val a = Math.toRadians(BEAM[i].toDouble()); val px = BX + sin(a).toFloat() * 86; val py = BY - cos(a).toFloat() * 88; val dead = off && i < 3; val on = !dead && (i == now || off && Btn.HIGH in cab.on)
            v.box(c, px - 36, py - 19, px + 36, py + 19, 9f, if (on) AMBER else 0xFF2B2C2F.toInt()); v.frame(c, px - 36, py - 19, px + 36, py + 19, 9f, 1.5f, if (dead) OFF else if (on) AMBER else CHROME)
            v.text(c, BEAMS[i], px, py, 18f, if (dead) OFF else if (on) INK else CREAM)
        }
        knob(c, BX, BY, 44f, BEAM[now])
        v.text(c, if (now == 0) "APAGADAS" else BEAMS[now], BX, 290f, 32f, if (now > 0) AMBER else DIM); v.text(c, "TOCA EL CENTRO: SIGUIENTE LUZ", BX, 326f, 16f, DIM)
    }
    /** JUEGO: cuánto gira el volante y qué tan rápido vuelve. */
    private fun wheelSettings(c: Canvas) {
        val w = cab.wheel
        panel(c, 12f, 124f, 182f, 351f); v.text(c, "GIRO DEL VOLANTE", 97f, 146f, 18f, CREAM)
        Wheel.TURNS.forEachIndexed { i, n -> v.key(c, 22f + i % 2 * 77, 166f + i / 2 * 62, 73f, "$n°", n == w.turn, 52f) }
        v.text(c, "${w.turn / 2}° POR LADO", 97f, 318f, 18f, AMBER)
        panel(c, 733f, 124f, 903f, 351f); v.text(c, "REGRESO AL CENTRO", 818f, 146f, 18f, CREAM)
        for ((i, name) in listOf("NORMAL", "RÁPIDO").withIndex()) v.key(c, 743f, 166f + i * 62, 150f, name, w.fast == (i == 1), 52f)
        v.text(c, "${w.speed.toInt()}° POR SEGUNDO", 818f, 318f, 18f, AMBER)
    }

    /** FRENOS Y EJES: el retardador, con el mismo nivel que en la placa, y el freno de motor. */
    private fun retarder(c: Canvas) {
        panel(c, 12f, 7f, 228f, 237f); panel(c, 12f, 245f, 228f, 351f); v.text(c, "RETARDADOR", 120f, 27f, 20f, CREAM)
        v.key(c, 22f, 178f, 94f, "", cab.lit(Btn.RET_DOWN), 48f); v.key(c, 124f, 178f, 94f, "", Btn.RET_UP in cab.held, 48f)
        v.text(c, "−", 69f, 202f, 40f, CREAM); v.text(c, "+", 171f, 202f, 40f, CREAM)
        if (cab.maxRetarder == 0) listOf("La caja elegida no", "lleva retardador.", "Si tu camión sí lo trae,", "− y + mueven su nivel.").forEachIndexed { i, s -> v.text(c, s, 120f, 62f + i * 27, 20f, if (i < 2) CREAM else DIM) }
        else { state(c, 120f, 61f, 34f, level("retardador", cab.retarder)); v.text(c, "DE ${cab.maxRetarder}", 120f, 89f, 15f, DIM); retarderSlide(c, WIDE, 188f, 124f) }
        head(c, "FRENO DE MOTOR", 24f, 216f, 269f, level("motor", cab.jake)); jake(c, WIDE, 188f, 302f)
    }

    private fun main(c: Canvas) {
        valve(c, 3f, "FRENO DE PARQUEO", Btn.PARK, R.drawable.park, v.vivid)
        valve(c, 179f, "AIRE DEL REMOLQUE", Btn.TRAILER, R.drawable.trail, v.pic)
        val run = Btn.ENGINE in cab.on
        v.shadow(c, 762f, 90f, 68f); v.img(c, if (run) R.drawable.motor_on else R.drawable.motor_off, 704f, 27f, 116f, 116f)
        v.text(c, "MOTOR", 762f, 85f, 20f, Color.WHITE)
        if (run) { v.text(c, "EN", 861f, 75f, 17f, AMBER); v.text(c, "MARCHA", 861f, 94f, 17f, AMBER) } else v.text(c, "APAGADO", 861f, 85f, 17f, CREAM)
        v.text(c, "CRUCERO", 702f, 185f, 16f, CREAM, align = Paint.Align.LEFT); v.text(c, if (Btn.CRUISE in cab.on) "PUESTO" else "APAGADO", 892f, 185f, 16f, if (Btn.CRUISE in cab.on) AMBER else DIM, align = Paint.Align.RIGHT)
        v.key(c, 702f, 199f, 52f, "−", cab.lit(Btn.CRUISE_DOWN), 46f); v.key(c, 760f, 199f, 74f, if (Btn.CRUISE in cab.on) "ON" else "OFF", Btn.CRUISE in cab.on, 46f); v.key(c, 840f, 199f, 52f, "+", cab.lit(Btn.CRUISE_UP), 46f)
        for ((i, k) in MORE.withIndex()) { v.key(c, 702f + i * 98, 281f, 92f, "", cab.lit(k.first), 54f); v.text(c, k.second, 748f + i * 98, 308f, 18f, if (v.missing(k.first)) OFF else if (cab.lit(k.first)) INK else CREAM) }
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
        // Deslizadores y perilla: el dedo es suyo, mover de lado no cambia de página.
        slider(x, y)?.let { return it() }
        return swipe(x, y, control(x, y))
    }
    private fun slider(x: Float, y: Float): (() -> Grip?)? {
        fun wipers(l: Float, w: Float) = { v.grabSlide("limpia", l, w, Page.WIPER_LEVELS, x, { Page.WIPER_OFF + it }, cab::setWipers) }
        fun jake(l: Float, w: Float) = { v.grabSlide("motor", l, w, 3, x, { Btn.JAKE_UP }, cab::setJake) }
        fun retarder(l: Float, w: Float): (() -> Grip?)? = if (cab.maxRetarder > 0) ({ v.grabRetarder(l, w, x) }) else null
        return when (cab.page) {
            Page.LIGHTS -> if (x < 232 && y in 92f..236f) wipers(WIDE, 188f) else if (x in 236f..498f) ({ beam(x, y) }) else null
            Page.BRAKES -> if (x >= 232) null else if (y > 241) jake(WIDE, 188f) else if (y in 92f..173f) retarder(WIDE, 188f) else null
            else -> null
        }
    }
    /** Girar la perilla o tocar un estado lo pone al soltar; un toque en el centro avanza uno con el botón 16. */
    private fun beam(x0: Float, y0: Float): Grip? {
        return v.own("luces") {
            v.tick(); var turned = false
            val mv = { x: Float, y: Float ->
                val dx = x - BX; val dy = y - BY
                if (hypot(dx, dy) > 44) { turned = true; val a = Math.toDegrees(atan2(dx, -dy).toDouble()); val i = (0..3).minByOrNull { abs(a - BEAM[it]) }!!; if (v.sliding.put("luces", i) != i) v.tick() }
            }
            mv(x0, y0)
            Grip(mv, { v.sliding.remove("luces") }) {
                val i = v.sliding.remove("luces")
                if (!turned || i == null) cab.nextLight()
                else if (!v.missing(Page.LIGHTS_OFF)) cab.setBeam(i)
                else if (i == 3) cab.toggle(Btn.HIGH) else v.lacks(Page.LIGHTS_OFF)
            }
        }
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
        if (v.missing(b)) { v.lacks(b); return null }
        v.tick(); return Grip(drop = {}) { action() }
    }
    private fun touch(k: Control): Grip? = if (k.kind == Kind.HOLD && !v.missing(k.button)) v.hold(k.button) else press(k.button) { cab.tap(k) }

    private fun step(up: Boolean): Grip? = if (cab.maxRetarder == 0) v.hold(if (up) Btn.RET_UP else Btn.RET_DOWN) else press(0) { cab.stepRetarder(up) }

    private fun control(x: Float, y: Float): Grip? {
        each { k, l, t, w, h -> if (x in l - 4..l + w + 4 && y in t - 4..t + h + 4) return touch(k) }
        if (cab.page == Page.LIGHTS) return if (x >= 708) press(Page.STROBE) { cab.toggle(Page.STROBE) } else null
        if (cab.page == Page.BRAKES && x < 232) {
            return if (y in 174f..232f) step(x > 120) else null
        }
        if (cab.page == Page.GAME && y > 120) {
            val low = y >= 222; if (y !in 162f..284f) return null
            fun set(change: () -> String?) = press(0) { change()?.let(v::say) ?: v.save() }
            return if (x in 18f..178f) set { cab.setWheel(turn = Wheel.TURNS[(if (low) 2 else 0) + if (x > 97) 1 else 0]) } else if (x in 739f..897f) set { cab.setWheel(fast = low) } else null
        }
        if (cab.page != Page.MAIN) return null
        return when {
            x < 187 -> (if (y < 181) Btn.PARK else Btn.TRAILER).let { b -> press(b) { cab.toggle(b) } }
            x < 687 -> null
            y < 167 -> press(Btn.ENGINE) { cab.toggle(Btn.ENGINE) }
            y > 260 -> MORE[if (x < 797) 0 else 1].first.let { b -> press(b) { cab.pulses.press(b) } }
            x < 757 -> v.hold(Btn.CRUISE_DOWN)
            x < 837 -> press(Btn.CRUISE) { cab.toggle(Btn.CRUISE) }
            else -> v.hold(Btn.CRUISE_UP)
        }
    }
    companion object {
        private const val TAB = 129.5f
        private const val WIDE = 26f
        /** Las otras dos teclas del crucero, en la principal. */
        private val MORE = listOf(Page.RESUME to "RETOMAR", Page.ADAPTIVE to "ADAPTATIVO")
        private const val BX = 366f; private const val BY = 182f
        private val BEAM = floatArrayOf(-100f, -33f, 33f, 100f)
        private val BEAMS = listOf("OFF", "POSICIÓN", "BAJAS", "ALTAS")
        /** Color de lo que no puede funcionar. */
        const val OFF = 0xFF55565A.toInt()
        private val EXTRA = listOf(Control(Page.WIPER_BACK, "BAJAR\nUN NIVEL", R.drawable.ic_rm, Kind.TAP), Control(Btn.WIPERS, "SIGUIENTE\nNIVEL", R.drawable.ic_limpia, Kind.TAP))
    }
}
