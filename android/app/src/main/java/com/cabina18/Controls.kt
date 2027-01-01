package com.cabina18

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/** Botones de vJoy (1..32). Ver docs/diseno-y-plan.md. */
object Btn {
    const val R = 1; const val LO = 2; const val G1 = 3; const val G2 = 4; const val G3 = 5; const val G4 = 6
    const val RANGE = 7; const val SPLIT = 8; const val HORN = 9; const val AIR_HORN = 10
    const val LEFT = 11; const val RIGHT = 12; const val PARK = 13; const val TRAILER = 14; const val ENGINE = 15
    const val LIGHTS = 16; const val HIGH = 17; const val HAZARD = 18; const val WIPERS = 19; const val ATTACH = 20
    const val CAMERA = 21; const val MAP = 22; const val ACTIVATE = 23; const val RET_DOWN = 24; const val RET_UP = 25
    const val JAKE_UP = 26; const val JAKE_DOWN = 27; const val CRUISE = 28; const val CRUISE_DOWN = 29; const val CRUISE_UP = 30
}

fun bit(button: Int): Int = 1 shl (button - 1)

/** Palanca en H. Coordenadas de 0 a 1 dentro de la placa. */
class Shifter {
    var x = .5f; private set
    var y = .5f; private set
    var high = false; private set
    var engagedHigh = false; private set
    var splitHigh = false; private set

    val waiting get() = high != engagedHigh
    val column get() = COLS.indexOf(nearest(x))
    /** 0 arriba, 1 abajo, -1 neutral. */
    val row get() = if (y < .4f) 0 else if (y > .6f) 1 else -1

    /** Botón de la posición actual; 0 en neutral o en LO con rango alto (sin marcha en la placa). */
    val slot: Int get() = when {
        row < 0 -> 0
        column == 0 -> if (row == 0) Btn.R else if (engagedHigh) 0 else Btn.LO
        else -> Btn.G1 + (column - 1) * 2 + row
    }

    val gear: String get() {
        val name = when (slot) {
            0 -> return "N"
            Btn.R -> "R·"
            Btn.LO -> "LO·"
            else -> "${slot - Btn.G1 + 1 + if (engagedHigh) 4 else 0}"
        }
        return name + if (splitHigh) "H" else "L"
    }

    fun toggleRange() { high = !high; if (row < 0) engagedHigh = high }
    fun toggleSplit() { splitHigh = !splitHigh }

    fun move(px: Float, py: Float) {
        val cx = px.coerceIn(COLS[0], COLS[2])
        if (abs(py - .5f) < .1f) {
            if (y == .5f) x = cx
            y = .5f
            engagedHigh = high
            return
        }
        val n = nearest(x)
        if (y == .5f && abs(n - x) > .1f) { x = cx; return }
        x = n
        // Un dedo rápido puede saltar de una marcha a la opuesta sin muestrear el centro.
        if ((y - .5f) * (py - .5f) < 0) engagedHigh = high
        y = py.coerceIn(TOP, BOTTOM)
    }

    fun release() {
        y = if (y < .4f) TOP else if (y > .6f) BOTTOM else .5f
        if (y == .5f) { x = .5f; engagedHigh = high } else x = nearest(x)
    }

    fun buttons(): Int = (if (slot > 0) bit(slot) else 0) or
        (if (engagedHigh) bit(Btn.RANGE) else 0) or (if (splitHigh) bit(Btn.SPLIT) else 0)

    private fun nearest(v: Float) = COLS.minByOrNull { abs(it - v) }!!

    companion object {
        val COLS = listOf(.18f, .5f, .82f)
        const val TOP = .34f
        const val BOTTOM = .66f
    }
}

/** Volante: suma giros del dedo y vuelve solo al centro. */
class Wheel {
    var angle = 0f; private set
    private var last: Float? = null

    fun grab(deg: Float) { last = deg }
    fun move(deg: Float) {
        val l = last ?: return
        var d = deg - l
        if (d > 180) d -= 360 else if (d < -180) d += 360
        last = deg
        angle = (angle + d).coerceIn(-MAX, MAX)
    }
    fun release() { last = null }
    fun tick(seconds: Float) {
        if (last != null || angle == 0f) return
        val step = RETURN_SPEED * seconds
        angle = if (abs(angle) <= step) 0f else angle - step * (if (angle > 0) 1 else -1)
    }

    companion object { const val MAX = 450f; const val RETURN_SPEED = 1200f }
}

/** Toques cortos para acciones que el juego alterna. Cuenta tiempo propio para ser comprobable. */
class Pulses {
    private val pending = IntArray(33)
    private val clock = IntArray(33)

    fun press(button: Int, times: Int = 1) { pending[button] += times }
    fun clear() { pending.fill(0); clock.fill(0) }

    fun tick(ms: Int): Int {
        var mask = 0
        for (b in 1..32) {
            if (pending[b] == 0) continue
            if (clock[b] < ON_MS) mask = mask or bit(b)
            clock[b] += ms
            if (clock[b] >= ON_MS + OFF_MS) { clock[b] = 0; pending[b]-- }
        }
        return mask
    }

    companion object { const val ON_MS = 120; const val OFF_MS = 100 }
}

object Packet {
    const val SIZE = 20
    private fun unit(v: Float) = (v.coerceIn(0f, 1f) * 65535).roundToInt().toShort()

    fun encode(seq: Int, wheelDeg: Float, gas: Float, brake: Float, clutch: Float, buttons: Int): ByteArray =
        ByteBuffer.allocate(SIZE).put("C18".toByteArray()).put(1).putInt(seq)
            .putShort(unit(.5f + wheelDeg / (2 * Wheel.MAX)))
            .putShort(unit(gas)).putShort(unit(brake)).putShort(unit(clutch)).putInt(buttons).array()
}
