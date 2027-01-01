package com.cabina18

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Pinta la cabina sobre un lienzo fijo de 915 x 412 y reparte los dedos entre los controles. */
@SuppressLint("ViewConstructor")
class CabinView(context: Context, private val cab: Cab, private val onConnectionTap: () -> Unit = {}, private val onChoice: (Choice) -> Unit = {}) : View(context) {
    enum class Screen { CABIN, DASH, BOXES, MODELS }

    var screen = Screen.CABIN
        set(v) { if (field != v) { dropFingers(); field = v; invalidate() } }
    var connected = false
    /** Caja cuyos modelos se muestran en la pantalla MODELS. */
    private var family = Box.SEQUENTIAL
    /** Aviso corto sobre la pantalla. */
    var notice = ""; private set
    private var noticeEnd = 0L
    /** Altura del selector automático mientras un dedo lo lleva. */
    private var gateY: Float? = null
    private val resync = Runnable { tick(); cab.resync(); say("Caja emparejada en N") }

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
        when (screen) { Screen.CABIN -> drawCabin(c); Screen.DASH -> drawDash(c); Screen.BOXES -> drawBoxes(c); Screen.MODELS -> drawModels(c) }
        if (notice != "" && SystemClock.uptimeMillis() < noticeEnd) {
            box(c, 217f, 176f, 697f, 236f, 14f, 0xF017181B.toInt()); frame(c, 217f, 176f, 697f, 236f, 14f, 2f, AMBER)
            text(c, notice, 457f, 206f, 27f, CREAM)
        }
    }

    private fun img(c: Canvas, id: Int, x: Float, y: Float, w: Float, h: Float, paint: Paint = pic) {
        dst.set(x, y, x + w, y + h); c.drawBitmap(bmp(id), null, dst, paint)
    }
    private fun text(c: Canvas, s: String, x: Float, cy: Float, size: Float, color: Int, font: Typeface = narrow, align: Paint.Align = Paint.Align.CENTER) {
        t.typeface = font; t.textSize = size; t.color = color; t.textAlign = align
        c.drawText(s, x, cy + size * .355f, t)
    }
    private fun box(c: Canvas, l: Float, top: Float, r: Float, b: Float, radius: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; c.drawRoundRect(l, top, r, b, radius, radius, p) }
    private fun frame(c: Canvas, l: Float, top: Float, r: Float, b: Float, radius: Float, width: Float, color: Int) {
        p.style = Paint.Style.STROKE; p.strokeWidth = width; p.color = color; val i = width / 2
        c.drawRoundRect(l + i, top + i, r - i, b - i, radius - i, radius - i, p)
    }
    /** Texto en varias líneas, alineado a la izquierda. */
    private fun wrap(c: Canvas, s: String, x: Float, y: Float, width: Float, size: Float, color: Int) {
        t.typeface = narrow; t.textSize = size
        var line = ""; var cy = y
        for (word in s.split(" ")) {
            val longer = if (line == "") word else "$line $word"
            t.textSize = size
            if (line != "" && t.measureText(longer) > width) { text(c, line, x, cy, size, color, align = Paint.Align.LEFT); cy += size * 1.25f; line = word } else line = longer
        }
        text(c, line, x, cy, size, color, align = Paint.Align.LEFT)
    }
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
        text(c, cab.gear, 209f, 36f, 34f, AMBER)
        p.style = Paint.Style.FILL; p.color = if (connected) GREEN else RED; c.drawCircle(246f, 24f, 4f, p)
        icon(c, R.drawable.ic_grid, 362f, 36f, 30f, CREAM)
        drawWheel(c)
        val m = cab.choice.model
        key(c, 92f, 350f, 68f, "", false, 47f)
        text(c, m?.brand ?: if (cab.choice.box.isH) "EATON" else "AUTO", 126f, 363f, if (m?.brand == "MAXITORQUE") 13f else 15f, CREAM)
        // Interruptor de modo: encendido en SECUENCIAL. Las Raiden lo llevan dentro de la placa.
        if (!raiden) {
            key(c, 321f, 350f, 76f, "", cab.sequential, 47f)
            text(c, "MODO", 359f, 363f, 15f, if (cab.sequential) INK else CREAM)
            text(c, if (cab.sequential) "SECUENCIAL" else "PALANCA", 359f, 383f, if (cab.sequential) 15f else 18f, if (cab.sequential) INK else AMBER)
        }
        text(c, m?.number ?: if (cab.choice.box.isH) cab.choice.box.title.takeLast(2) else "R N D", 126f, 383f, 23f, AMBER)
        val box = cab.choice.box
        when {
            cab.grid != null -> drawGrid(c, cab.grid!!)
            raiden -> if (cab.sequential) drawRaidenSimple(c) else drawRaiden(c)
            box.isSequence -> if (cab.sequential) drawSimple(c) else drawGears(c)
            cab.sequential -> if (box.isH) drawSteps(c) else drawManual(c)
            box.isH -> drawPlate(c)
            else -> drawSelector(c)
        }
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
        box(c, 170f, 382f, 314f, 394f, 6f, 0xFF0B0504.toInt())
        val x = 242 + cab.wheel.angle / Wheel.MAX * 58
        box(c, x - 12, 384f, x + 12, 392f, 4f, AMBER)
    }

    private fun drawPlate(c: Canvas) {
        val s = cab.shifter
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        if (cab.choice.box == Box.EATON10) {
            text(c, "EATON FULLER", 424f, 47f, 20f, Color.WHITE, align = Paint.Align.LEFT); text(c, "10 VELOCIDADES", 424f, 72f, 20f, AMBER, align = Paint.Align.LEFT)
        } else {
            val live = s.splitActive; val off = 0xFF4A4C50.toInt()
            text(c, "SPLITTER", 415f, 60f, 12f, if (live) Color.WHITE else off, plateFont, Paint.Align.LEFT)
            text(c, "H", 496f, 45f, 17f, if (!live) off else if (s.splitHigh) AMBER else DIM, plateFont)
            text(c, "L", 496f, 75f, 17f, if (!live) off else if (s.splitHigh) DIM else AMBER, plateFont)
            pic.alpha = if (live) 255 else 80
            img(c, if (s.splitHigh) R.drawable.split_h else R.drawable.split_l, 506f, 24f, 86f, 73f)
            pic.alpha = 255
        }
        text(c, if (s.waiting) "ESPERA" else "RANGE", 595f, 60f, 12f, if (s.waiting) AMBER else Color.WHITE, plateFont, Paint.Align.LEFT)
        text(c, "HI", 661f, 45f, 17f, if (s.high) AMBER else DIM, plateFont); text(c, "LO", 661f, 75f, 17f, if (s.high) DIM else AMBER, plateFont)
        img(c, if (s.high) R.drawable.range_hi else R.drawable.range_lo, 677f, 20f, 58f, 81f)
        box(c, 417f, 107f, 728f, 108f, 0f, 0xFF55575B.toInt())

        for (x in COLX) box(c, x - 1.5f, CELL_TOP, x + 1.5f, CELL_BOTTOM, 0f, Color.WHITE)
        box(c, COLX[0], GY - 1.5f, COLX[2], GY + 1.5f, 0f, Color.WHITE)
        box(c, 472f, GY - 11, 535f, GY + 11, 0f, INK); text(c, "Neutral", 503f, GY, 17f, Color.WHITE, plateFont)

        val here = s.slot
        cellReverse(c, here == Btn.R)
        cab.choice.box.cells.forEachIndexed { i, (hi, lo) ->
            val b = i + 2; val x = COLX[(b - 1) / 2]; val y = if (b % 2 == 1) CELL_TOP else CELL_BOTTOM
            if (hi == lo) cellLow(c, lo, here == b) else cell(c, x, y, hi, lo, here == b)
        }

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
            val splitHi = cab.choice.box != Box.EATON10; val splitLo = cab.choice.box == Box.EATON18
            text(c, hi, if (splitHi) x - 15 else x, y - 15.5f, 30f, INK, plateFont); if (splitHi) arrows(c, x + 6, y - 15.5f, 14f, INK)
            text(c, lo, if (splitLo) x - 15 else x, y + 15.5f, 30f, low, plateFont); if (splitLo) arrows(c, x + 6, y + 15.5f, 14f, low)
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
    private fun cellLow(c: Canvas, name: String, here: Boolean) {
        val x = COLX[0]; val y = CELL_BOTTOM; val bg = half(here, Color.WHITE)
        val split = cab.choice.box == Box.EATON18
        cellFrame(c, x, y, bg, bg) { text(c, name, if (split) x - 12 else x, y, if (split) 27f else 36f, INK, plateFont); if (split) arrows(c, x + 10, y, 17f, INK) }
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

    // La PC dibuja estas mismas placas, con las mismas medidas, en pc/placas.go.

    private val raiden get() = cab.choice.box == Box.SEQUENTIAL

    private fun knob(c: Canvas, x: Float, y: Float, r: Float, s: String = "", size: Float = 0f) {
        shadow(c, x, y + r * .18f, r * 1.28f)
        p.style = Paint.Style.FILL; p.color = 0xFFD5D7D9.toInt(); c.drawCircle(x, y, r, p)
        val i = r * .935f; img(c, R.drawable.knob, x - i, y - i, 2 * i, 2 * i)
        if (s != "") text(c, s, x, y, size, AMBER, plateFont)
    }
    /** Base de metal oscuro con tornillos y la ranura por donde corre la palanca. */
    private fun gate(c: Canvas, l: Float, top: Float, r: Float, b: Float, x: Float, from: Float, to: Float) {
        p.style = Paint.Style.FILL; p.color = Color.BLACK
        p.shader = LinearGradient(0f, top, 0f, b, 0xFF5A5D63.toInt(), 0xFF232427.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(l, top, r, b, 14f, 14f, p); p.shader = null
        frame(c, l, top, r, b, 14f, 2f, 0xFFC4C7CB.toInt())
        for (sx in listOf(l + 12, r - 12)) for (sy in listOf(top + 12, b - 12)) {
            p.style = Paint.Style.FILL; p.color = 0xFFAEB1B6.toInt(); c.drawCircle(sx, sy, 4.5f, p); box(c, sx - 3.5f, sy - .7f, sx + 3.5f, sy + .7f, 0f, 0xFF3A3C40.toInt())
        }
        box(c, x - 11, from, x + 11, to, 11f, Color.BLACK); frame(c, x - 11, from, x + 11, to, 11f, 2f, 0xFFC4C7CB.toInt())
    }
    /** Palanca de subir y bajar que vuelve al centro. */
    private fun pusher(c: Canvas, l: Float, top: Float, r: Float, b: Float, cy: Float, travel: Float, radius: Float) {
        val x = (l + r) / 2; val y = cab.lever.y; val up = if (y <= -.5f) AMBER else CREAM; val down = if (y >= .5f) AMBER else CREAM
        gate(c, l, top, r, b, x, cy - travel - radius * .5f, cy + travel + radius * .5f)
        triangle(c, x, top + 15, -1, up, 8f); text(c, "SUBIR", x, top + 32, 16f, up)
        triangle(c, x, b - 15, 1, down, 8f); text(c, "BAJAR", x, b - 32, 16f, down)
        knob(c, x, cy + y * travel, radius, if (cab.sequential && cab.choice.box.isSequence) "" else cab.gear, 21f)
    }
    private fun number(c: Canvas, l: Float, top: Float, r: Float, b: Float, title: String, size: Float) {
        box(c, l, top, r, b, 12f, Color.BLACK); frame(c, l, top, r, b, 12f, 2f, CHROME)
        text(c, title, (l + r) / 2, top + 14, 15f, DIM); text(c, cab.gear, (l + r) / 2, (top + b) / 2 + 9, size, AMBER)
    }
    private fun neutralKey(c: Canvas, l: Float, top: Float, r: Float, b: Float, size: Float, hint: String) {
        val on = "neutral" in busy
        key(c, l, top, r - l, "", on || cab.gear == "N", b - top)
        val ink = if (on || cab.gear == "N") INK else CREAM
        text(c, "N", (l + r) / 2, (top + b) / 2 - 8, size, ink); text(c, hint, (l + r) / 2, b - 13, 15f, ink)
    }
    /** Letra más grande con la que caben esas marchas apiladas. */
    private fun fit(w: Float, h: Float, gears: List<String>) = minOf(30f, h / gears.size * .68f, (w - 12) / (gears.maxOf { it.length } * .62f))
    /** Casillas de marcha apiladas: la primera abajo, para que empujar la palanca arriba suba también en la placa. */
    private fun column(c: Canvas, l: Float, top: Float, w: Float, h: Float, gears: List<String>, size: Float = fit(w, h, gears)) {
        val hot = cab.gear in gears; val cell = h / gears.size
        box(c, l, top, l + w, top + h, 9f, if (hot) 0xFF2A2115.toInt() else Color.BLACK)
        gears.forEachIndexed { i, g ->
            val y = top + h - (i + 1) * cell; val on = g == cab.gear
            if (i > 0) box(c, l + 5, y + cell - .5f, l + w - 5, y + cell + .5f, 0f, 0xFF6A6C70.toInt())
            if (on) box(c, l + 3, y + 3, l + w - 3, y + cell - 3, 6f, AMBER)
            text(c, g, l + w / 2, y + cell / 2, size, if (on) INK else if (hot || cab.gear == "N") Color.WHITE else DIM, plateFont)
        }
        frame(c, l, top, l + w, top + h, 9f, if (hot) 3f else 2f, if (hot) AMBER else Color.WHITE)
    }

    /** Casilla como las de la Eaton 18: blanca o negra con borde blanco, y ámbar si está puesta. */
    private fun tile(c: Canvas, l: Float, top: Float, r: Float, b: Float, on: Boolean, light: Boolean) {
        box(c, l, top, r, b, 8f, if (on) AMBER else if (light) Color.WHITE else INK); frame(c, l, top, r, b, 8f, 2f, Color.WHITE)
    }
    /** Palanca de la Raiden: el pomo y la línea blanca de la Eaton 18, entre SUBIR y BAJAR. */
    private fun plateLever(c: Canvas, l: Float, r: Float, radius: Float, size: Float) {
        val x = (l + r) / 2; val y = cab.lever.y
        box(c, x - 1.5f, 60f, x + 1.5f, 300f, 0f, Color.WHITE)
        val up = y <= -.5f; val down = y >= .5f
        tile(c, l, 27f, r, 68f, up, true); triangle(c, x, 37f, -1, INK, 6f); text(c, "SUBIR", x, 55f, 18f, INK)
        tile(c, l, 297f, r, 338f, down, false); val ink = if (down) INK else Color.WHITE
        text(c, "BAJAR", x, 310f, 18f, ink); triangle(c, x, 328f, 1, ink, 6f)
        knob(c, x, 182f + y * 58, radius, cab.gear, size)
    }
    private fun plateNeutral(c: Canvas, l: Float, top: Float, r: Float, b: Float, size: Float, hint: String) {
        tile(c, l, top, r, b, "neutral" in busy || cab.gear == "N", true)
        text(c, "N", (l + r) / 2, (top + b) / 2 - 8, size, INK, plateFont); text(c, hint, (l + r) / 2, b - 12, 15f, INK)
    }

    /** Raiden 21 en PALANCA: placa en H como la de la Eaton 18, con tres marchas por casilla, una por rango. */
    private fun drawGrid(c: Canvas, g: RangeShifter) {
        val m = cab.choice.model!!
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        text(c, "RAIDEN", 422f, 44f, 20f, Color.WHITE, align = Paint.Align.LEFT); text(c, "21 VELOCIDADES", 422f, 70f, 20f, AMBER, align = Paint.Align.LEFT)
        text(c, if (g.waiting) "ESPERA" else "RANGE", 579f, 58f, 12f, if (g.waiting) AMBER else Color.WHITE, plateFont)
        listOf("ALTAS", "MEDIAS", "BAJAS").forEachIndexed { i, s -> text(c, s, 637f, 34f + i * 24, 18f, if (g.range == 2 - i) AMBER else DIM) }
        img(c, when (g.range) { 0 -> R.drawable.range_lo; 1 -> R.drawable.range_mid; else -> R.drawable.range_hi }, 672f, 19f, 56f, 78f)
        box(c, 417f, 97f, 728f, 98f, 0f, 0xFF55575B.toInt())

        for (x in GRIDX) box(c, x - 1.5f, GRID_TOP, x + 1.5f, GRID_BOTTOM, 0f, Color.WHITE)
        box(c, GRIDX[0], GRID_Y - 1.5f, GRIDX[3], GRID_Y + 1.5f, 0f, Color.WHITE)
        box(c, 463f, GRID_Y - 10, 519f, GRID_Y + 10, 0f, INK); text(c, "Neutral", 491f, GRID_Y, 14f, Color.WHITE, plateFont)

        for (slot in 1..8) {
            val x = GRIDX[(slot - 1) / 2]; val y = if (slot % 2 == 1) GRID_TOP else GRID_BOTTOM
            dst.set(x - 36, y - 36, x + 36, y + 36); path.rewind(); path.addRoundRect(dst, 12f, 12f, Path.Direction.CW)
            c.save(); c.clipPath(path)
            // De arriba abajo: altas, medias y bajas. En la reversa, RH y RL.
            val names = if (slot == 1) m.reverse.reversed() else (2 downTo 0).map { m.forward[it * 7 + slot - 2] }
            val h = 72f / names.size
            names.forEachIndexed { i, n ->
                val on = n == cab.gear; val low = i == names.size - 1
                box(c, x - 36, y - 36 + i * h, x + 36, y - 36 + (i + 1) * h, 0f, if (on) AMBER else if (low) INK else if (i == 0) Color.WHITE else SILVER)
                text(c, n, x, y - 36 + (i + .5f) * h, 23f, if (low && !on) Color.WHITE else INK, plateFont)
            }
            c.restore(); frame(c, x - 36, y - 36, x + 36, y + 36, 12f, 2f, Color.WHITE)
        }
        knob(c, GX + g.x * GW, GRID_T + g.y * GRID_H, 27f, cab.gear, 18f)
        modeBar(c)
    }

    /** Raiden: cada grupo en una fila, con las casillas, la línea y el pomo de la Eaton 18. */
    private fun drawRaiden(c: Canvas) {
        val m = cab.choice.model!!
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        text(c, m.brand, 417f, 39f, 21f, Color.WHITE, align = Paint.Align.LEFT)
        text(c, "${m.number} VELOCIDADES", 417f, 63f, 21f, AMBER, align = Paint.Align.LEFT)
        text(c, cab.gear, 606f, 50f, 60f, AMBER)
        box(c, 417f, 80f, 650f, 81f, 0f, 0xFF55575B.toInt())
        val cell = 199f / m.groups.maxOf { it.second }; var at = 0
        val size = minOf(30f, (cell - 5) / (m.forward.maxOf { it.length } * .46f))
        m.groups.forEachIndexed { i, (title, count) ->
            val gears = m.forward.subList(at, at + count); at += count
            val y = 95f + i * 59; val hot = cab.gear in gears
            box(c, 451f + count * cell, y + 25.5f, 693f, y + 28.5f, 0f, Color.WHITE)
            text(c, title, 413f, y + 27, 14f, if (hot) AMBER else CREAM, align = Paint.Align.LEFT)
            gears.forEachIndexed { k, g ->
                val x = 453 + k * cell; val on = g == cab.gear
                tile(c, x, y, x + cell - 2, y + 54, on, hot)
                text(c, g, x + cell / 2 - 1, y + 27, size, if (on || hot) INK else Color.WHITE)
            }
        }
        // La que entra primero al bajar desde N queda junto a la N.
        val w = (118f - (m.reverse.size - 1) * 6) / m.reverse.size
        m.reverse.reversed().forEachIndexed { i, g ->
            val x = 415 + i * (w + 6); val on = g == cab.gear
            tile(c, x, 272f, x + w, 338f, on, false); text(c, g, x + w / 2, 305f, 30f, if (on) INK else Color.WHITE, plateFont)
        }
        plateNeutral(c, 539f, 272f, 650f, 338f, 40f, "MANTÉN")
        plateLever(c, 658f, 730f, 36f, 21f)
        modeBar(c)
    }
    /** Raiden en SECUENCIAL: número, N y palanca más grandes. */
    private fun drawRaidenSimple(c: Canvas) {
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        frame(c, 415f, 27f, 590f, 182f, 12f, 2f, Color.WHITE)
        text(c, cab.choice.model!!.id, 502.5f, 43f, 18f, Color.WHITE); text(c, cab.gear, 502.5f, 114f, 112f, AMBER)
        plateNeutral(c, 415f, 192f, 590f, 338f, 80f, "MANTÉN: EMPAREJAR")
        plateLever(c, 600f, 730f, 52f, 30f)
        modeBar(c)
    }
    /** PALANCA | SECUENCIAL: encendido el que está en uso. */
    private fun modeBar(c: Canvas) {
        for ((i, name) in listOf("PALANCA", "SECUENCIAL").withIndex()) {
            val on = cab.sequential == (i == 1); val x = 415f + i * 159.5f
            tile(c, x, 347f, x + 155.5f, 385f, on, false); text(c, name, x + 77.75f, 366f, 20f, if (on) INK else Color.WHITE)
        }
    }

    /** Otras: todas las marchas a la vista, por grupos, con N, reversas y palanca. */
    private fun drawGears(c: Canvas) {
        val m = cab.choice.model!!
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        val n = m.groups.size; val w = (162f - (n - 1) * 6) / n; var at = 0
        var from = 0 // todas las columnas con la misma letra
        val size = m.groups.minOf { (_, count) -> fit(w, 248f, m.forward.subList(from, from + count)).also { from += count } }
        m.groups.forEachIndexed { i, (title, count) ->
            val gears = m.forward.subList(at, at + count); at += count
            val x = 415 + i * (w + 6)
            text(c, title, x + w / 2, 32f, 16f, if (cab.gear in gears) AMBER else CREAM)
            column(c, x, 43f, w, 248f, gears, size)
        }
        neutralKey(c, 415f, 302f, 499f, 386f, 50f, "MANTÉN")
        val cols = if (m.reverse.size > 3) 2 else 1; val rows = (m.reverse.size + cols - 1) / cols
        val rw = (72f - (cols - 1) * 4) / cols; val rh = (84f - (rows - 1) * 4) / rows
        m.reverse.forEachIndexed { i, g ->
            // La última de un número impar ocupa toda la fila.
            val wide = cols == 2 && i == m.reverse.size - 1 && i % 2 == 0
            column(c, 505 + i % cols * (rw + 4), 302 + i / cols * (rh + 4), if (wide) 72f else rw, rh, listOf(g))
        }
        number(c, 585f, 27f, 730f, 122f, m.id, 78f)
        pusher(c, 585f, 130f, 730f, 386f, 256f, 40f, 44f)
    }

    /** Otras en SECUENCIAL: solo número, N y palanca, más grandes. */
    private fun drawSimple(c: Canvas) {
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        number(c, 415f, 27f, 590f, 196f, cab.choice.model!!.id, 116f)
        neutralKey(c, 415f, 210f, 590f, 383f, 92f, "MANTÉN: EMPAREJAR")
        pusher(c, 600f, 27f, 730f, 386f, 206f, 74f, 54f)
    }

    /** Las H en SECUENCIAL: su placa en chico, solo para ver, con número y palanca. */
    private fun drawSteps(c: Canvas) {
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        val b = cab.choice.box; val here = b.place(cab.gear)
        for (x in STEPX) box(c, x - 1.5f, 59f, x + 1.5f, 258f, 0f, Color.WHITE)
        box(c, STEPX[0], 157f, STEPX[2], 160f, 0f, Color.WHITE)
        val names = listOf(if (b == Box.EATON18) "R2" to "R1" else "RH" to "RL") + b.cells
        names.forEachIndexed { i, (hi, lo) ->
            val x = STEPX[i / 2]; val y = if (i % 2 == 0) 59f else 258f; val on = here?.first == i + 1
            dst.set(x - 25, y - 32, x + 25, y + 32); path.rewind(); path.addRoundRect(dst, 10f, 10f, Path.Direction.CW)
            c.save(); c.clipPath(path)
            val single = hi == lo; val upOn = on && (single || here!!.second); val lowOn = on && !single && !here!!.second
            box(c, x - 25, y - 32, x + 25, y + 32, 0f, if (upOn) AMBER else Color.WHITE)
            // Con splitter se escribe la marcha completa, como 5H, en la mitad encendida.
            if (single) text(c, if (on) cab.gear else lo, x, y, 27f, INK, plateFont) else {
                box(c, x - 25, y, x + 25, y + 32, 0f, if (lowOn) AMBER else INK)
                text(c, if (upOn) cab.gear else hi, x, y - 15.5f, if (upOn && cab.gear.length > 2) 19f else 23f, INK, plateFont)
                text(c, if (lowOn) cab.gear else lo, x, y + 15.5f, if (lowOn && cab.gear.length > 2) 19f else 23f, if (lowOn) INK else Color.WHITE, plateFont)
            }
            c.restore(); frame(c, x - 25, y - 32, x + 25, y + 32, 10f, 2f, Color.WHITE)
        }
        val s = here?.first ?: 0
        knob(c, if (s == 0) STEPX[1] else STEPX[(s - 1) / 2], if (s == 0) 158.5f else if (s % 2 == 1) 118f else 199f, 17f)
        neutralKey(c, 415f, 302f, 577f, 386f, 50f, "MANTÉN: EMPAREJAR")
        number(c, 585f, 27f, 730f, 122f, "EATON ${b.title.takeLast(2)}", 78f)
        pusher(c, 585f, 130f, 730f, 386f, 256f, 40f, 44f)
    }

    /** Automática en SECUENCIAL: M es manual; el número lo sabe solo el juego. */
    private fun drawManual(c: Canvas) {
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        column(c, 415f, 27f, 78f, 264f, listOf("D", "N", "R")); column(c, 499f, 27f, 78f, 264f, listOf("M"))
        neutralKey(c, 415f, 302f, 577f, 386f, 50f, "MANTÉN: EMPAREJAR")
        number(c, 585f, 27f, 730f, 122f, "AUTOMÁTICA", 78f)
        pusher(c, 585f, 130f, 730f, 386f, 256f, 40f, 44f)
    }
    private fun triangle(c: Canvas, x: Float, y: Float, dir: Int, color: Int, size: Float = 11f) {
        path.rewind(); path.moveTo(x, y + dir * size); path.lineTo(x - size * 1.55f, y - dir * size); path.lineTo(x + size * 1.55f, y - dir * size); path.close()
        p.style = Paint.Style.FILL; p.color = color; c.drawPath(path, p)
    }

    /** Automática: consola con selector R, N, D y cambio manual. */
    private fun drawSelector(c: Canvas) {
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        gate(c, 415f, 27f, 590f, 386f, 465f, 60f, 353f)
        "RND".forEachIndexed { i, g ->
            val y = GATE_Y[i]; val on = cab.gear == "$g"
            box(c, 465f, y - 1.5f, 515f, y + 1.5f, 0f, 0xFFC4C7CB.toInt())
            box(c, 518f, y - 36, 580f, y + 36, 10f, if (on) AMBER else Color.BLACK); frame(c, 518f, y - 36, 580f, y + 36, 10f, 2f, if (on) AMBER else Color.WHITE)
            text(c, "$g", 549f, y, 46f, if (on) INK else Color.WHITE, plateFont)
        }
        knob(c, 465f, gateY ?: GATE_Y["RND".indexOf(cab.gear).coerceAtLeast(0)], 42f, cab.gear, 30f)
        for ((i, name) in listOf("up", "down").withIndex()) {
            val y = 27f + i * 183; val on = name in busy; val color = if (on) INK else CREAM
            key(c, 600f, y, 130f, "", on, 172f)
            text(c, if (i == 0) "+" else "−", 665f, y + 70, 96f, color); text(c, if (i == 0) "SUBIR" else "BAJAR", 665f, y + 140, 20f, color)
        }
    }

    // ---------- Elegir caja ----------

    private fun header(c: Canvas, title: String) {
        box(c, 0f, 0f, W, H, 0f, INK)
        text(c, title, 16f, 30f, 28f, AMBER, align = Paint.Align.LEFT)
        key(c, 760f, 6f, 143f, "VOLVER", false)
    }
    private fun card(c: Canvas, x: Float, y: Float, w: Float, h: Float, on: Boolean) {
        key(c, x, y, w, "", false, h); frame(c, x, y, x + w, y + h, 9f, if (on) 3f else 1.5f, if (on) AMBER else CHROME)
    }
    private fun boxX(i: Int) = 12 + (i % 3) * 299f
    private fun boxY(i: Int) = 62 + (i / 3) * 174f

    private fun drawBoxes(c: Canvas) {
        header(c, "¿QUÉ CAJA LLEVA TU CAMIÓN?")
        Box.entries.forEachIndexed { i, b ->
            val x = boxX(i); val y = boxY(i); val on = b == cab.choice.box
            card(c, x, y, 293f, 166f, on)
            pattern(c, b, x + 14, y + 20)
            text(c, b.title, x + 122, y + 27, 24f, if (on) AMBER else CREAM, align = Paint.Align.LEFT)
            wrap(c, b.examples, x + 122, y + 56, 162f, 17f, DIM)
            if (on) text(c, "EN USO" + (cab.choice.model?.let { ": ${it.number}" } ?: ""), x + 122, y + 146, 18f, AMBER, align = Paint.Align.LEFT)
            else if (b.isSequence) text(c, "ELEGIR MODELO", x + 122, y + 146, 18f, CREAM, align = Paint.Align.LEFT)
        }
    }

    /** Dibujo pequeño del patrón de la palanca, de 96 x 126. */
    private fun pattern(c: Canvas, b: Box, x: Float, y: Float) {
        box(c, x, y, x + 96, y + 126, 8f, INK)
        when {
            b.isH -> {
                for (i in 0..2) box(c, x + 17.2f + i * 30, y + 26, x + 18.8f + i * 30, y + 100, 0f, Color.WHITE)
                box(c, x + 18, y + 62.2f, x + 78, y + 63.8f, 0f, Color.WHITE)
                (listOf("R") + b.cells.map { (hi, lo) -> if (hi == lo) lo else "$lo/$hi" }).forEachIndexed { i, s ->
                    text(c, s, x + 18 + i / 2 * 30, y + if (i % 2 == 0) 15 else 112, 16f, CREAM)
                }
                p.style = Paint.Style.FILL; p.color = AMBER; c.drawCircle(x + 48, y + 63, 7f, p)
            }
            b.isSequence -> {
                triangle(c, x + 48, y + 18, -1, CREAM); triangle(c, x + 48, y + 108, 1, CREAM)
                box(c, x + 45, y + 36, x + 51, y + 90, 3f, CHROME)
                p.style = Paint.Style.FILL; p.color = AMBER; c.drawCircle(x + 48, y + 63, 11f, p)
            }
            else -> {
                "RND".forEachIndexed { i, g -> text(c, "$g", x + 30, y + 24 + i * 39, 30f, if (g == 'N') AMBER else CREAM) }
                text(c, "+", x + 70, y + 40, 34f, CREAM); text(c, "−", x + 70, y + 84, 34f, CREAM)
            }
        }
    }

    private fun modelCols() = if (family.models.size > 8) 5 else 4
    private fun modelW() = (891f - (modelCols() - 1) * 8) / modelCols()

    private fun drawModels(c: Canvas) {
        header(c, if (family == Box.SEQUENTIAL) "SECUENCIAL: ELIGE EL MODELO" else "OTRAS: ELIGE EL MODELO")
        val w = modelW(); val now = if (cab.choice.box == family) cab.choice.model else if (family == Box.SEQUENTIAL) Model.DEFAULT else null
        family.models.forEachIndexed { i, m ->
            val x = 12 + (i % modelCols()) * (w + 8); val y = 62 + (i / modelCols()) * 174f; val on = m === now
            card(c, x, y, w, 166f, on)
            text(c, m.brand, x + w / 2, y + 28, 20f, DIM); text(c, m.number, x + w / 2, y + 72, 52f, if (on) AMBER else CREAM)
            text(c, "${m.forward.size} adelante", x + w / 2, y + 115, 19f, CREAM)
            text(c, if (m.reverse.size == 1) "1 reversa" else "${m.reverse.size} reversas", x + w / 2, y + 139, 19f, CREAM)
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
    private fun key(c: Canvas, x: Float, y: Float, w: Float, s: String, on: Boolean, h: Float = 46f) {
        box(c, x, y + 3, x + w, y + h + 4, 9f, 0xA0000000.toInt())
        p.style = Paint.Style.FILL; p.color = Color.BLACK // el alfa del color también afecta al degradado
        p.shader = LinearGradient(0f, y, 0f, y + h, if (on) 0xFFFFC566.toInt() else 0xFF3B3C3F.toInt(), if (on) 0xFFF09A1C.toInt() else 0xFF222325.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(x, y, x + w, y + h, 9f, 9f, p); p.shader = null
        if (s != "") text(c, s, x + w / 2, y + h / 2, if (s.length == 1 && !s[0].isDigit()) 26f else 20f, if (on) INK else CREAM)
    }

    // ---------- Dedos ----------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        fun x(i: Int) = (e.getX(i) - ox) / scale
        fun y(i: Int) = (e.getY(i) - oy) / scale
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val g = when (screen) {
                    Screen.CABIN -> grabCabin(x(i), y(i)); Screen.DASH -> grabDash(x(i), y(i))
                    Screen.BOXES -> grabBoxes(x(i), y(i)); Screen.MODELS -> grabModels(x(i), y(i))
                }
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

    private fun say(s: String) { notice = s; noticeEnd = SystemClock.uptimeMillis() + 2500; invalidate() }
    /** Vuelve una pantalla atrás en la elección de caja; false si no estaba ahí. */
    fun back(): Boolean {
        screen = when (screen) { Screen.BOXES -> Screen.CABIN; Screen.MODELS -> Screen.BOXES; else -> return false }
        return true
    }
    private fun openBoxes() { val why = cab.blocked(); if (why != null) say(why) else screen = Screen.BOXES }
    private fun choose(new: Choice) {
        val why = cab.choose(new)
        if (why != null) return say(why)
        onChoice(new); screen = Screen.CABIN
    }

    private fun grabBoxes(x: Float, y: Float): Grip? {
        if (y < 58) return if (x > 740) tap { back() } else null
        val b = Box.entries[((y - 58) / 174).toInt().coerceIn(0, 1) * 3 + ((x - 9) / 299).toInt().coerceIn(0, 2)]
        return tap { if (b.isSequence) { family = b; screen = Screen.MODELS } else choose(Choice(b)) }
    }
    private fun grabModels(x: Float, y: Float): Grip? {
        if (y < 58) return if (x > 740) tap { back() } else null
        val i = ((y - 58) / 174).toInt().coerceIn(0, 1) * modelCols() + ((x - 8) / (modelW() + 8)).toInt().coerceIn(0, modelCols() - 1)
        val m = family.models.getOrNull(i) ?: return null
        return tap { choose(Choice(family, m)) }
    }

    private fun toggleMode() { val why = cab.toggleMode(); if (why != null) say(why) else onChoice(cab.choice) }

    /** Subir y bajar. Tocar una marcha de la placa no hace nada: el juego cambia de una en una. */
    private fun grabStepped(x: Float, y: Float): Grip? {
        val simple = cab.sequential && cab.choice.box.isSequence
        val cy = if (raiden) 182f else if (simple) 206f else 256f; val travel = if (raiden) 58f else if (simple) 74f else 40f
        return when {
            raiden && y >= 345 -> grabMode(x)
            if (raiden && !simple) x >= 654 else if (simple) x >= 595 else x >= 581 && y >= 126 -> own("lever") {
                val mv = { _: Float, py: Float ->
                    val d = cab.lever.move((py - cy) / travel)
                    if (d != 0) { val before = cab.gear; cab.shift(d > 0); if (cab.gear != before || before == "M") tick() }
                }
                mv(x, y); Grip(mv) { cab.lever.release() }
            }
            if (raiden) (if (simple) y >= 187 else y >= 267 && x >= 536) else if (simple) y >= 203 else y >= 296 && x < (if (cab.choice.box.isSequence) 502 else 581) ->
                own("neutral") { tick(); cab.neutral(); postDelayed(resync, 600); Grip(up = { removeCallbacks(resync) }) }
            else -> null
        }
    }
    private fun grabMode(x: Float): Grip? = if ((x >= 572) != cab.sequential) tap(::toggleMode) else null
    /** La H de la Raiden 21. Dejar el dedo quieto en neutral empareja, como mantener N. */
    private fun grabGrid(g: RangeShifter, x: Float, y: Float): Grip? = when {
        y >= 345 -> grabMode(x)
        y < 98 -> if (x >= 560) tap { g.changeRange(y < 58) } else null
        else -> own("lever") {
            if (g.slot == 0 && abs(y - GRID_Y) < GRID_H * .1f) postDelayed(resync, 600)
            val mv = { px: Float, py: Float ->
                val before = g.slot
                g.move((px - GX) / GW, (py - GRID_T) / GRID_H)
                if (abs(py - GRID_Y) >= GRID_H * .1f) removeCallbacks(resync)
                if (g.slot != before) { tick(); if (g.slot != 0) cab.followGrid() }
            }
            // Cruzar neutral no manda nada; soltar la palanca ahí, sí.
            mv(x, y); Grip(mv) { removeCallbacks(resync); g.release(); cab.followGrid() }
        }
    }
    private fun grabSelector(x: Float, y: Float): Grip? =
        if (x < 595) own("gate") {
            val first = cab.gear; var moved = false
            val mv = { _: Float, py: Float ->
                gateY = py.coerceIn(GATE_Y[0], GATE_Y[2])
                val to = if (py < 145) "R" else if (py < 268) "N" else "D"
                if (to != cab.gear) { moved = true; tick(); cab.select(to) }
            }
            // Tocar la que ya está puesta la manda otra vez, por si el juego no la tomó.
            mv(x, y); Grip(mv) { gateY = null; if (!moved) cab.select(first) }
        }
        else (y < 204).let { up -> own(if (up) "up" else "down") { tick(); cab.manual(up); Grip() } }

    private fun grabCabin(x: Float, y: Float): Grip? = when {
        x < 87 -> pedal("clutch", false, y) { cab.clutch = it }
        x >= 828 -> pedal("gas", true, y) { cab.gas = it }
        x >= 748 -> pedal("brake", false, y) { cab.brake = it }
        x < 165 && y > 345 -> tap(::openBoxes)
        !raiden && x in 317f..400f && y > 345 -> tap(::toggleMode)
        x >= 400 && cab.grid != null -> grabGrid(cab.grid!!, x, y)
        x >= 400 && cab.stepped -> grabStepped(x, y)
        x >= 400 && !cab.choice.box.isH -> grabSelector(x, y)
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
        private val GRIDX = RangeShifter.COLS.map { GX + it * GW }; private const val SILVER = 0xFFB4B7BC.toInt()
        private const val GRID_T = 101f; private const val GRID_H = 242f; private const val GRID_Y = 222f; private const val GRID_TOP = 138f; private const val GRID_BOTTOM = 306f
        private val STEPX = listOf(440f, 496f, 552f); private val GATE_Y = listOf(87f, 206.5f, 326f)
        private const val CHROME = 0xFF8B8E93.toInt()
        private const val BACK = 0xFF1A0D08.toInt(); private const val INK = 0xFF0B0B0C.toInt(); private const val CREAM = 0xFFF6EFE4.toInt()
        private const val AMBER = 0xFFFFB640.toInt(); private const val DIM = 0xFFA9ABAF.toInt(); private const val GREEN = 0xFF5DFF97.toInt(); private const val RED = 0xFFFF4A3D.toInt()
        private fun pedalHeight(gas: Boolean) = if (gas) 156f else 112f
        private fun pedalTravel(gas: Boolean) = if (gas) 168f else 212f
    }
}
