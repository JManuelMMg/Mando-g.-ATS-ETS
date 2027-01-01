package com.cabina18

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot

/** Pinta la cabina sobre un lienzo fijo de 915 x 412 y reparte los dedos entre los controles. */
@SuppressLint("ViewConstructor")
class CabinView(context: Context, private val cab: Cab, private val onConnectionTap: () -> Unit = {}) : View(context) {
    enum class Screen { CABIN, DASH }

    var screen = Screen.CABIN
        set(v) { if (field != v) { dropFingers(); field = v; invalidate() } }
    var connected = false

    /** Lo que hace un dedo desde que toca hasta que se levanta. */
    private class Grip(val move: (Float, Float) -> Unit = { _, _ -> }, val up: () -> Unit = {})
    private val grips = HashMap<Int, Grip>()
    private val busy = HashSet<String>()

    private var scale = 1f; private var ox = 0f; private var oy = 0f

    private val narrow = resources.getFont(R.font.barlow_condensed_bold)
    private val plateFont = resources.getFont(R.font.plate_bold)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pic = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val vivid = Paint(pic).apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.5f) }) }
    private val bitmaps = HashMap<Int, Bitmap>()
    private val dst = RectF()
    private val path = Path()

    init { isHapticFeedbackEnabled = true }

    private fun bmp(id: Int) = bitmaps.getOrPut(id) { BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false }).also { it.setHasMipMap(true) } }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        scale = minOf(w / W, h / H); ox = (w - W * scale) / 2; oy = (h - H * scale) / 2
    }

    // ---------- Dibujo ----------

    override fun onDraw(c: Canvas) {
        c.drawColor(BACK)
        c.translate(ox, oy); c.scale(scale, scale); c.clipRect(0f, 0f, W, H)
        if (screen == Screen.CABIN) drawCabin(c) else drawDash(c)
    }

    private fun img(c: Canvas, id: Int, x: Float, y: Float, w: Float, h: Float, paint: Paint = pic) {
        dst.set(x, y, x + w, y + h); c.drawBitmap(bmp(id), null, dst, paint)
    }
    private fun text(c: Canvas, s: String, x: Float, cy: Float, size: Float, color: Int, font: Typeface = narrow, align: Paint.Align = Paint.Align.CENTER) {
        t.typeface = font; t.textSize = size; t.color = color; t.textAlign = align
        c.drawText(s, x, cy + size * .355f, t)
    }
    private fun box(c: Canvas, l: Float, top: Float, r: Float, b: Float, radius: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; c.drawRoundRect(l, top, r, b, radius, radius, p) }
    private fun shadow(c: Canvas, x: Float, y: Float, r: Float) {
        p.style = Paint.Style.FILL; p.color = Color.BLACK // el alfa del color también afecta al degradado
        p.shader = RadialGradient(x, y, r, intArrayOf(0xF0000000.toInt(), 0xB0000000.toInt(), 0), floatArrayOf(0f, .72f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p); p.shader = null
    }
    private fun icon(c: Canvas, id: Int, cx: Float, cy: Float, size: Float, color: Int) {
        val d = context.getDrawable(id)!!.mutate(); d.setTint(color)
        d.setBounds((cx - size / 2).toInt(), (cy - size / 2).toInt(), (cx + size / 2).toInt(), (cy + size / 2).toInt()); d.draw(c)
    }

    private fun drawCabin(c: Canvas) {
        img(c, R.drawable.bg1, 0f, 0f, W, H)
        drawPedal(c, 13f, "EMBRAGUE", cab.clutch, false)
        drawPedal(c, 754f, "FRENO", cab.brake, false)
        drawPedal(c, 834f, "GAS", cab.gas, true)
        arrow(c, 123f, -1, cab.signal == Btn.LEFT); arrow(c, 295f, 1, cab.signal == Btn.RIGHT)
        text(c, cab.shifter.gear, 209f, 36f, 34f, AMBER)
        p.style = Paint.Style.FILL; p.color = if (connected) GREEN else RED; c.drawCircle(246f, 24f, 4f, p)
        icon(c, R.drawable.ic_grid, 362f, 36f, 30f, CREAM)
        drawWheel(c)
        drawPlate(c)
    }

    private fun drawPedal(c: Canvas, x: Float, name: String, v: Float, gas: Boolean) {
        text(c, name, x + 34, 30f, 15f, CREAM); text(c, "${(v * 100).toInt()}%", x + 34, 48f, 18f, AMBER)
        box(c, x + 31, 67f, x + 37, 387f, 3f, Color.BLACK)
        val h = pedalHeight(gas); val travel = pedalTravel(gas) * v
        if (v > 0) box(c, x + 31, 387f - travel, x + 37, 387f, 3f, AMBER)
        val top = 391f - h - travel
        box(c, x + 4, top + 5, x + 66, top + h + 7, 14f, 0xA0000000.toInt())
        img(c, if (gas) R.drawable.gas else R.drawable.pedal, x + 3, top, 62f, h)
    }

    private fun arrow(c: Canvas, cx: Float, dir: Int, on: Boolean) {
        path.rewind()
        val pts = floatArrayOf(15f, 0f, 3f, -12f, 3f, -5f, -15f, -5f, -15f, 5f, 3f, 5f, 3f, 12f)
        for (i in pts.indices step 2) { val x = cx + dir * pts[i]; val y = 36 + pts[i + 1]; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        path.close(); p.style = Paint.Style.FILL; p.color = if (on) GREEN else 0xFF8D8A86.toInt(); c.drawPath(path, p)
    }

    private fun drawWheel(c: Canvas) {
        p.style = Paint.Style.STROKE
        for (i in 0..7) { p.strokeWidth = 46f - i * 5; p.color = 0x1C000000; c.drawCircle(WX, WY + 8, 131f, p) }
        c.save(); c.rotate(cab.wheel.angle, WX, WY); img(c, R.drawable.wheel, WX - 150, WY - 150, 300f, 300f); c.restore()
        val horn = Btn.HORN in cab.held; val r = if (horn) 48f else 51f
        img(c, R.drawable.hub, WX - r, WY - r, 2 * r, 2 * r)
        text(c, "CLAXON", WX, WY, 17f, if (horn) AMBER else CREAM)
        box(c, 130f, 382f, 354f, 394f, 6f, 0xFF0B0504.toInt())
        val x = 242 + cab.wheel.angle / Wheel.MAX * 98
        box(c, x - 12, 384f, x + 12, 392f, 4f, AMBER)
    }

    private fun drawPlate(c: Canvas) {
        val s = cab.shifter
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        text(c, "SPLITTER", 415f, 60f, 12f, Color.WHITE, plateFont, Paint.Align.LEFT)
        text(c, "H", 496f, 45f, 17f, if (s.splitHigh) AMBER else DIM, plateFont); text(c, "L", 496f, 75f, 17f, if (s.splitHigh) DIM else AMBER, plateFont)
        img(c, if (s.splitHigh) R.drawable.split_h else R.drawable.split_l, 506f, 24f, 86f, 73f)
        text(c, if (s.waiting) "ESPERA" else "RANGE", 595f, 60f, 12f, if (s.waiting) AMBER else Color.WHITE, plateFont, Paint.Align.LEFT)
        text(c, "HI", 661f, 45f, 17f, if (s.high) AMBER else DIM, plateFont); text(c, "LO", 661f, 75f, 17f, if (s.high) DIM else AMBER, plateFont)
        img(c, if (s.high) R.drawable.range_hi else R.drawable.range_lo, 677f, 20f, 58f, 81f)
        box(c, 417f, 107f, 728f, 108f, 0f, 0xFF55575B.toInt())

        for (x in COLX) box(c, x - 1.5f, CELL_TOP, x + 1.5f, CELL_BOTTOM, 0f, Color.WHITE)
        box(c, COLX[0], GY - 1.5f, COLX[2], GY + 1.5f, 0f, Color.WHITE)
        box(c, 472f, GY - 11, 535f, GY + 11, 0f, INK); text(c, "Neutral", 503f, GY, 17f, Color.WHITE, plateFont)

        val here = s.slot
        cellReverse(c, here == Btn.R)
        cellLow(c, here == Btn.LO)
        cell(c, COLX[1], CELL_TOP, "5", "1", here == Btn.G1); cell(c, COLX[1], CELL_BOTTOM, "6", "2", here == Btn.G2)
        cell(c, COLX[2], CELL_TOP, "7", "3", here == Btn.G3); cell(c, COLX[2], CELL_BOTTOM, "8", "4", here == Btn.G4)

        val kx = GX + s.x * GW; val ky = GT + s.y * GH
        shadow(c, kx, ky + 6, 40f)
        p.style = Paint.Style.FILL; p.color = 0xFFD5D7D9.toInt(); c.drawCircle(kx, ky, 32f, p)
        img(c, R.drawable.knob, kx - 30, ky - 30, 60f, 60f)
        text(c, s.gear, kx, ky, 18f, AMBER, plateFont)
    }

    private inline fun cellFrame(c: Canvas, x: Float, y: Float, top: Int, bottom: Int, inside: () -> Unit) {
        dst.set(x - 37, y - 33, x + 37, y + 33); path.rewind(); path.addRoundRect(dst, 13f, 13f, Path.Direction.CW)
        c.save(); c.clipPath(path)
        box(c, x - 37, y - 33, x + 37, y + 33, 0f, top); if (bottom != top) box(c, x - 37, y, x + 37, y + 33, 0f, bottom)
        inside(); c.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Color.WHITE; c.drawRoundRect(x - 36, y - 32, x + 36, y + 32, 12f, 12f, p)
    }
    private fun half(hot: Boolean, normal: Int) = if (hot) AMBER else normal

    private fun cell(c: Canvas, x: Float, y: Float, hi: String, lo: String, here: Boolean) {
        val eh = cab.shifter.engagedHigh
        cellFrame(c, x, y, half(here && eh, Color.WHITE), half(here && !eh, INK)) {
            val low = if (here && !eh) INK else Color.WHITE
            text(c, hi, x - 15, y - 15.5f, 30f, INK, plateFont); arrows(c, x + 6, y - 15.5f, 14f, INK)
            text(c, lo, x - 15, y + 15.5f, 30f, low, plateFont); arrows(c, x + 6, y + 15.5f, 14f, low)
        }
    }
    private fun cellReverse(c: Canvas, here: Boolean) {
        val x = COLX[0]; val y = CELL_TOP; val eh = cab.shifter.engagedHigh
        cellFrame(c, x, y, half(here && eh, Color.WHITE), half(here && !eh, INK)) {
            c.save(); c.clipRect(x - 37, y - 33, x + 37, y); text(c, "R", x, y, 31f, INK, plateFont); c.restore()
            val low = if (here && !eh) INK else Color.WHITE
            c.save(); c.clipRect(x - 37, y, x + 37, y + 33); text(c, "R", x, y, 31f, low, plateFont); c.restore()
            text(c, "HI", x, y - 22, 14f, INK, plateFont); text(c, "LO", x, y + 22, 14f, low, plateFont)
        }
    }
    private fun cellLow(c: Canvas, here: Boolean) {
        val x = COLX[0]; val y = CELL_BOTTOM; val bg = half(here, Color.WHITE)
        cellFrame(c, x, y, bg, bg) { text(c, "LO", x - 12, y, 27f, INK, plateFont); arrows(c, x + 10, y, 17f, INK) }
    }
    /** H y L con la flecha rellena en la posición actual del splitter. */
    private fun arrows(c: Canvas, x: Float, cy: Float, step: Float, color: Int) {
        for (i in 0..1) {
            val y = cy + (i - .5f) * step
            text(c, if (i == 0) "H" else "L", x + 4, y, 12f, color, plateFont)
            path.rewind(); path.moveTo(x + 21, y - 5); path.lineTo(x + 12.5f, y); path.lineTo(x + 21, y + 5); path.close()
            p.color = color; p.strokeWidth = 1.3f
            p.style = if ((i == 0) == cab.shifter.splitHigh) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            c.drawPath(path, p)
        }
    }

    private class Rocker(val button: Int, val label: String, val icon: Int, val hold: Boolean)
    private val rockers = listOf(
        Rocker(Btn.LIGHTS, "LUCES", R.drawable.ic_luces, false), Rocker(Btn.HIGH, "ALTAS", R.drawable.ic_altas, false),
        Rocker(Btn.HAZARD, "EMERGENCIA", R.drawable.ic_emer, false), Rocker(Btn.WIPERS, "LIMPIADOR", R.drawable.ic_limpia, false),
        Rocker(Btn.ATTACH, "ENGANCHE", R.drawable.ic_eng, true), Rocker(Btn.CAMERA, "CÁMARA", R.drawable.ic_cam, true),
        Rocker(Btn.MAP, "MAPA", R.drawable.ic_mapa, true), Rocker(Btn.ACTIVATE, "ACTIVAR", R.drawable.ic_act, true),
        Rocker(Btn.AIR_HORN, "CORNETA", R.drawable.ic_aire, true), Rocker(Btn.RET_DOWN, "RETARDER −", R.drawable.ic_rm, true),
        Rocker(Btn.RET_UP, "RETARDER +", R.drawable.ic_rp, true), Rocker(0, "VOLANTE", R.drawable.ic_volante, true))
    private fun rockerX(i: Int) = 192 + (i % 4) * 124.75f
    private fun rockerY(i: Int) = 11 + (i / 4) * 134f

    private fun lit(b: Int) = b in cab.on || b in cab.held

    private fun drawDash(c: Canvas) {
        img(c, R.drawable.bg2, 0f, 0f, W, H)
        valve(c, 13f, "FRENO DE PARQUEO", Btn.PARK, R.drawable.park, vivid)
        valve(c, 212f, "AIRE DEL REMOLQUE", Btn.TRAILER, R.drawable.trail, pic)
        rockers.forEachIndexed { i, r ->
            val x = rockerX(i); val y = rockerY(i); val on = lit(r.button); val color = if (on || r.button == 0) AMBER else CREAM
            box(c, x + 1, y + 5, x + 114, y + 127, 14f, 0x90000000.toInt())
            img(c, if (on) R.drawable.rocker_on else R.drawable.rocker_off, x, y, 115f, 122f)
            icon(c, r.icon, x + 57.5f, y + 56, 36f, color); text(c, r.label, x + 57.5f, y + 91, 17f, color)
        }
        val run = Btn.ENGINE in cab.on
        shadow(c, 765f, 105f, 72f); img(c, if (run) R.drawable.motor_on else R.drawable.motor_off, 704f, 37f, 122f, 122f)
        text(c, "MOTOR", 765f, 98f, 20f, Color.WHITE)
        if (run) { text(c, "EN", 864f, 88f, 17f, AMBER); text(c, "MARCHA", 864f, 107f, 17f, AMBER) } else text(c, "APAGADO", 864f, 98f, 17f, CREAM)
        text(c, "FRENO DE MOTOR", 702f, 213f, 16f, CREAM, align = Paint.Align.LEFT)
        for (i in 0..3) key(c, 702 + i * 49f, 230f, 43f, if (i == 0) "OFF" else "$i", cab.jake == i)
        text(c, "CRUCERO", 702f, 321f, 16f, CREAM, align = Paint.Align.LEFT)
        key(c, 702f, 338f, 52f, "−", lit(Btn.CRUISE_DOWN)); key(c, 760f, 338f, 74f, if (lit(Btn.CRUISE)) "ON" else "OFF", lit(Btn.CRUISE)); key(c, 840f, 338f, 52f, "+", lit(Btn.CRUISE_UP))
    }

    private fun valve(c: Canvas, y: Float, name: String, b: Int, id: Int, paint: Paint) {
        val on = b in cab.on; val k = if (on) 60f else 52f
        text(c, name, 97f, y + 20, 17f, CREAM)
        shadow(c, 97f, y + 93 + if (on) 12 else 3, k * .95f); img(c, id, 97 - k, y + 93 - k, 2 * k, 2 * k, paint)
        text(c, if (on) "PUESTO" else "SUELTO", 97f, y + 168, 17f, if (on) AMBER else CREAM)
    }
    private fun key(c: Canvas, x: Float, y: Float, w: Float, s: String, on: Boolean) {
        box(c, x, y + 3, x + w, y + 50, 9f, 0xA0000000.toInt())
        p.style = Paint.Style.FILL; p.color = Color.BLACK // el alfa del color también afecta al degradado
        p.shader = LinearGradient(0f, y, 0f, y + 46, if (on) 0xFFFFC566.toInt() else 0xFF3B3C3F.toInt(), if (on) 0xFFF09A1C.toInt() else 0xFF222325.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(x, y, x + w, y + 46, 9f, 9f, p); p.shader = null
        text(c, s, x + w / 2, y + 23, if (s.length == 1 && !s[0].isDigit()) 26f else 20f, if (on) INK else CREAM)
    }

    // ---------- Dedos ----------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        fun x(i: Int) = (e.getX(i) - ox) / scale
        fun y(i: Int) = (e.getY(i) - oy) / scale
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val g = if (screen == Screen.CABIN) grabCabin(x(i), y(i)) else grabDash(x(i), y(i))
                if (g != null) grips[e.getPointerId(i)] = g
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) grips[e.getPointerId(i)]?.move?.invoke(x(i), y(i))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> grips.remove(e.getPointerId(e.actionIndex))?.up?.invoke()
            MotionEvent.ACTION_CANCEL -> dropFingers()
        }
        invalidate()
        return true
    }

    fun dropFingers() { grips.values.toList().forEach { it.up() }; grips.clear(); busy.clear(); cab.releaseAll() }

    /** Un control, un dedo: el segundo dedo sobre el mismo control se ignora. */
    private fun own(name: String, g: () -> Grip): Grip? {
        if (!busy.add(name)) return null
        val inner = g()
        return Grip(inner.move) { busy.remove(name); inner.up() }
    }
    private fun tick() { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    private fun tap(action: () -> Unit): Grip { tick(); action(); return Grip() }
    private fun hold(b: Int): Grip? = own("b$b") { tick(); cab.held.add(b); Grip(up = { cab.held.remove(b) }) }

    private fun pedal(name: String, gas: Boolean, y0: Float, set: (Float) -> Unit) = own(name) {
        val mv = { _: Float, y: Float -> set(((391 - pedalHeight(gas) / 2 - y) / pedalTravel(gas)).coerceIn(0f, 1f)) }
        mv(0f, y0); Grip(mv) { set(0f) }
    }

    private fun grabCabin(x: Float, y: Float): Grip? = when {
        x < 87 -> pedal("clutch", false, y) { cab.clutch = it }
        x >= 828 -> pedal("gas", true, y) { cab.gas = it }
        x >= 748 -> pedal("brake", false, y) { cab.brake = it }
        x >= 400 && y < 106 -> if (x < 590) tap { cab.shifter.toggleSplit() } else tap { cab.shifter.toggleRange() }
        x >= 400 -> own("lever") {
            val mv = { px: Float, py: Float ->
                val before = cab.shifter.slot
                cab.shifter.move((px - GX) / GW, (py - GT) / GH)
                if (cab.shifter.slot != before) tick()
            }
            mv(x, y); Grip(mv) { cab.shifter.release() }
        }
        y < 66 -> when {
            x < 157 -> tap { cab.turnSignal(Btn.LEFT) }
            x < 261 -> tap(onConnectionTap)
            x < 329 -> tap { cab.turnSignal(Btn.RIGHT) }
            else -> tap { screen = Screen.DASH }
        }
        hypot(x - WX, y - WY) < 50 -> hold(Btn.HORN)
        hypot(x - WX, y - WY) < 165 -> own("wheel") {
            cab.wheel.grab(bearing(x, y)); Grip({ a, b -> if (hypot(a - WX, b - WY) > 20) cab.wheel.move(bearing(a, b)) }) { cab.wheel.release() }
        }
        else -> null
    }
    private fun bearing(x: Float, y: Float) = Math.toDegrees(atan2((y - WY).toDouble(), (x - WX).toDouble())).toFloat()

    private fun grabDash(x: Float, y: Float): Grip? {
        if (x < 187) return tap { cab.toggle(if (y < 206) Btn.PARK else Btn.TRAILER) }
        if (x < 687) {
            val i = ((y - 5) / 134).toInt().coerceIn(0, 2) * 4 + ((x - 187) / 124.75f).toInt().coerceIn(0, 3)
            val r = rockers[i]
            return when { r.button == 0 -> tap { screen = Screen.CABIN }; r.hold -> hold(r.button); else -> tap { cab.toggle(r.button) } }
        }
        return when {
            y < 189 -> tap { cab.toggle(Btn.ENGINE) }
            y < 297 -> tap { cab.setJake(((x - 699) / 49).toInt().coerceIn(0, 3)) }
            x < 757 -> hold(Btn.CRUISE_DOWN)
            x < 837 -> tap { cab.toggle(Btn.CRUISE) }
            else -> hold(Btn.CRUISE_UP)
        }
    }

    companion object {
        const val W = 915f; const val H = 412f
        private const val WX = 242f; private const val WY = 220f
        private const val GX = 408f; private const val GT = 109f; private const val GW = 329f; private const val GH = 285f; private const val GY = GT + GH / 2
        private val COLX = Shifter.COLS.map { GX + it * GW }
        private const val CELL_TOP = GT + .125f * GH; private const val CELL_BOTTOM = GT + .875f * GH
        private const val BACK = 0xFF1A0D08.toInt(); private const val INK = 0xFF0B0B0C.toInt(); private const val CREAM = 0xFFF6EFE4.toInt()
        private const val AMBER = 0xFFFFB640.toInt(); private const val DIM = 0xFFA9ABAF.toInt(); private const val GREEN = 0xFF5DFF97.toInt(); private const val RED = 0xFFFF4A3D.toInt()
        private fun pedalHeight(gas: Boolean) = if (gas) 156f else 112f
        private fun pedalTravel(gas: Boolean) = if (gas) 168f else 212f
    }
}
