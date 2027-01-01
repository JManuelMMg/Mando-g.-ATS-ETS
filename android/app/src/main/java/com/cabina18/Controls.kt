package com.cabina18

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/** Botones de vJoy del 1 al 32. Los demás, hasta el 122, están en Pages.kt. Ver docs/diseno-y-plan.md. */
object Btn {
    const val R = 1; const val LO = 2; const val G1 = 3; const val G2 = 4; const val G3 = 5; const val G4 = 6
    const val RANGE = 7; const val SPLIT = 8; const val HORN = 9; const val AIR_HORN = 10
    const val LEFT = 11; const val RIGHT = 12; const val PARK = 13; const val TRAILER = 14; const val ENGINE = 15
    const val LIGHTS = 16; const val HIGH = 17; const val HAZARD = 18; const val WIPERS = 19; const val ATTACH = 20
    const val CAMERA = 21; const val MAP = 22; const val ACTIVATE = 23; const val RET_DOWN = 24; const val RET_UP = 25
    const val JAKE_UP = 26; const val JAKE_DOWN = 27; const val CRUISE = 28; const val CRUISE_DOWN = 29; const val CRUISE_UP = 30
    const val SHIFT_UP = 31; const val SHIFT_DOWN = 32
    // Las cajas sin H reutilizan botones de la palanca.
    const val REVERSE = 1; const val NEUTRAL = 2; const val DRIVE = 3
}

/** Máscara de un botón del 1 al 32, los que usan las palancas. */
fun bit(button: Int): Int = 1 shl (button - 1)

/** Botones del 1 al 128, cada uno en un bit. */
class Mask(vararg buttons: Int) {
    val words = IntArray(SIZE / 32)
    init { buttons.forEach(::add) }
    fun add(b: Int) { words[(b - 1) / 32] = words[(b - 1) / 32] or (1 shl (b - 1) % 32) }
    fun add(o: Mask): Mask { for (i in words.indices) words[i] = words[i] or o.words[i]; return this }
    operator fun contains(b: Int) = words[(b - 1) / 32] ushr (b - 1) % 32 and 1 == 1
    val list get() = (1..SIZE).filter { it in this }
    override fun equals(other: Any?) = other is Mask && words.contentEquals(other.words)
    override fun hashCode() = words.contentHashCode()
    override fun toString() = list.toString()

    companion object { const val SIZE = 128 }
}

/** Palanca en H. Coordenadas de 0 a 1 dentro de la placa. */
class Shifter(private val box: Box = Box.EATON18) {
    var x = .5f; private set
    var y = .5f; private set
    var high = false; private set
    var engagedHigh = false; private set
    var splitHigh = false; private set

    val waiting get() = high != engagedHigh
    val column get() = COLS.indexOf(nearest(x))
    /** 0 arriba, 1 abajo, -1 neutral. */
    val row get() = if (y < .4f) 0 else if (y > .6f) 1 else -1

    /** Botón de la posición actual; 0 en neutral o en una casilla que no existe en rango alto (LO y L). */
    val slot: Int get() {
        val b = column * 2 + row + 1
        return if (row < 0 || b == Btn.LO && engagedHigh && box != Box.EATON10) 0 else b
    }

    /** La de 13 solo divide de 5 a 8; la de 10 no tiene splitter. */
    val splitActive get() = when (box) {
        Box.EATON18 -> true
        Box.EATON13 -> engagedHigh && slot != Btn.R
        else -> false
    }

    val gear: String get() {
        val name = when (slot) {
            0 -> return "N"
            Btn.R -> if (box == Box.EATON18) (if (engagedHigh) "R2" else "R1") else if (engagedHigh) "RH" else "RL"
            else -> box.cells[slot - 2].let { if (engagedHigh) it.first else it.second } + if (slot == Btn.LO && box == Box.EATON18) "·" else ""
        }
        return name + if (!splitActive) "" else if (splitHigh) "H" else "L"
    }

