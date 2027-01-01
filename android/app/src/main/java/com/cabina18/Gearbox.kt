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
    /** Marchas en orden para el modo secuencial. La automática no tiene: el juego no dice la suya. */
    val steps: Pair<List<String>, List<String>>? get() = when (this) {
        EATON10 -> (1..10).map { "$it" } to listOf("RL", "RH")
        EATON13 -> "L 1 2 3 4 5L 5H 6L 6H 7L 7H 8L 8H".split(" ") to listOf("RL", "RH")
        EATON18 -> listOf("LL", "LH") + (1..8).flatMap { listOf("${it}L", "${it}H") } to listOf("R1L", "R1H", "R2L", "R2H")
        else -> null
    }
    /** Casilla de la H (botón 1 a 6) y si es la mitad de rango alto, para una marcha de [steps]; null en neutral. */
    fun place(gear: String): Pair<Int, Boolean>? = when {
        gear == "N" -> null
        gear[0] == 'R' -> 1 to (if (this == EATON18) gear[1] == '2' else gear == "RH")
        gear[0] == 'L' -> 2 to false
        else -> gear.trimEnd('L', 'H').let { n -> val i = cells.indexOfFirst { it.first == n || it.second == n }; i + 2 to (cells[i].first == n) }
    }
    val models get() = when (this) { SEQUENTIAL -> Model.RAIDEN; OTHER -> Model.OTHERS; else -> emptyList() }
}

/**
 * Caja que sube y baja marcha por marcha. [reverse] va en el orden en que entran al bajar desde N.
 * [groups]: columnas de la placa o, en las Raiden, rangos de la H, con su título y cuántas marchas lleva cada uno.
 * El orden de las listas viaja a la PC (pc/cajas.go): los modelos nuevos van al final.
 */
class Model(val brand: String, val number: String, val forward: List<String>, val reverse: List<String>, val groups: List<Pair<String, Int>>) {
    val id get() = "$brand $number"
    /** Casillas de reversa en la H: dos solo si no hay rango que elija entre RL y RH. */
    private val backs = if (groups.size == 1) reverse.size else 1
    /** Casillas de la H de las Raiden, contando la reversa. */
    val slots = backs + groups.maxOf { it.second }
    /** Marcha de la casilla [slot] (desde 1) en [range]: positivo adelante, negativo reversa, 0 si no hay. */
    fun at(slot: Int, range: Int): Int {
        if (slot <= backs) return if (backs == 2) slot - 3 else if (range == 0) -1 else -reverse.size
        val i = slot - backs
        return if (i > groups[range].second) 0 else groups.take(range).sumOf { it.second } + i
    }
    /** Lo escrito en una casilla, de arriba abajo; "" donde un rango no tiene marcha. */
    fun labels(slot: Int): List<String> =
        if (slot <= backs && backs == 1) reverse.reversed()
        else groups.indices.reversed().map { at(slot, it).let { n -> if (n == 0) "" else if (n > 0) forward[n - 1] else reverse[-n - 1] } }

    companion object {
        private fun raiden(name: Int, reverses: Int, vararg ranges: Int) =
            Model("RAIDEN", "$name", (1..ranges.sum()).map { "L$it" }, if (reverses == 1) listOf("R") else listOf("RL", "RH"),
                when (ranges.size) { 1 -> listOf("MARCHAS"); 2 -> listOf("BAJAS", "ALTAS"); else -> listOf("BAJAS", "MEDIAS", "ALTAS") }.zip(ranges.toList()))
        private fun maxitorque(gears: Int, reverses: Int) =
            Model("MAXITORQUE", "$gears", (1..gears).map { "$it" }, if (reverses == 1) listOf("R") else (1..reverses).map { "R$it" },
                if (gears == 5) listOf("MARCHAS" to 5) else listOf("BAJAS" to gears / 2, "ALTAS" to gears / 2))
        private fun eaton(number: Int, forward: String, reverse: String, vararg groups: Pair<String, Int>) =
            Model("EATON", "$number", forward.split(" "), reverse.split(" "), groups.toList())

        // El mod llama "5 VEL." a una caja que trae 6 marchas.
        val RAIDEN = listOf(raiden(5, 1, 6), raiden(6, 2, 6), raiden(10, 1, 5, 5), raiden(12, 2, 6, 6), raiden(13, 1, 7, 6),
            raiden(15, 1, 5, 5, 5), raiden(18, 1, 6, 6, 6), raiden(21, 2, 7, 7, 7), raiden(22, 1, 8, 7, 7))
        val OTHERS = listOf(
            eaton(9, "L 1 2 3 4 5 6 7 8", "RL RH", "BAJAS" to 5, "ALTAS" to 4),
            eaton(11, "LL1 L LL2 1 2 3 4 5 6 7 8", "R1 R2 R3", "LENTAS" to 3, "BAJAS" to 4, "ALTAS" to 4),
            eaton(15, "DR1 DR2 DR3 1 DR4 2 DR5 3 4 5 6 7 8 9 10", "RDR RL RH", "BAJAS" to 5, "MEDIAS" to 5, "ALTAS" to 5),
            maxitorque(5, 1), maxitorque(6, 5), maxitorque(10, 5), maxitorque(12, 5))
        val DEFAULT = RAIDEN.first { it.number == "21" }
    }
}

/** La caja elegida; [model] solo en las secuenciales. */
class Choice(val box: Box, model: Model? = null) {
    /** Lugar del modelo en la lista de su caja, desde 1; 0 si la caja no tiene modelos. */
    val modelNumber get() = box.models.indexOf(model) + 1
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
class Sequence(private val forward: List<String>, private val reverse: List<String>) {
    /** 0 neutral, positivo adelante, negativo reversa. */
    var at = 0; private set
    val gear get() = if (at == 0) "N" else if (at > 0) forward[at - 1] else reverse[-at - 1]

    /** Un cambio; false si ya está en el tope. */
    fun step(up: Boolean): Boolean {
        val to = if (up) at + 1 else at - 1
        if (to > forward.size || -to > reverse.size) return false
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

/** Cajas puestas en modo SECUENCIAL; las demás van en PALANCA. */
object Modes {
    fun save(boxes: Set<Box>) = boxes.map { it.id }.sorted().joinToString(",")
    fun load(saved: String?): Set<Box> = saved.orEmpty().split(",").mapNotNull { s -> Box.entries.find { "${it.id}" == s } }.toSet()
}
