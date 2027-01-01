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
    enum class Screen { CABIN, DASH, BOXES, MODELS, VERSION }

    var screen = Screen.CABIN
        set(v) { if (field != v) { dropFingers(); field = v; invalidate() } }
    /** Al perder la señal se suelta lo que estaba sostenido, aunque el dedo siga ahí. */
    var connected = false
        set(v) { if (field && !v) cab.held.clear(); field = v }
    /** Botones que tiene vJoy; 0 mientras no se sabe. */
    var buttons by cab::buttons
    /** Caja cuyos modelos se muestran en la pantalla MODELS. */
    private var family = Box.SEQUENTIAL
    /** Hoja de la lista de modelos, si no caben en una. */
    private var sheet = 0
    /** Caja ya elegida a la que le falta decir su retardador, en la pantalla VERSION. */
    private var pending: Choice? = null
    /** Aviso corto sobre la pantalla. */
    var notice = ""; private set
    private var noticeEnd = 0L
    /** Altura del selector automático mientras un dedo lo lleva. */
    private var gateY: Float? = null
    private val resync = Runnable { tick(); cab.resync(); say("Caja emparejada en N") }

    /** Lo que hace un dedo desde que toca hasta que se levanta. */
    internal class Grip(val move: (Float, Float) -> Unit = { _, _ -> }, /** Cuando no se levantó: cambio de página, salida o gesto cancelado. */ val drop: (() -> Unit)? = null, val up: () -> Unit = {})
    private val grips = HashMap<Int, Grip>()
    internal val busy = HashSet<String>()

    private var scale = 1f; private var ox = 0f; private var oy = 0f

    private val narrow = resources.getFont(R.font.barlow_condensed_bold)
    private val plateFont = resources.getFont(R.font.plate_bold)
    internal val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    internal val pic = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    internal val vivid = Paint(pic).apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.5f) }) }
    private val bitmaps = HashMap<Int, Bitmap>()
    private val dst = RectF()
    private val path = Path()

    private val dash = Dash(this, cab)

    init { isHapticFeedbackEnabled = true }

    /** vJoy no tiene ese botón: el control se ve apagado y no hace nada. */
    internal fun missing(b: Int) = buttons in 1 until b

    internal fun bmp(id: Int) = bitmaps.getOrPut(id) { BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false }).also { it.setHasMipMap(true) } }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        scale = minOf(w / W, h / H); ox = (w - W * scale) / 2; oy = (h - H * scale) / 2
    }

    // ---------- Dibujo ----------

    override fun onDraw(c: Canvas) {
        c.drawColor(BACK)
        c.translate(ox, oy); c.scale(scale, scale); c.clipRect(0f, 0f, W, H)
        when (screen) { Screen.CABIN -> drawCabin(c); Screen.DASH -> dash.draw(c); Screen.BOXES -> drawBoxes(c); Screen.MODELS -> drawModels(c); Screen.VERSION -> drawVersion(c) }
        if (notice != "" && SystemClock.uptimeMillis() < noticeEnd) {
            box(c, 217f, 176f, 697f, 236f, 14f, 0xF017181B.toInt()); frame(c, 217f, 176f, 697f, 236f, 14f, 2f, AMBER)
            text(c, notice, 457f, 206f, 27f, CREAM)
        }
    }

    internal fun img(c: Canvas, id: Int, x: Float, y: Float, w: Float, h: Float, paint: Paint = pic) {
        dst.set(x, y, x + w, y + h); c.drawBitmap(bmp(id), null, dst, paint)
    }
    /** Texto que se achica hasta caber en [width]. */
    private fun fitText(c: Canvas, s: String, x: Float, cy: Float, size: Float, width: Float, color: Int, font: Typeface = narrow, align: Paint.Align = Paint.Align.CENTER) {
        t.typeface = font; t.textSize = size; text(c, s, x, cy, size * minOf(1f, width / t.measureText(s)), color, font, align)
    }
    internal fun text(c: Canvas, s: String, x: Float, cy: Float, size: Float, color: Int, font: Typeface = narrow, align: Paint.Align = Paint.Align.CENTER) {
        t.typeface = font; t.textSize = size; t.color = color; t.textAlign = align
        c.drawText(s, x, cy + size * .355f, t)
    }
    internal fun box(c: Canvas, l: Float, top: Float, r: Float, b: Float, radius: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; c.drawRoundRect(l, top, r, b, radius, radius, p) }
    internal fun frame(c: Canvas, l: Float, top: Float, r: Float, b: Float, radius: Float, width: Float, color: Int) {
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
    internal fun shadow(c: Canvas, x: Float, y: Float, r: Float) {
        p.style = Paint.Style.FILL; p.color = Color.BLACK // el alfa del color también afecta al degradado
        p.shader = RadialGradient(x, y, r, intArrayOf(0xF0000000.toInt(), 0xB0000000.toInt(), 0), floatArrayOf(0f, .72f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p); p.shader = null
    }
    internal fun icon(c: Canvas, id: Int, cx: Float, cy: Float, size: Float, color: Int) {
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
        fitText(c, m?.brand ?: if (cab.choice.box.isH) "EATON" else "AUTO", 126f, 363f, 15f, 60f, CREAM)
        // Interruptor de modo: encendido en SECUENCIAL. Las de H de varios rangos lo llevan dentro de la placa.
        if (!modeInside) {
            key(c, 321f, 350f, 76f, "", cab.sequential, 47f)
            text(c, "MODO", 359f, 363f, 15f, if (cab.sequential) INK else CREAM)
            text(c, if (cab.sequential) "SECUENCIAL" else "PALANCA", 359f, 383f, if (cab.sequential) 15f else 18f, if (cab.sequential) INK else AMBER)
        }
        fitText(c, m?.short ?: if (cab.choice.box.isH) cab.choice.box.title.takeLast(2) else "R N D", 126f, 383f, 23f, 60f, AMBER)
        val box = cab.choice.box; val levels = cab.maxRetarder
        // Con retardador la placa se achica un poco y deja sitio a sus barras.
        if (levels > 0) { box(c, 407f, 17f, 738f, 395f, 13f, INK); c.save(); c.translate(PLATE_X, PLATE_Y); c.scale(SMALL, SMALL); c.translate(-PLATE_X, -PLATE_Y) }
        when {
            cab.grid != null -> drawGrid(c, cab.grid!!)
            modeInside -> drawRaidenSimple(c)
            box.isSequence -> if (cab.sequential) drawSimple(c) else drawGears(c)
            m != null -> drawAutomatic(c, m)
            cab.sequential -> if (box.isH) drawSteps(c) else drawManual(c)
            box.isH -> drawPlate(c)
            else -> drawSelector(c)
        }
        if (levels > 0) { c.restore(); drawRetarder(c, levels) }
    }

    /** Retardador en la placa: + y − al lado, y abajo el deslizador de niveles. */
    private fun drawRetarder(c: Canvas, levels: Int) {
        for (up in listOf(true, false)) {
            val top = if (up) 25f else 237f; val on = cab.lit(if (up) Btn.RET_UP else Btn.RET_DOWN) && (if (up) "ret+" else "ret-") in busy
            key(c, 690f, top, 42f, "", on, 92f); text(c, if (up) "+" else "−", 711f, top + 46, 44f, if (on) INK else CREAM)
        }
        text(c, "RETAR-", 711f, 136f, 14f, CREAM); text(c, "DADOR", 711f, 150f, 14f, CREAM)
        val now = sliding["retardador"] ?: cab.retarder; text(c, if (now == 0) "OFF" else "$now", 711f, 190f, if (now == 0) 28f else 58f, if (now > 0) AMBER else CREAM); text(c, "DE $levels", 711f, 222f, 14f, DIM)
        slide(c, "retardador", 412f, BARS + 4, 355f, cab.retarder, levels, missing(Cab.RETARDER_0))
    }
    /** Niveles donde están ahora los dedos; se mandan al soltar. */
    internal val sliding = HashMap<String, Int>()

    /** Interruptor deslizante de 0 a [n], como los de metal: placa, ranura y botón negro con estrías. Los números van debajo. [y] es el centro. */
    internal fun slide(c: Canvas, name: String, l: Float, w: Float, y: Float, level: Int, n: Int, off: Boolean) {
        val at = sliding[name] ?: level; val cell = w / (n + 1); val from = l + cell / 2; val to = l + w - cell / 2; val k = minOf(17f, cell * .58f); val x = from + at * cell
        val a = maxOf(from - k - 6, l - 3); val b = minOf(to + k + 6, l + w + 3)
        box(c, a, y - 13, b, y + 20, 4f, 0xA0000000.toInt())
        fade(c, a, y - 17, b, y + 17, 4f, if (off) 0xFF66686A.toInt() else 0xFFE2E2DE.toInt(), if (off) 0xFF46484A.toInt() else 0xFF9A9C9C.toInt())
        for (i in 0..4) box(c, a + 3, y - 14 + i * 7, b - 3, y - 13.4f + i * 7, 0f, 0x30FFFFFF)
        box(c, from - k - 1, y - 11, to + k + 1, y + 11, 2f, 0xFF0B0B0C.toInt())
        if (!off && at > 0) box(c, from - k + 2, y - 2, x, y + 2, 2f, AMBER)
        // Botón: cuerpo, luz arriba y estrías.
        box(c, x - k - 1, y - 11, x + k + 3, y + 17, 3f, 0x80000000.toInt())
        fade(c, x - k, y - 15, x + k, y + 14, 3f, 0xFF4B4C50.toInt(), 0xFF17181A.toInt()); frame(c, x - k, y - 15, x + k, y + 14, 3f, 1f, 0xFF09090A.toInt())
        val rib = k * 2 / 5
        for (i in 0..4) { val m = x - k + rib * i; box(c, m + rib * .18f, y - 13, m + rib * .5f, y + 11, 0f, if (off) 0xFF55565A.toInt() else 0xFF85878C.toInt()); box(c, m + rib * .5f, y - 13, m + rib * .86f, y + 11, 0f, 0xFF050506.toInt()) }
        for (i in 0..n) { val on = i == at && !off; text(c, if (i == 0 && cell > 34) "OFF" else "$i", from + i * cell, y + 28, minOf(if (on) 21f else 18f, cell * .95f), if (off) Dash.OFF else if (on) AMBER else CREAM) }
    }
    private fun fade(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, top: Int, bottom: Int) {
        p.style = Paint.Style.FILL; p.color = Color.BLACK; p.shader = LinearGradient(0f, t, 0f, b, top, bottom, Shader.TileMode.CLAMP); c.drawRoundRect(l, t, r, b, rad, rad, p); p.shader = null
    }
    /** El dedo lleva el deslizador a un nivel y lo manda al soltarlo; tocar un número hace lo mismo. [button] dice cuál usa cada nivel. */
    internal fun grabSlide(name: String, l: Float, w: Float, n: Int, x0: Float, button: (Int) -> Int, set: (Int) -> Unit): Grip? {
        if (missing(button(0))) { lacks(button(0)); return null }
        return own(name) {
            val mv = { x: Float, _: Float -> val i = ((x - l) / w * (n + 1)).toInt().coerceIn(0, n); if (sliding.put(name, i) != i) tick() }
            mv(x0, 0f)
            Grip(mv, { sliding.remove(name) }) { val i = sliding.remove(name)!!; if (missing(button(i))) lacks(button(i)) else set(i) }
        }
    }
    internal fun lacks(b: Int) = say("vJoy no tiene el botón $b: pon 128")
    internal fun grabRetarder(l: Float, w: Float, x: Float) = grabSlide("retardador", l, w, cab.maxRetarder, x, { Cab.RETARDER_0 + minOf(it, Cab.DIRECT) }, cab::setRetarder)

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
        val x = 242 + cab.wheel.angle / cab.wheel.lock * 58
        box(c, x - 12, 384f, x + 12, 392f, 4f, AMBER)
    }

    private fun drawPlate(c: Canvas) {
        val s = cab.shifter
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        if (cab.choice.box == Box.EATON10) {
            text(c, "EATON FULLER", 424f, 60f, 20f, Color.WHITE, align = Paint.Align.LEFT); text(c, "10 VELOCIDADES", 424f, 87f, 20f, AMBER, align = Paint.Align.LEFT)
        } else {
            drawSplitter(c, s.splitHigh, s.splitActive)
        }
        drawRange(c, s.high, s.waiting)

        for (x in COLX) box(c, x - 1.5f, CELL_TOP, x + 1.5f, CELL_BOTTOM, 0f, Color.WHITE)
        box(c, COLX[0], GY - 1.5f, COLX[2], GY + 1.5f, 0f, Color.WHITE)
        box(c, 472f, GY - 11, 535f, GY + 11, 0f, INK); text(c, "Neutral", 503f, GY, 17f, Color.WHITE, plateFont)

        val here = s.slot
        cellReverse(c, here == Btn.R)
        cab.choice.box.cells.forEachIndexed { i, (hi, lo) ->
            val b = i + 2; val x = COLX[(b - 1) / 2]; val y = if (b % 2 == 1) CELL_TOP else CELL_BOTTOM
            if (hi == lo) cellLow(c, lo, here == b) else cell(c, x, y, hi, lo, here == b)
        }

        val kx = GX + s.x * GW; val ky = GY + (s.y - .5f) * 206
        shadow(c, kx, ky + 6, 40f)
        p.style = Paint.Style.FILL; p.color = 0xFFD5D7D9.toInt(); c.drawCircle(kx, ky, 32f, p)
        img(c, R.drawable.knob, kx - 30, ky - 30, 60f, 60f)
        text(c, s.gear, kx, ky, 18f, AMBER, plateFont)
    }

    /** Selector de la placa: recuadro, título con flecha hacia su dibujo ([px]) y una tecla por posición, la más alta arriba. */
    private fun selector(c: Canvas, l: Float, r: Float, title: String, names: List<String>, at: Int, w: Float, px: Float, live: Boolean = true) {
        val wait = title == "ESPERA"; val line = if (!live) Dash.OFF else if (wait) AMBER else Color.WHITE
        frame(c, l, SEL_T, r, SEL_B, 9f, 1.5f, line); text(c, title, l + 8, 33f, 10.5f, line, plateFont, Paint.Align.LEFT)
        val from = l + 12 + t.measureText(title)
        if (px > from) { box(c, from, 32.4f, px + .6f, 33.6f, 0f, line); box(c, px - .6f, 33f, px + .6f, 38f, 0f, line); triangle(c, px, 40f, 1, line, 2.6f) }
        val h = (KEYS_B - KEYS_T + 4) / names.size
        names.forEachIndexed { i, n ->
            val y = KEYS_T + i * h; val on = i == at && live
            box(c, l + 7, y, l + 7 + w, y + h - 4, 7f, if (on) AMBER else 0xFF2B2C2F.toInt()); frame(c, l + 7, y, l + 7 + w, y + h - 4, 7f, 1.5f, if (!live) Dash.OFF else if (on) AMBER else CHROME)
            text(c, n, l + 7 + w / 2, y + h / 2 - 2, if (names.size > 2) 19f else 25f, if (!live) Dash.OFF else if (on) INK else CREAM)
        }
    }
    private fun drawSplitter(c: Canvas, high: Boolean, live: Boolean) {
        selector(c, SPLIT_L, SPLIT_R, "SPLITTER SELECTOR", listOf("H", "L"), if (high) 0 else 1, 48f, 554f, live)
        pic.alpha = if (live) 255 else 80
        img(c, if (high) R.drawable.split_h else R.drawable.split_l, 471f, 43f, 92f, 78f)
        pic.alpha = 255
    }
    private fun drawRange(c: Canvas, high: Boolean, waiting: Boolean) {
        selector(c, RANGE_L, RANGE_R, if (waiting) "ESPERA" else "RANGE SELECTOR", listOf("HI", "LO"), if (high) 0 else 1, 60f, 686f)
        img(c, if (high) R.drawable.range_hi else R.drawable.range_lo, 660f, 43f, 57f, 80f)
    }
    /** Tocar una tecla va directo; tocar el dibujo alterna. */
    private fun grabSplitter(x: Float, y: Float, high: Boolean, toggle: () -> Unit) = tap { if (x > SPLIT_L + 58 || high != (keyAt(y, 2) == 0)) toggle() }
    private fun grabRange(x: Float, y: Float, high: Boolean, toggle: () -> Unit) = tap { if (x > RANGE_L + 70 || high != (keyAt(y, 2) == 0)) toggle() }
    /** Tecla del selector que está a esa altura. */
    private fun keyAt(y: Float, n: Int) = ((y - KEYS_T) / (KEYS_B - KEYS_T) * n).toInt().coerceIn(0, n - 1)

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
    private fun arrows(c: Canvas, x: Float, cy: Float, step: Float, color: Int, high: Boolean = cab.shifter.splitHigh) {
        for (i in 0..1) {
            val y = cy + (i - .5f) * step
            text(c, if (i == 0) "H" else "L", x + 4, y, 12f, color, plateFont)
            path.rewind(); path.moveTo(x + 21, y - 5); path.lineTo(x + 12.5f, y); path.lineTo(x + 21, y + 5); path.close()
            p.color = color; p.strokeWidth = 1.3f
            p.style = if ((i == 0) == high) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            c.drawPath(path, p)
        }
    }

    // La PC dibuja estas mismas placas, con las mismas medidas, en pc/placas.go.

    /** La placa lleva dentro el modo PALANCA | SECUENCIAL: las Raiden y las Eaton de Otras. */
    private val modeInside get() = cab.choice.box.isSequence && cab.choice.model!!.lever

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
        if (to > from) { box(c, x - 11, from, x + 11, to, 11f, Color.BLACK) }
        if (to > from) frame(c, x - 11, from, x + 11, to, 11f, 2f, 0xFFC4C7CB.toInt())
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

    /** Raiden y Eaton de Otras en PALANCA: placa en H como la de la Eaton 18, con una marcha por rango en cada casilla. */
    private fun drawGrid(c: Canvas, g: RangeShifter) {
        val m = cab.choice.model!!; val xs = g.columns.map { GX + it * GW }; val gap = xs[1] - xs[0]
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        if (m.splits) {
            drawSplitter(c, g.high, true)
            if (g.ranges == 1) text(c, cab.gear, 653f, 77f, 84f, AMBER) else drawRange(c, g.range > 0, g.waiting)
        } else {
            text(c, m.brand, 422f, 60f, 20f, Color.WHITE, align = Paint.Align.LEFT); text(c, if (m.number.all { it.isDigit() }) "${m.number} VELOCIDADES" else m.number, 422f, 87f, 20f, AMBER, align = Paint.Align.LEFT)
            if (g.ranges == 1) text(c, cab.gear, 660f, 75f, 84f, AMBER)
            else {
                selector(c, GRID_L, RANGE_R, if (g.waiting) "ESPERA" else "RANGE SELECTOR", m.groups.map { it.first }.reversed(), g.ranges - 1 - g.range, 88f, 692f)
                img(c, when (g.range) { 0 -> R.drawable.range_lo; g.ranges - 1 -> R.drawable.range_hi; else -> R.drawable.range_mid }, 666f, 43f, 57f, 80f)
            }
        }

        // Si la última columna solo tiene casilla arriba, su línea termina en neutral.
        xs.forEachIndexed { i, x -> box(c, x - 1.5f, GRID_TOP, x + 1.5f, if (i * 2 + 2 > m.slots) GRID_Y + 1.5f else GRID_BOTTOM, 0f, Color.WHITE) }
        box(c, xs[0], GRID_Y - 1.5f, xs.last(), GRID_Y + 1.5f, 0f, Color.WHITE)
        val word = minOf(14f, gap * .178f); val mid = xs[0] + gap * if (xs.size == 2) .24f else .47f
        box(c, mid - word * 2, GRID_Y - 10, mid + word * 2, GRID_Y + 10, 0f, INK); text(c, "Neutral", mid, GRID_Y, word, Color.WHITE, plateFont)

        val half = minOf(36f, gap / 2 - 2.5f)
        for (slot in 1..m.slots) {
            val x = xs[(slot - 1) / 2]; val y = if (slot % 2 == 1) GRID_TOP else GRID_BOTTOM
            dst.set(x - half, y - 33, x + half, y + 33); path.rewind(); path.addRoundRect(dst, 12f, 12f, Path.Direction.CW)
            c.save(); c.clipPath(path)
            val names = m.labels(slot, g.high); val other = m.labels(slot, !g.high); val h = 66f / names.size; val size = when (names.size) { 1 -> 34f; 2 -> 28f; else -> 21f }
            names.forEachIndexed { i, n ->
                val on = n == cab.gear; val low = i > 0 && i == names.size - 1
                box(c, x - half, y - 33 + i * h, x + half, y - 33 + (i + 1) * h, 0f, if (on) AMBER else if (n == "") GAP else if (low) INK else if (i == 0) Color.WHITE else SILVER)
                val cy = y - 33 + (i + .5f) * h; val ink = if (low && !on) Color.WHITE else INK
                // Con splitter, como en la Eaton 18: la marcha que da y la flecha de H o L.
                if (n == other[i]) text(c, n, x, cy, size, ink, plateFont)
                else { text(c, n, x - 13.5f, cy, if (n.length < 3) 25f else if (n[1].isLetter()) 17f else 20f, ink, plateFont); arrows(c, x + 6, cy, if (names.size == 1) 17f else 14f, ink, g.high) }
            }
            c.restore(); frame(c, x - half, y - 33, x + half, y + 33, 12f, 2f, Color.WHITE)
        }
        knob(c, GX + g.x * GW, GRID_Y + (g.y - .5f) * 170, 24f, cab.gear, 17f)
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
    /**
     * Automática con modelo: sus marchas y reversas solo se enseñan, porque cuál lleva puesta lo sabe el juego.
     * Abajo, el selector R, N, D con + y −; en SECUENCIAL, N y la palanca de subir y bajar.
     */
    private fun drawAutomatic(c: Canvas, m: Model) {
        box(c, 407f, 17f, 738f, 395f, 13f, INK)
        val seq = cab.sequential; val n = m.groups.size; val h = if (seq) 26f else minOf(40f, 106f / n)
        fitText(c, m.id, 417f, 34f, 20f, 311f, Color.WHITE, align = Paint.Align.LEFT)
        val cols = maxOf(m.groups.maxOf { it.second }, 6); val w = 315f / cols; var at = 0; var y = 48f
        for (i in 0 until n) {
            val dark = i == 0; val bg = if (dark) Color.BLACK else if (i < n - 1) SILVER else Color.WHITE
            for (k in 0 until m.groups[i].second) plateCell(c, 415 + k * w, y, w - 3, h - 3, m.forward[at++], bg, if (dark) Color.WHITE else INK)
            y += h
        }
        y += 5
        text(c, "REVERSA", 417f, y + h / 2 - 1.5f, 15f, DIM, align = Paint.Align.LEFT)
        val rw = 255f / maxOf(m.reverse.size, 4)
        // Con una sola reversa sí se sabe cuál es.
        m.reverse.forEachIndexed { i, g -> val on = m.reverse.size == 1 && cab.gear == "R"; plateCell(c, 475 + i * rw, y, rw - 3, h - 3, g, if (on) AMBER else Color.BLACK, if (on) INK else Color.WHITE) }
        if (seq) {
            number(c, 415f, AUTO_T, 585f, 276f, "MARCHA", 72f)
            neutralKey(c, 415f, 286f, 585f, 383f, 50f, "MANTÉN: EMPAREJAR")
            pusher(c, 595f, AUTO_T, 730f, 386f, AUTO_Y, 26f, 36f)
            return
        }
        gate(c, 415f, 200f, 600f, 386f, 0f, 0f, 0f)
        box(c, 431f, 323f, 584f, 345f, 11f, Color.BLACK); frame(c, 431f, 323f, 584f, 345f, 11f, 2f, 0xFFC4C7CB.toInt())
        "RND".forEachIndexed { i, g ->
            val x = GATE_X[i]; val on = cab.gear == "$g"
            tile(c, x - 25, 222f, x + 25, 280f, on, false); text(c, "$g", x, 251f, 38f, if (on) INK else Color.WHITE, plateFont)
            box(c, x - 1.5f, 283f, x + 1.5f, 321f, 0f, 0xFFC4C7CB.toInt())
        }
        knob(c, gateY ?: GATE_X["RND".indexOf(cab.gear).coerceAtLeast(0)], 334f, 33f, cab.gear, 24f)
        for ((i, name) in listOf("up", "down").withIndex()) {
            val top = 200f + i * 95; val on = name in busy; val color = if (on) INK else CREAM
            key(c, 610f, top, 120f, "", on, 88f)
            text(c, if (i == 0) "+" else "−", 670f, top + 34, 56f, color); text(c, if (i == 0) "SUBIR" else "BAJAR", 670f, top + 72, 17f, color)
        }
    }
    private fun plateCell(c: Canvas, l: Float, top: Float, w: Float, h: Float, s: String, bg: Int, ink: Int) {
        box(c, l, top, l + w, top + h, 5f, bg); frame(c, l, top, l + w, top + h, 5f, 1.5f, Color.WHITE)
        fitText(c, s, l + w / 2, top + h / 2, minOf(20f, h * .74f), w - 7, ink, plateFont)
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
            if (on) text(c, "EN USO" + (cab.choice.model?.let { ": ${it.short}" } ?: ""), x + 122, y + 146, 18f, AMBER, align = Paint.Align.LEFT)
            else if (b.models.isNotEmpty()) text(c, "ELEGIR MODELO", x + 122, y + 146, 18f, CREAM, align = Paint.Align.LEFT)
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

    /** Modelos de la lista; en la automática, primero la que no dice cuál es. */
    private fun list(): List<Model?> = if (family == Box.AUTOMATIC) listOf(null) + family.models else family.models
    private fun modelCols() = if (family == Box.AUTOMATIC) 4 else 5
    private fun modelRows() = if (family == Box.AUTOMATIC) 5 else (list().size + modelCols() - 1) / modelCols()
    private fun sheets() = (list().size + modelCols() * modelRows() - 1) / (modelCols() * modelRows())
    private fun modelW() = (891f - (modelCols() - 1) * 8) / modelCols()
    private fun modelH() = 348f / modelRows()
    private fun modelAt(i: Int) = list().getOrNull(sheet * modelCols() * modelRows() + i)

    private fun drawModels(c: Canvas) {
        header(c, "${family.title}: ELIGE EL MODELO")
        if (sheets() > 1) key(c, 560f, 6f, 190f, "MÁS MODELOS: ${sheet + 1} DE ${sheets()}", false)
        val w = modelW(); val h = modelH() - 8; val now = if (cab.choice.box == family) cab.choice.model else if (family == Box.SEQUENTIAL) Model.DEFAULT else null
        for (i in 0 until modelCols() * modelRows()) {
            val m = modelAt(i) ?: if (i == 0 && sheet == 0 && family == Box.AUTOMATIC) null else break
            val x = 12 + (i % modelCols()) * (w + 8); val y = 60 + (i / modelCols()) * modelH(); val on = m === now && (m != null || cab.choice.box == family)
            val cx = x + w / 2; val ink = if (on) AMBER else CREAM
            card(c, x, y, w, h, on)
            if (m == null) { fitText(c, "SIN MODELO", cx, y + h * .36f, 23f, w - 16, ink); text(c, "Solo R, N, D, + y −", cx, y + h * .74f, 17f, DIM); continue }
            val info = "${m.forward.size} adelante · ${m.reverse.size} reversa${if (m.reverse.size == 1) "" else "s"}"
            if (family == Box.AUTOMATIC) { fitText(c, m.id, cx, y + h * .36f, 23f, w - 16, ink); text(c, info, cx, y + h * .74f, 17f, DIM) }
            else { text(c, m.brand, cx, y + h * .17f, 19f, DIM); fitText(c, m.number, cx, y + h * .48f, minOf(52f, h * .42f), w - 16, ink); fitText(c, info, cx, y + h * .83f, 18f, w - 16, CREAM) }
        }
    }

    /** ¿Lleva retardador, y de cuántos niveles? Depende de la versión del camión, y el juego no lo dice. */
    private fun drawVersion(c: Canvas) {
        val ch = pending ?: return; val all = ch.retarders.sorted(); val w = (891f - (all.size - 1) * 12) / all.size
        header(c, if (0 in all) "¿TU CAJA LLEVA RETARDADOR?" else "¿CUÁNTOS NIVELES TIENE EL RETARDADOR?")
        fitText(c, ch.title, 457f, 92f, 32f, 860f, CREAM)
        all.forEachIndexed { i, n ->
            val x = 12 + i * (w + 12); val on = n == cab.levels(ch)
            card(c, x, 128f, w, 180f, on)
            text(c, if (n == 0) "NO" else "$n", x + w / 2, 200f, 84f, if (on) AMBER else CREAM); text(c, if (n == 0) "SIN RETARDADOR" else "NIVELES", x + w / 2, 272f, 24f, if (on) AMBER else CREAM)
        }
        fitText(c, ch.note, 457f, 346f, 24f, 870f, CREAM); text(c, "Se guarda para esta caja. Para cambiarlo, vuelve a elegirla.", 457f, 382f, 19f, DIM)
    }

    internal fun key(c: Canvas, x: Float, y: Float, w: Float, s: String, on: Boolean, h: Float = 46f) {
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
                    Screen.CABIN -> grabCabin(x(i), y(i)); Screen.DASH -> dash.grab(x(i), y(i))
                    Screen.BOXES -> grabBoxes(x(i), y(i)); Screen.MODELS -> grabModels(x(i), y(i)); Screen.VERSION -> grabVersion(x(i), y(i))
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

    fun dropFingers() { val all = grips.values.toList(); grips.clear(); all.forEach { (it.drop ?: it.up)() }; busy.clear(); cab.releaseAll() }

    /** Un control, un dedo: el segundo dedo sobre el mismo control se ignora. */
    internal fun own(name: String, g: () -> Grip): Grip? {
        if (!busy.add(name)) return null
        val inner = g()
        return Grip(inner.move, { busy.remove(name); (inner.drop ?: inner.up)() }) { busy.remove(name); inner.up() }
    }
    internal fun tick() { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    internal fun tap(action: () -> Unit): Grip { tick(); action(); return Grip() }
    internal fun hold(b: Int): Grip? = own("b$b") { tick(); cab.held.add(b); Grip(up = { cab.held.remove(b) }) }

    private fun pedal(name: String, gas: Boolean, y0: Float, set: (Float) -> Unit) = own(name) {
        val mv = { _: Float, y: Float -> set(((391 - pedalHeight(gas) / 2 - y) / pedalTravel(gas)).coerceIn(0f, 1f)) }
        mv(0f, y0); Grip(mv) { set(0f) }
    }

    internal fun say(s: String) { notice = s; noticeEnd = SystemClock.uptimeMillis() + 2500; invalidate() }
    /** Vuelve una pantalla atrás en la elección de caja; false si no estaba ahí. */
    fun back(): Boolean {
        screen = when (screen) { Screen.BOXES -> Screen.CABIN; Screen.MODELS -> Screen.BOXES; Screen.VERSION -> if (pending?.model == null) Screen.BOXES else Screen.MODELS; else -> return false }
        return true
    }
    private fun openBoxes() { val why = cab.blocked(); if (why != null) say(why) else screen = Screen.BOXES }
    /** Si el retardador depende de la versión, antes lo pregunta. */
    private fun choose(new: Choice) { if (new.retarders.size > 1) { pending = new; screen = Screen.VERSION } else finish(new, new.retarders[0]) }
    private fun finish(new: Choice, retarder: Int) {
        val why = cab.choose(new, retarder)
        if (why != null) return say(why)
        onChoice(new); screen = Screen.CABIN
    }

    private fun grabBoxes(x: Float, y: Float): Grip? {
        if (y < 58) return if (x > 740) tap { back() } else null
        val b = Box.entries[((y - 58) / 174).toInt().coerceIn(0, 1) * 3 + ((x - 9) / 299).toInt().coerceIn(0, 2)]
        return tap { if (b.models.isNotEmpty()) { family = b; sheet = 0; screen = Screen.MODELS } else choose(Choice(b)) }
    }
    private fun grabModels(x: Float, y: Float): Grip? {
        if (y < 56) return if (x > 755) tap { back() } else if (x > 555 && sheets() > 1) tap { sheet = (sheet + 1) % sheets() } else null
        val i = ((y - 56) / modelH()).toInt().coerceIn(0, modelRows() - 1) * modelCols() + ((x - 8) / (modelW() + 8)).toInt().coerceIn(0, modelCols() - 1)
        if (i >= list().size - sheet * modelCols() * modelRows()) return null
        return tap { choose(Choice(family, modelAt(i))) }
    }
    private fun grabVersion(x: Float, y: Float): Grip? {
        if (y < 56) return if (x > 740) tap { back() } else null
        val ch = pending ?: return null; val all = ch.retarders.sorted()
        return if (y in 122f..314f) tap { finish(ch, all[((x - 6) / (903f / all.size)).toInt().coerceIn(0, all.size - 1)]) } else null
    }

    /** Guarda lo elegido. */
    internal fun save() = onChoice(cab.choice)
    private fun toggleMode() { val why = cab.toggleMode(); if (why != null) say(why) else onChoice(cab.choice) }

    /** Subir y bajar. Tocar una marcha de la placa no hace nada: el juego cambia de una en una. */
    private fun grabStepped(x: Float, y: Float): Grip? {
        val simple = cab.sequential && cab.choice.box.isSequence
        val auto = automatic != null
        val cy = if (modeInside) 182f else if (simple) 206f else if (auto) AUTO_Y else 256f; val travel = if (modeInside) 58f else if (simple) 74f else if (auto) 26f else 40f
        return when {
            modeInside && y >= 345 -> grabMode(x)
            if (simple) x >= 595 else if (auto) x >= 590 && y >= AUTO_T - 6 else x >= 581 && y >= 126 -> own("lever") {
                val mv = { _: Float, py: Float ->
                    val d = cab.lever.move((py - cy) / travel)
                    if (d != 0) { val before = cab.gear; cab.shift(d > 0); if (cab.gear != before || before == "M") tick() }
                }
                mv(x, y); Grip(mv) { cab.lever.release() }
            }
            if (simple) y >= (if (modeInside) 187 else 203) else if (auto) y >= 281 && x < 590 else y >= 296 && x < (if (cab.choice.box.isSequence) 502 else 581) ->
                own("neutral") { tick(); cab.neutral(); postDelayed(resync, 600); Grip(up = { removeCallbacks(resync) }) }
            else -> null
        }
    }
    private fun grabMode(x: Float): Grip? = if ((x >= 572) != cab.sequential) tap(::toggleMode) else null
    /** La H de las Raiden y las Eaton de Otras. Dejar el dedo quieto en neutral empareja, como mantener N. */
    private fun grabGrid(g: RangeShifter, x: Float, y: Float): Grip? = when {
        y >= 345 -> grabMode(x)
        y < SEL_B + 2 && cab.choice.model!!.splits ->
            if (x < RANGE_L - 3) grabSplitter(x, y, g.high) { g.toggleSplit(); cab.followGrid() } else if (g.ranges == 1) null else grabRange(x, y, g.range > 0) { g.changeRange(g.range == 0) }
        y < SEL_B + 2 -> if (x < GRID_L || g.ranges == 1) null else if (x < GRID_L + 98) tap { g.chooseRange(g.ranges - 1 - keyAt(y, g.ranges)) } else tap { g.changeRange(y < 83) }
        else -> own("lever") {
            if (g.slot == 0 && abs(y - GRID_Y) < GRID_H * .1f) postDelayed(resync, 600)
            val mv = { px: Float, py: Float ->
                val before = g.slot
                g.move((px - GX) / GW, (py - GRID_T) / GRID_H)
                if (abs(py - GRID_Y) >= GRID_H * .1f) removeCallbacks(resync)
                if (g.slot != before) { tick(); if (g.slot != 0) cab.followGrid() }
            }
            // Cruzar neutral no manda nada; soltar la palanca ahí, sí.
            g.grab((x - GX) / GW); Grip(mv) { removeCallbacks(resync); g.release(); cab.followGrid() }
        }
    }
    private val automatic get() = cab.choice.model?.takeIf { cab.choice.box == Box.AUTOMATIC }
    private fun grabSelector(x: Float, y: Float): Grip? = if (automatic != null) grabShort(x, y) else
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

    /** El selector acostado de la automática con modelo. */
    private fun grabShort(x: Float, y: Float): Grip? = when {
        y < 194 -> null
        x < 605 -> own("gate") {
            val first = cab.gear; var moved = false
            val mv = { px: Float, _: Float ->
                gateY = px.coerceIn(GATE_X[0], GATE_X[2])
                val to = if (px < 478) "R" else if (px < 537) "N" else "D"
                if (to != cab.gear) { moved = true; tick(); cab.select(to) }
            }
            mv(x, y); Grip(mv) { gateY = null; if (!moved) cab.select(first) }
        }
        else -> (y < 291).let { up -> own(if (up) "up" else "down") { tick(); cab.manual(up); Grip() } }
    }

    /** Un nivel más o menos. */
    internal fun stepRetarder(up: Boolean): Grip? = own(if (up) "ret+" else "ret-") { tick(); cab.stepRetarder(up); Grip() }
    private fun grabPlate(x: Float, y: Float): Grip? {
        if (cab.maxRetarder == 0) return grabLever(x, y)
        if (y >= 336) return grabRetarder(412f, BARS + 4, x)
        if (x >= 687) return stepRetarder(y < 180)
        fun px(a: Float) = PLATE_X + (a - PLATE_X) / SMALL
        fun py(a: Float) = PLATE_Y + (a - PLATE_Y) / SMALL
        val g = grabLever(px(x), py(y)) ?: return null
        return Grip({ a, b -> g.move(px(a), py(b)) }, g.drop, g.up)
    }
    private fun grabLever(x: Float, y: Float): Grip? = when {
        cab.grid != null -> grabGrid(cab.grid!!, x, y)
        cab.stepped -> grabStepped(x, y)
        !cab.choice.box.isH -> grabSelector(x, y)
        y < SEL_B + 2 -> cab.shifter.let { s -> when {
            x < RANGE_L - 3 -> if (!s.splitActive) null else grabSplitter(x, y, s.splitHigh, s::toggleSplit)
            else -> grabRange(x, y, s.high, s::toggleRange)
        } }
        else -> own("lever") {
            val mv = { px: Float, py: Float ->
                val before = cab.shifter.slot
                cab.shifter.move((px - GX) / GW, (py - GT) / GH)
                if (cab.shifter.slot != before) tick()
            }
            mv(x, y); Grip(mv) { cab.shifter.release() }
        }
    }

    private fun grabCabin(x: Float, y: Float): Grip? = when {
        x < 87 -> pedal("clutch", false, y) { cab.clutch = it }
        x >= 828 -> pedal("gas", true, y) { cab.gas = it }
        x >= 748 -> pedal("brake", false, y) { cab.brake = it }
        x < 165 && y > 345 -> tap(::openBoxes)
        !modeInside && x in 317f..400f && y > 345 -> tap(::toggleMode)
        x >= 400 -> grabPlate(x, y)
        y < 66 -> when {
            x < 157 -> tap { cab.turnSignal(Btn.LEFT) }
            x < 261 -> tap(onConnectionTap)
            x < 329 -> tap { cab.turnSignal(Btn.RIGHT) }
            else -> tap { cab.page = Page.MAIN; screen = Screen.DASH }
        }
        hypot(x - WX, y - WY) < 50 -> hold(Btn.HORN)
        hypot(x - WX, y - WY) < 165 -> own("wheel") {
            cab.wheel.grab(bearing(x, y)); Grip({ a, b -> if (hypot(a - WX, b - WY) > 20) cab.wheel.move(bearing(a, b)) }) { cab.wheel.release() }
        }
        else -> null
    }
    private fun bearing(x: Float, y: Float) = Math.toDegrees(atan2((y - WY).toDouble(), (x - WX).toDouble())).toFloat()

    companion object {
        const val W = 915f; const val H = 412f
        private const val WX = 242f; private const val WY = 220f
        private const val GX = 408f; private const val GT = 132f; private const val GW = 329f; private const val GH = 258f; private const val GY = GT + GH / 2
        private val COLX = Shifter.COLS.map { GX + it * GW }
        private const val CELL_TOP = GT + .125f * GH; private const val CELL_BOTTOM = GT + .875f * GH
        private const val SILVER = 0xFFB4B7BC.toInt(); private const val GAP = 0xFF303236.toInt()
        private const val GRID_T = 128f; private const val GRID_H = 216f; private const val GRID_Y = 236f; private const val GRID_TOP = 164f; private const val GRID_BOTTOM = 308f
        /** Selectores de splitter y rango, arriba de la placa: recuadros y teclas. */
        private const val SEL_T = 23f; private const val SEL_B = 127f; private const val KEYS_T = 43f; private const val KEYS_B = 121f
        private const val SPLIT_L = 413f; private const val SPLIT_R = 569f; private const val RANGE_L = 575f; private const val RANGE_R = 732f; private const val GRID_L = 563f
        private val STEPX = listOf(440f, 496f, 552f); private val GATE_Y = listOf(87f, 206.5f, 326f); private val GATE_X = listOf(449f, 507.5f, 566f)
        /** Placa con retardador: esquina, tamaño y ancho de sus barras. */
        private const val PLATE_X = 407f; private const val PLATE_Y = 17f; private const val SMALL = .836f; private const val BARS = 321f
        /** Mando de la automática con modelo en SECUENCIAL: dónde empieza y el centro de la palanca. */
        private const val AUTO_T = 164f; private const val AUTO_Y = 275f
        internal const val CHROME = 0xFF8B8E93.toInt()
        private const val BACK = 0xFF1A0D08.toInt(); internal const val INK = 0xFF0B0B0C.toInt(); internal const val CREAM = 0xFFF6EFE4.toInt()
        internal const val AMBER = 0xFFFFB640.toInt(); internal const val DIM = 0xFFA9ABAF.toInt(); private const val GREEN = 0xFF5DFF97.toInt(); private const val RED = 0xFFFF4A3D.toInt()
        private fun pedalHeight(gas: Boolean) = if (gas) 156f else 112f
        private fun pedalTravel(gas: Boolean) = if (gas) 168f else 212f
    }
}