    fun toggleRange() { high = !high; if (row < 0) engage() }
    fun toggleSplit() { if (splitActive) splitHigh = !splitHigh }

    private fun engage() {
        engagedHigh = high
        if (box == Box.EATON13 && !high) splitHigh = false // en rango bajo queda en L, como el seguro de la perilla real
    }

    fun move(px: Float, py: Float) {
        val cx = px.coerceIn(COLS[0], COLS[2])
        if (abs(py - .5f) < .1f) {
            if (y == .5f) x = cx
            y = .5f
            engage()
            return
        }
        val n = nearest(x)
        if (y == .5f && abs(n - x) > .1f) { x = cx; return }
        x = n
        // Un dedo rápido puede saltar de una marcha a la opuesta sin muestrear el centro.
        if ((y - .5f) * (py - .5f) < 0) engage()
        y = py.coerceIn(TOP, BOTTOM)
    }

    fun release() {
        y = if (y < .4f) TOP else if (y > .6f) BOTTOM else .5f
        if (y == .5f) { x = .5f; engage() } else x = nearest(x)
    }

    fun buttons(): Int = (if (slot > 0) bit(slot) else 0) or
        (if (engagedHigh) bit(Btn.RANGE) else 0) or (if (splitHigh && splitActive) bit(Btn.SPLIT) else 0)

    private fun nearest(v: Float) = COLS.minByOrNull { abs(it - v) }!!

    companion object {
        val COLS = listOf(.18f, .5f, .82f)
        const val TOP = .34f
        const val BOTTOM = .66f
    }
}

/**
 * Palanca en H de las Raiden y de las Eaton de Otras: la reversa y las marchas de cada rango, según el modelo.
 * Como en la Eaton 18, el rango se prepara antes y entra al pasar por neutral.
 */
class RangeShifter(private val model: Model) {
    val columns = when ((model.slots + 1) / 2) {
        2 -> listOf(.2f, .8f)
        3 -> listOf(.18f, .5f, .82f)
        4 -> listOf(.14f, .38f, .62f, .86f)
        else -> listOf(.115f, .3075f, .5f, .6925f, .885f)
    }
    private val near = (columns[1] - columns[0]) * .6f
    var x = .5f; private set
    var y = .5f; private set
    /** Rango elegido, desde 0, y el que está engranado. */
    var range = 0; private set
    var engaged = 0; private set
    /** Splitter en H. Cambia al momento, también con la marcha puesta. */
    var high = false; private set
    val ranges get() = model.ranges
    val waiting get() = range != engaged

    /** Casilla, desde 1, primero la de arriba y luego la de abajo de cada columna; 0 en neutral. */
    val slot get() = if (y == .5f) 0 else slotAt(nearest(x), y)
    /** Marcha que pide la palanca: 0 neutral, positivo adelante y negativo reversa. */
    val target get() = if (slot == 0) 0 else model.at(slot, engaged, high)

    fun toggleSplit() { high = !high }
    fun changeRange(up: Boolean) = chooseRange(range + if (up) 1 else -1)
    fun chooseRange(to: Int) { range = to.coerceIn(0, ranges - 1); if (slot == 0) engaged = range }

    /** El dedo toca la pantalla: nunca mete una marcha, solo acerca la palanca si está en neutral. */
    fun grab(px: Float) { if (slot == 0) move(px, .5f) }
    fun move(px: Float, py: Float) {
        val cx = px.coerceIn(columns.first(), columns.last()); val n = nearest(x)
        if (abs(py - .5f) < .1f) { if (y == .5f) x = cx; neutral(); return }
        val from = y
        if ((y - .5f) * (py - .5f) <= 0) { // sale de neutral o lo cruza, aunque el dedo se salte el centro
            neutral()
            // Solo entra en la columna que está bajo el dedo, y si esa casilla existe.
            if (from == .5f && abs(n - x) > .08f || abs(cx - n) > near || slotAt(n, py) > model.slots) { x = cx; return }
        }
        x = n; y = py.coerceIn(TOP, BOTTOM)
    }
    fun release() {
        if (y == .5f) { x = .5f; engaged = range } else { x = nearest(x); y = if (y < .5f) TOP else BOTTOM }
    }
    private fun neutral() { y = .5f; engaged = range }
    private fun slotAt(column: Float, v: Float) = columns.indexOf(column) * 2 + if (v < .5f) 1 else 2
    private fun nearest(v: Float) = columns.minByOrNull { abs(it - v) }!!

