package com.cabina18

/** Estado de toda la cabina, sin nada de Android: lo que se pinta y lo que se envía. */
class Cab(choice: Choice = Choice.FACTORY, modes: Set<Box> = emptySet(), versions: Map<String, Int> = emptyMap(), turn: Int = Wheel.TURNS[1], fast: Boolean = false) {
    var choice = choice; private set
    private val sequentialBoxes = modes.toMutableSet()
    /** Cajas que van en modo SECUENCIAL, para guardarlas. */
    val modes: Set<Box> get() = sequentialBoxes
    private val levels = versions.toMutableMap()
    /** Niveles de retardador de cada caja, para guardarlos. */
    val versions: Map<String, Int> get() = levels
    /** La caja actual está en modo SECUENCIAL. */
    val sequential get() = choice.box in sequentialBoxes
    /** Se maneja subiendo y bajando: las cajas 1 y 6 siempre, las demás en SECUENCIAL. */
    val stepped get() = (sequential || choice.box.isSequence) && grid == null
    var shifter = Shifter(choice.box); private set
    private var sequence = newSequence()
    /** Palanca en H de varios rangos, de las Raiden y las Eaton de Otras, en modo PALANCA; null en las demás. */
    var grid = newGrid(); private set
    private var selector = "N"
    /** Botones que tiene vJoy; 0 mientras no se sabe. */
    var buttons = 0
    /** Nivel del retardador. Es un cálculo propio, como la marcha. */
    var retarder = 0; private set
    /** Cuántos niveles tiene el de esta caja; 0 si no lleva. */
    val maxRetarder get() = levels(choice)
    private val retarderLine = InLine()
    private val lightLine = InLine()
    val lever = PushLever()
    val wheel = Wheel(turn, fast)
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
    /** Lo último que se tocó en la app o, si el juego lo dice, como está de verdad. Limpiaparabrisas de 0 a 4, luces 0 apagadas, 1 posición y 2 bajas, y cámara. */
    var wipers = 0; private set
    /** El juego solo dice si el limpiaparabrisas anda, no en qué nivel: false si anda y la app no lo puso. */
    var wipersKnown = true; private set
    /** Lo que dice el juego; null si no está abierto o le falta el complemento. Entonces la app sigue con lo que se tocó. */
    var game: Game? = null
    /** Milisegundos que faltan para hacerle caso al juego en cada control recién tocado: su respuesta tarda en llegar. */
    private val fresh = HashMap<Int, Int>()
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

    private fun newGrid() = if (choice.box.isSequence && choice.model!!.lever && !sequential) RangeShifter(choice.model!!) else null
    private fun newSequence() = (choice.model?.takeIf { choice.box.isSequence }?.let { it.forward to it.reverse } ?: if (sequential) choice.box.steps else null)?.let { Sequence(it.first, it.second) }

    /** Por qué no se puede cambiar de caja o de modo ahora, o null si se puede. */
    fun blocked(what: String = "caja"): String? = when {
        gas > 0 -> "Suelta el gas para cambiar de $what"
        gear != "N" || choice.box.isH && shifter.row >= 0 -> "Pon neutral para cambiar de $what"
        else -> null
    }

    /** Cambia de caja y deja todo suelto y en neutral. Devuelve el motivo si no se puede. */
    fun choose(new: Choice, retarder: Int = levels(new)): String? {
        blocked()?.let { return it }
        if (new.retarders.size > 1) levels[new.save()] = retarder
        val was = this.retarder
        choice = new; this.retarder = 0; reset()
        retarderLine.clear()
        // El camión se queda sin retardador puesto: directo al 0 o, si vJoy no tiene ese botón, bajando.
        fresh[RETARDER_0] = SETTLE
        if (was > 0) { if (buttons in 1 until RETARDER_0) retarderLine.add(Btn.RET_DOWN, was) else retarderLine.add(RETARDER_0) }
        return null
    }
    fun levels(c: Choice) = levels[c.save()]?.takeIf { it in c.retarders } ?: c.retarders[0]

