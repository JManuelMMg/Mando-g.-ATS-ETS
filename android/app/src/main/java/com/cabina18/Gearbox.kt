package com.cabina18

/**
 * Las seis cajas. [id] viaja a la PC y se guarda: no cambiar los números.
 * [cells]: casillas de la H para los botones 2 a 6, con la marcha de rango alto y la de rango bajo.
 */
enum class Box(val id: Int, val title: String, val examples: String, val cells: List<Pair<String, String>> = emptyList()) {
    SEQUENTIAL(1, "SECUENCIAL", "Raiden, de 5 a 22 velocidades"),
    AUTOMATIC(2, "AUTOMÁTICA", "Allison, DT12, I-Shift, mDRIVE, PACCAR TX-12, UltraShift, Opticruise"),
    EATON10(3, "EATON FULLER 10", "FRO-15210C, FRO-16210C", listOf("6" to "1", "7" to "2", "8" to "3", "9" to "4", "10" to "5")),
    EATON13(4, "EATON FULLER 13", "RTLO-16913A, RTLO-18913A, RTLO-20913A", listOf("L" to "L", "5" to "1", "6" to "2", "7" to "3", "8" to "4")),
    EATON18(5, "EATON FULLER 18", "RTLO-18918B, RTLO-20918B, RTLO-22918B", listOf("LO" to "LO", "5" to "1", "6" to "2", "7" to "3", "8" to "4")),
    OTHER(6, "OTRAS", "Eaton 9, 11 y 15. Maxitorque 5, 6, 10 y 12");

    val isH get() = cells.isNotEmpty()
    val isSequence get() = this == SEQUENTIAL || this == OTHER
    val models get() = when (this) { SEQUENTIAL -> Model.RAIDEN; OTHER -> Model.OTHERS; else -> emptyList() }
}

/** Caja que sube y baja marcha por marcha. [reverse] va en el orden en que entran al bajar desde N. */
class Model(val brand: String, val number: String, val forward: List<String>, val reverse: List<String>) {
    val id get() = "$brand $number"

    companion object {
        private fun raiden(name: Int, gears: Int, reverses: Int) =
            Model("RAIDEN", "$name", (1..gears).map { "L$it" }, if (reverses == 1) listOf("R") else listOf("RL", "RH"))
        private fun maxitorque(gears: Int, reverses: Int) =
            Model("MAXITORQUE", "$gears", (1..gears).map { "$it" }, if (reverses == 1) listOf("R") else (1..reverses).map { "R$it" })
        private fun eaton(number: Int, forward: String, reverse: String) = Model("EATON", "$number", forward.split(" "), reverse.split(" "))

        // El mod llama "5 VEL." a una caja que trae 6 marchas.
        val RAIDEN = listOf(raiden(5, 6, 1), raiden(6, 6, 2), raiden(10, 10, 1), raiden(12, 12, 2), raiden(13, 13, 1),
            raiden(15, 15, 1), raiden(18, 18, 1), raiden(21, 21, 2), raiden(22, 22, 1))
        val OTHERS = listOf(
            eaton(9, "L 1 2 3 4 5 6 7 8", "RL RH"),
            eaton(11, "LL1 L LL2 1 2 3 4 5 6 7 8", "R1 R2 R3"),
            eaton(15, "DR1 DR2 DR3 1 DR4 2 DR5 3 4 5 6 7 8 9 10", "RDR RL RH"),
            maxitorque(5, 1), maxitorque(6, 5), maxitorque(10, 5), maxitorque(12, 5))
        val DEFAULT = RAIDEN.first { it.number == "21" }
    }
}

/** La caja elegida; [model] solo en las secuenciales. */
class Choice(val box: Box, model: Model? = null) {
    val model = if (box.isSequence) model ?: if (box == Box.SEQUENTIAL) Model.DEFAULT else box.models[0] else null

    fun save() = if (model == null) "${box.id}" else "${box.id}:${model.id}"
    override fun equals(other: Any?) = other is Choice && other.save() == save()
    override fun hashCode() = save().hashCode()

    companion object {
        val FACTORY = Choice(Box.EATON18)
        /** Lo guardado; si falta o no se entiende, la caja de fábrica. */
        fun load(saved: String?): Choice {
            val part = saved.orEmpty().split(":", limit = 2)
            val box = Box.entries.find { "${it.id}" == part[0] } ?: return FACTORY
            if (!box.isSequence) return Choice(box)
            return Choice(box, box.models.find { it.id == part.getOrNull(1) } ?: return FACTORY)
        }
    }
}

/** Marcha de una caja secuencial. Es un cálculo propio: el juego no avisa en cuál está. */
class Sequence(private val model: Model) {
    /** 0 neutral, positivo adelante, negativo reversa. */
    private var at = 0
    val gear get() = if (at == 0) "N" else if (at > 0) model.forward[at - 1] else model.reverse[-at - 1]

    /** Un cambio; false si ya está en el tope. */
    fun step(up: Boolean): Boolean {
        val to = if (up) at + 1 else at - 1
        if (to > model.forward.size || -to > model.reverse.size) return false
        at = to
        return true
    }
    fun neutral() { at = 0 }
}

/** Palanca que vuelve al centro: un empujón es un solo cambio hasta que regresa. */
class PushLever {
    /** De -1 (arriba) a 1 (abajo). */
    var y = 0f; private set
    private var fired = 0

    /** Devuelve 1 al subir, -1 al bajar y 0 si no toca cambiar. */
    fun move(to: Float): Int {
        y = to.coerceIn(-1f, 1f)
        val side = if (y <= -.5f) 1 else if (y >= .5f) -1 else 0
        if (side != 0 && side != fired) { fired = side; return side }
        if (kotlin.math.abs(y) < .25f) fired = 0
        return 0
    }
    fun release() { y = 0f; fired = 0 }
}