    companion object { const val TOP = .42f; const val BOTTOM = .58f }
}

/** Volante: suma giros del dedo y vuelve solo al centro. [turn]: grados de tope a tope. [fast]: regreso RÁPIDO. */
class Wheel(turn: Int = TURNS[1], fast: Boolean = false) {
    var turn = turn.takeIf { it in TURNS } ?: TURNS[1]; private set
    var fast = fast; private set
    /** Grados hasta el tope de cada lado: ahí el eje va al 100 %. */
    val lock get() = turn / 2f
    val speed get() = if (fast) FAST else NORMAL
    /** Suelto y en el centro: solo así se cambian sus ajustes. */
    val resting get() = last == null && angle == 0f
    fun set(turn: Int = this.turn, fast: Boolean = this.fast): Boolean { if (!resting || turn !in TURNS) return false; this.turn = turn; this.fast = fast; return true }
    var angle = 0f; private set
    private var last: Float? = null

    fun grab(deg: Float) { last = deg }
    fun move(deg: Float) {
        val l = last ?: return
        var d = deg - l
        if (d > 180) d -= 360 else if (d < -180) d += 360
        last = deg
        angle = (angle + d).coerceIn(-lock, lock)
    }
    fun release() { last = null }
    fun tick(seconds: Float) {
        if (last != null || angle == 0f) return
        val step = speed * seconds
        angle = if (abs(angle) <= step) 0f else angle - step * (if (angle > 0) 1 else -1)
    }

    companion object {
        /** Giros que se pueden elegir; de fábrica, el segundo. */
        val TURNS = listOf(360, 540, 720, 900)
        /** Regreso al centro, en grados por segundo. */
        const val NORMAL = 700f; const val FAST = 1200f
    }
}

/** Toques cortos para acciones que el juego alterna. Cuenta tiempo propio para ser comprobable. */
class Pulses {
    private val pending = IntArray(Mask.SIZE + 1)
    private val clock = IntArray(Mask.SIZE + 1)

    fun press(button: Int, times: Int = 1) { pending[button] += times }
    fun clear() { pending.fill(0); clock.fill(0) }
    /** Ese botón tiene un toque en marcha o esperando. */
    fun has(button: Int) = pending[button] > 0
    val busy get() = pending.any { it > 0 }

    /** Da por entregados los pulsos ya empezados y devuelve los que seguían pisados. */
    fun finish(): Mask {
        val mask = Mask()
        for (b in 1..Mask.SIZE) if (clock[b] > 0) { if (clock[b] < ON_MS) mask.add(b); clock[b] = 0; pending[b]-- }
        return mask
    }

    fun tick(ms: Int): Mask {
        val mask = Mask()
        for (b in 1..Mask.SIZE) {
            if (pending[b] == 0) continue
            if (clock[b] < ON_MS) mask.add(b)
            clock[b] += ms
            if (clock[b] >= ON_MS + OFF_MS) { clock[b] = 0; pending[b]-- }
        }
        return mask
    }

    companion object { const val ON_MS = 120; const val OFF_MS = 100 }
}

object Packet {
    const val SIZE = 20
    const val SIZE2 = 25
    const val SIZE3 = 27
    const val SIZE4 = 59
    const val SIZE5 = 61
    private const val GEAR = 4
    private fun unit(v: Float) = (v.coerceIn(0f, 1f) * 65535).roundToInt().toShort()

