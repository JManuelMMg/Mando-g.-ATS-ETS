package com.cabina18

/** Estado de toda la cabina, sin nada de Android: lo que se pinta y lo que se envía. */
class Cab(choice: Choice = Choice.FACTORY, modes: Set<Box> = emptySet()) {
    var choice = choice; private set
    private val sequentialBoxes = modes.toMutableSet()
    /** Cajas que van en modo SECUENCIAL, para guardarlas. */
    val modes: Set<Box> get() = sequentialBoxes
    /** La caja actual está en modo SECUENCIAL. */
    val sequential get() = choice.box in sequentialBoxes
    /** Se maneja subiendo y bajando: las cajas 1 y 6 siempre, las demás en SECUENCIAL. */
    val stepped get() = (sequential || choice.box.isSequence) && grid == null
    var shifter = Shifter(choice.box); private set
    private var sequence = newSequence()
    /** Palanca en H de las Raiden en modo PALANCA; null en las demás. */
    var grid = newGrid(); private set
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
    /** Lo último que se tocó en la app: el juego no avisa. Limpiaparabrisas de 0 a 4, luces 0 apagadas, 1 posición y 2 bajas, y cámara. */
    var wipers = 0; private set
    var lights = 0; private set
    private var camera = 0
    /** Página del tablero que se ve, para que la PC muestre la misma. */
    var page = Page.MAIN
    private var seq = 0

    val gear: String get() = when {
        sequence != null -> sequence!!.gear
        choice.box.isH -> shifter.gear
        else -> selector
    }

    private fun newGrid() = if (choice.box == Box.SEQUENTIAL && !sequential) RangeShifter(choice.model!!) else null
    private fun newSequence() = (choice.model?.let { it.forward to it.reverse } ?: if (sequential) choice.box.steps else null)?.let { Sequence(it.first, it.second) }

    /** Por qué no se puede cambiar de caja o de modo ahora, o null si se puede. */
    fun blocked(what: String = "caja"): String? = when {
        gas > 0 -> "Suelta el gas para cambiar de $what"
        gear != "N" || choice.box.isH && shifter.row >= 0 -> "Pon neutral para cambiar de $what"
        else -> null
    }

    /** Cambia de caja y deja todo suelto y en neutral. Devuelve el motivo si no se puede. */
    fun choose(new: Choice): String? {
        blocked()?.let { return it }
        choice = new; reset()
        return null
    }

    /** Pasa la caja actual de PALANCA a SECUENCIAL o al revés, con la misma regla. */
    fun toggleMode(): String? {
        blocked("modo")?.let { return it }
        if (!sequentialBoxes.remove(choice.box)) sequentialBoxes.add(choice.box)
        reset()
        return null
    }

    private fun reset() {
        shifter = Shifter(choice.box); sequence = newSequence(); grid = newGrid(); selector = "N"
        shifts.clear(); shiftPulse.clear(); pulses.clear()
        releaseAll()
    }

    /** Sube o baja una marcha. En el tope no manda nada. La automática pasa a M: cuál marcha lleva lo sabe solo el juego. */
    fun shift(up: Boolean) {
        val s = sequence
        if (s == null) selector = "M" else if (!s.step(up)) return
        manual(up)
    }
    /**
     * Lleva la caja a la marcha donde está la palanca en H. El juego cambia de una en una, así que
     * manda los cambios que falten; si por neutral son menos, o hay que entrar en reversa, pasa por N.
     */
    fun followGrid() {
        val s = sequence ?: return; val to = grid?.target ?: return
        if (to == s.at) return
        if (to == 0) { neutral(); return }
        if (s.at != 0 && (s.at > 0 != to > 0 || kotlin.math.abs(to) + 1 < kotlin.math.abs(to - s.at))) neutral()
        while (s.at != to) shift(to > s.at)
    }
    fun neutral() { sequence?.neutral(); selector = "N"; shifts.add(Btn.NEUTRAL) }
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
    fun setWipers(level: Int) { wipers = level; pulses.press(Page.WIPER_OFF + level) }
    /** Un toque a un botón del tablero que no se mantiene. */
    fun tap(c: Control) {
        when (c.button) {
            // Los de un paso también mueven el selector que va al lado.
            Btn.WIPERS -> wipers = (wipers + 1) % (Page.WIPER_LEVELS + 1)
            Page.WIPER_BACK -> wipers = maxOf(wipers - 1, 0)
            Btn.LIGHTS -> lights = (lights + 1) % 3
            in Page.LIGHTS_OFF..Page.LIGHTS_OFF + 2 -> lights = c.button - Page.LIGHTS_OFF
            in Page.CAMERAS -> camera = c.button
        }
        if (c.kind == Kind.SWITCH) toggle(c.button) else pulses.press(c.button)
    }
    /** Lo que se ve encendido: lo que quedó puesto, lo sostenido y el toque en marcha. */
    fun lit(b: Int) = b in stay() || b in held || pulses.has(b)
    /** Luces que se quedan, por lo último que se tocó. */
    private fun stay() = Mask(*on.toIntArray()).apply {
        if (signal != 0) add(signal)
        if (camera != 0) add(camera)
        if (lights != 0) add(Btn.LIGHTS)
        add(Page.WIPER_OFF + wipers); add(Page.LIGHTS_OFF + lights)
    }
    fun turnSignal(button: Int) { signal = if (signal == button) 0 else button; pulses.press(button) }
    fun setJake(level: Int) {
        val d = level - jake
        if (d != 0) pulses.press(if (d > 0) Btn.JAKE_UP else Btn.JAKE_DOWN, kotlin.math.abs(d))
        jake = level
    }

    /** Suelta todo lo que depende de un dedo. La marcha, el rango y los interruptores se conservan. */
    fun releaseAll() {
        gas = 0f; brake = 0f; clutch = 0f
        held.clear(); wheel.release(); shifter.release(); lever.release(); grid?.let { it.release(); followGrid() }
    }

    fun frame(ms: Int): ByteArray {
        wheel.tick(ms / 1000f)
        if (!shiftPulse.busy) shifts.removeFirstOrNull()?.let { shiftPulse.press(it) }
        return packet(pulses.tick(ms).add(shiftPulse.tick(ms)))
    }

    /** Último paquete antes de pausar. Un pulso a medias ya llegó a la PC: no se repite al volver. */
    fun lastFrame(): ByteArray { releaseAll(); return packet(pulses.finish().add(shiftPulse.finish())) }

    private fun packet(pressed: Mask): ByteArray {
        if (choice.box.isH && !sequential) pressed.words[0] = pressed.words[0] or shifter.buttons()
        held.forEach(pressed::add)
        return Packet.encode4(seq++, wheel.angle, gas, brake, clutch, pressed, stay(), choice.box.id, choice.modelNumber, sequential, 0, 0, page.ordinal, jake, gear)
    }
}
