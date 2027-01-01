package com.cabina18

/** Estado de toda la cabina, sin nada de Android: lo que se pinta y lo que se envía. */
class Cab(choice: Choice = Choice.FACTORY) {
    var choice = choice; private set
    var shifter = Shifter(choice.box); private set
    private var sequence = choice.model?.let { Sequence(it) }
    private var selector = "N"
    val lever = PushLever()
    val wheel = Wheel()
    val pulses = Pulses()
    /** Cambios de marcha por mandar, en orden. Van de a uno para que el juego no reciba dos a la vez. */
    private val shifts = ArrayDeque<Int>()
    private val shiftPulse = Pulses()
    var gas = 0f; var brake = 0f; var clutch = 0f
    var signal = 0
    var jake = 0; private set
    /** Interruptores que se quedan encendidos en pantalla. */
    val on = mutableSetOf(Btn.PARK, Btn.TRAILER)
    /** Botones sostenidos mientras el dedo está encima. */
    val held = mutableSetOf<Int>()
    private var seq = 0

    val gear: String get() = when {
        choice.box.isH -> shifter.gear
        choice.box == Box.AUTOMATIC -> selector
        else -> sequence!!.gear
    }

    /** Por qué no se puede cambiar de caja ahora, o null si se puede. */
    val blocked: String? get() = when {
        gas > 0 -> "Suelta el gas para cambiar de caja"
        gear != "N" || choice.box.isH && shifter.row >= 0 -> "Pon neutral para cambiar de caja"
        else -> null
    }

    /** Cambia de caja y deja todo suelto y en neutral. Devuelve el motivo si no se puede. */
    fun choose(new: Choice): String? {
        blocked?.let { return it }
        choice = new
        shifter = Shifter(new.box); sequence = new.model?.let { Sequence(it) }; selector = "N"
        shifts.clear(); shiftPulse.clear(); pulses.clear()
        releaseAll()
        return null
    }

    /** Secuencial: sube o baja una marcha. En el tope no manda nada. */
    fun shift(up: Boolean) { if (sequence!!.step(up)) shifts.add(if (up) Btn.SHIFT_UP else Btn.SHIFT_DOWN) }
    fun neutral() { sequence!!.neutral(); shifts.add(Btn.NEUTRAL) }
    /** Olvida lo pendiente y deja la app y el juego en neutral. */
    fun resync() { shifts.clear(); neutral() }

    /** Automática: R, N o D. */
    fun select(to: String) {
        selector = to
        shifts.add(when (to) { "R" -> Btn.REVERSE; "D" -> Btn.DRIVE; else -> Btn.NEUTRAL })
    }
    /** Automática: cambio manual; la marcha la sabe solo el juego. */
    fun manual(up: Boolean) { shifts.add(if (up) Btn.SHIFT_UP else Btn.SHIFT_DOWN) }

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
        held.clear(); wheel.release(); shifter.release(); lever.release()
    }

    fun frame(ms: Int): ByteArray {
        wheel.tick(ms / 1000f)
        if (!shiftPulse.busy) shifts.removeFirstOrNull()?.let { shiftPulse.press(it) }
        return packet(pulses.tick(ms) or shiftPulse.tick(ms))
    }

    /** Último paquete antes de pausar. Un pulso a medias ya llegó a la PC: no se repite al volver. */
    fun lastFrame(): ByteArray { releaseAll(); return packet(pulses.finish() or shiftPulse.finish()) }

    private fun packet(pulsed: Int): ByteArray {
        var b = pulsed or if (choice.box.isH) shifter.buttons() else 0
        held.forEach { b = b or bit(it) }
        return Packet.encode2(seq++, wheel.angle, gas, brake, clutch, b, choice.box.id, gear)
    }
}
