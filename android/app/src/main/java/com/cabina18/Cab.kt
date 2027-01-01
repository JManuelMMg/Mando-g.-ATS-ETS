package com.cabina18

/** Estado de toda la cabina, sin nada de Android: lo que se pinta y lo que se envía. */
class Cab {
    val shifter = Shifter()
    val wheel = Wheel()
    val pulses = Pulses()
    var gas = 0f; var brake = 0f; var clutch = 0f
    var signal = 0
    var jake = 0; private set
    /** Interruptores que se quedan encendidos en pantalla. */
    val on = mutableSetOf(Btn.PARK, Btn.TRAILER)
    /** Botones sostenidos mientras el dedo está encima. */
    val held = mutableSetOf<Int>()
    private var seq = 0

    fun toggle(button: Int) { if (!on.remove(button)) on.add(button); pulses.press(button) }
    fun turnSignal(button: Int) { signal = if (signal == button) 0 else button; pulses.press(button) }
    fun setJake(level: Int) {
        val d = level - jake
        if (d != 0) pulses.press(if (d > 0) Btn.JAKE_UP else Btn.JAKE_DOWN, kotlin.math.abs(d))
        jake = level
    }

    /** Suelta todo lo que depende de un dedo. La marcha, el rango y los interruptores se conservan. */
    fun releaseAll() {
        gas = 0f; brake = 0f; clutch = 0f
        held.clear(); wheel.release(); shifter.release()
    }

    fun frame(ms: Int): ByteArray {
        wheel.tick(ms / 1000f)
        var b = shifter.buttons() or pulses.tick(ms)
        held.forEach { b = b or bit(it) }
        return Packet.encode(seq++, wheel.angle, gas, brake, clutch, b)
    }
}