    fun encode(seq: Int, wheelDeg: Float, gas: Float, brake: Float, clutch: Float, buttons: Int, lock: Float = 450f): ByteArray =
        ByteBuffer.allocate(SIZE).put("C18".toByteArray()).put(1).putInt(seq)
            .putShort(unit(.5f + wheelDeg / (2 * lock)))
            .putShort(unit(gas)).putShort(unit(brake)).putShort(unit(clutch)).putInt(buttons).array()

    /** Versión 2, la de la app 1.1: lo mismo más el tipo de caja y la marcha, en 4 letras Latin-1 rellenas con ceros. */
    fun encode2(seq: Int, wheelDeg: Float, gas: Float, brake: Float, clutch: Float, buttons: Int, box: Int, gear: String): ByteArray {
        val b = encode(seq, wheelDeg, gas, brake, clutch, buttons).copyOf(SIZE2)
        b[3] = 2; b[SIZE] = box.toByte()
        putGear(b, SIZE + 1, gear)
        return b
    }

    /** Versión 3, la de la app 1.2 a la 1.5: caja, modelo (desde 1, o 0), modo (1 secuencial) y marcha. */
    fun encode3(seq: Int, wheelDeg: Float, gas: Float, brake: Float, clutch: Float, buttons: Int, box: Int, model: Int, sequential: Boolean, gear: String): ByteArray {
        val b = encode(seq, wheelDeg, gas, brake, clutch, buttons).copyOf(SIZE3)
        b[3] = 3; b[SIZE] = box.toByte(); b[SIZE + 1] = model.toByte(); b[SIZE + 2] = if (sequential) 1 else 0
        putGear(b, SIZE + 3, gear)
        return b
    }
    /**
     * Versión 4, la de la app 1.6 a la 1.9: los 128 botones ([pressed]), lo encendido en pantalla ([on]), caja, modelo, modo,
     * nivel del retardador y su máximo, página del tablero, nivel del freno de motor y marcha.
     */
    fun encode4(seq: Int, wheelDeg: Float, gas: Float, brake: Float, clutch: Float, pressed: Mask, on: Mask, box: Int, model: Int, sequential: Boolean,
                retarder: Int, maxRetarder: Int, page: Int, jake: Int, gear: String, lock: Float = 450f): ByteArray {
        val b = encode(seq, wheelDeg, gas, brake, clutch, 0, lock).copyOf(SIZE4)
        b[3] = 4
        ByteBuffer.wrap(b).apply { position(SIZE - 4); (pressed.words + on.words).forEach(::putInt) }
        listOf(box, model, if (sequential) 1 else 0, retarder, maxRetarder, page, jake).forEachIndexed { i, v -> b[48 + i] = v.toByte() }
        putGear(b, 55, gear)
        return b
    }
    /** Versión 5, la que usa la app: la 4 más el giro del volante, en decenas de grados, y si el regreso es RÁPIDO. */
    fun encode5(v4: ByteArray, turn: Int, fast: Boolean) = v4.copyOf(SIZE5).also { it[3] = 5; it[SIZE4] = (turn / 10).toByte(); it[SIZE4 + 1] = if (fast) 1 else 0 }
    private fun putGear(b: ByteArray, at: Int, gear: String) { gear.toByteArray(Charsets.ISO_8859_1).copyInto(b, at, 0, minOf(gear.length, GEAR)) }
}

/** Toques que van de a uno y en orden, para que el juego no reciba dos a la vez. */
class InLine {
    private val queue = ArrayDeque<Int>()
    private val pulse = Pulses()
    fun add(button: Int, times: Int = 1) { repeat(times) { queue.add(button) } }
    /** Olvida lo que falta; el toque en marcha termina. */
    val busy get() = queue.isNotEmpty() || pulse.busy
    fun drop() { queue.clear() }
    fun clear() { queue.clear(); pulse.clear() }
    fun tick(ms: Int): Mask { if (!pulse.busy) queue.removeFirstOrNull()?.let { pulse.press(it) }; return pulse.tick(ms) }
    fun finish() = pulse.finish()
}