    /**
     * Pone un nivel. Del 0 al 5 hay un botón para cada uno; los de más arriba se alcanzan subiendo desde el 5.
     * Van de a uno y en orden, para que el juego no los mezcle.
     */
    fun setRetarder(level: Int) {
        val to = level.coerceIn(0, maxRetarder)
        if (to <= DIRECT) { retarderLine.drop(); retarderLine.add(RETARDER_0 + to) }
        else {
            if (retarder < DIRECT) { retarderLine.drop(); retarderLine.add(RETARDER_0 + DIRECT); retarder = DIRECT }
            retarderLine.add(if (to > retarder) Btn.RET_UP else Btn.RET_DOWN, kotlin.math.abs(to - retarder))
        }
        retarder = to; fresh[RETARDER_0] = SETTLE
    }
    /** Un nivel más o uno menos; en los topes no manda nada. */
    fun stepRetarder(up: Boolean) {
        val to = retarder + if (up) 1 else -1
        if (to !in 0..maxRetarder) return
        retarderLine.add(if (up) Btn.RET_UP else Btn.RET_DOWN); retarder = to; fresh[RETARDER_0] = SETTLE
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

    fun toggle(button: Int) { if (!on.remove(button)) on.add(button); pulses.press(button); fresh[button] = SETTLE }
    fun setWipers(level: Int) { wipers = level; wipersKnown = true; fresh[Btn.WIPERS] = SETTLE; pulses.press(Page.WIPER_OFF + level) }
    /** Posición de la perilla de luces: 0 apagadas, 1 posición, 2 bajas y 3 altas. */
    val beam get() = if (lights == 2 && Btn.HIGH in on) 3 else lights
    /** Gira la perilla. Altas es un interruptor aparte en el juego: se prende sobre las bajas y se apaga al salir. */
    fun setBeam(to: Int) {
        fresh[Btn.LIGHTS] = SETTLE
        if (to < 3 && on.remove(Btn.HIGH)) lightLine.add(Btn.HIGH)
        if (to < 3 || lights != 2) lightLine.add(Page.LIGHTS_OFF + minOf(to, 2))
        lights = minOf(to, 2)
        if (to == 3 && on.add(Btn.HIGH)) lightLine.add(Btn.HIGH)
    }
    /** Un toque en el centro de la perilla: el botón 16 avanza apagadas, posición y bajas; si estaban las altas, antes las quita. */
    fun nextLight() {
        fresh[Btn.LIGHTS] = SETTLE
        if (beam == 3 && on.remove(Btn.HIGH)) lightLine.add(Btn.HIGH)
        lightLine.add(Btn.LIGHTS); lights = (lights + 1) % 3
    }
    /** Cambia el giro o el regreso del volante. Devuelve el motivo si no se puede. */
    fun setWheel(turn: Int = wheel.turn, fast: Boolean = wheel.fast) = if (wheel.set(turn, fast)) null else "Suelta el volante y espera a que se centre"
    /** Un toque a un botón del tablero que no se mantiene. */
    fun tap(c: Control) {
        when (c.button) {
            // Los de un paso también mueven el selector que va al lado.
            Btn.WIPERS, Page.WIPER_BACK -> {
                if (wipersKnown) wipers = if (c.button == Btn.WIPERS) (wipers + 1) % (Page.WIPER_LEVELS + 1) else maxOf(wipers - 1, 0)
                fresh[Btn.WIPERS] = SETTLE
            }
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
        if (retarder > 0) add(Btn.RET_UP)
        // La PC no sabría en qué están el rango y el splitter de esta H: solo viaja como luz, no aprieta nada.
        grid?.let { if (it.range > 0) add(Btn.RANGE); if (it.high) add(Btn.SPLIT) }
        if (wipersKnown) add(Page.WIPER_OFF + wipers)
        add(Page.LIGHTS_OFF + lights)
    }
    fun turnSignal(button: Int) { signal = if (signal == button) 0 else button; pulses.press(button); fresh[Btn.LEFT] = SETTLE }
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
        val pressed = pulses.tick(ms).add(shiftPulse.tick(ms)).add(retarderLine.tick(ms)).add(lightLine.tick(ms))
        follow(ms)
        return packet(pressed)
    }

    /** Pone la app como está el juego. Lo recién tocado espera: mientras salen los toques y [SETTLE] más. */
    private fun follow(ms: Int) {
        for (b in fresh.keys.toList()) if (!pulses.has(b)) fresh[b] = fresh[b]!! - ms
        if (lightLine.busy) fresh[Btn.LIGHTS] = SETTLE
        if (retarderLine.busy) fresh[RETARDER_0] = SETTLE
        fresh.values.removeAll { it <= 0 }
        val g = game ?: return
        for ((what, b) in Game.SWITCHES) {
            val now = g[what] ?: continue
            if (b !in fresh && (b != Btn.HIGH || Btn.LIGHTS !in fresh)) if (now) on.add(b) else on.remove(b)
        }
        val low = g[Game.LOW_BEAM]; val parking = g[Game.PARKING_LIGHT]
        if (low != null && parking != null && Btn.LIGHTS !in fresh) lights = if (low) 2 else if (parking) 1 else 0
        val left = g[Game.LEFT]; val right = g[Game.RIGHT]
        // Las dos a la vez son las de emergencia, que tienen su botón.
        if (left != null && right != null && Btn.LEFT !in fresh) signal = if (left == right) 0 else if (left) Btn.LEFT else Btn.RIGHT
        g[Game.WIPERS]?.let { if (Btn.WIPERS !in fresh) { if (!it) { wipers = 0; wipersKnown = true } else if (wipers == 0) { wipers = 1; wipersKnown = false } } }
        g.retarder?.let { if (RETARDER_0 !in fresh) retarder = minOf(it, maxRetarder) }
    }

    /** Último paquete antes de pausar. Un pulso a medias ya llegó a la PC: no se repite al volver. */
    fun lastFrame(): ByteArray { releaseAll(); return packet(pulses.finish().add(shiftPulse.finish()).add(retarderLine.finish()).add(lightLine.finish())) }

    private fun packet(pressed: Mask): ByteArray {
        if (choice.box.isH && !sequential) pressed.words[0] = pressed.words[0] or shifter.buttons()
        held.forEach(pressed::add)
        return Packet.encode5(Packet.encode4(seq++, wheel.angle, gas, brake, clutch, pressed, stay(), choice.box.id, choice.modelNumber, sequential, retarder, maxRetarder, page.ordinal, jake, gear, wheel.lock), wheel.turn, wheel.fast)
    }

    companion object {
        /** Botones 45 a 50: niveles 0 a 5. */
        const val RETARDER_0 = 45; const val DIRECT = 5
        /** Lo que tarda el juego en contestar un toque, con margen para la red. */
        const val SETTLE = 900
    }
}
