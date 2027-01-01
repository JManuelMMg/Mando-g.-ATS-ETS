package com.cabina18

/**
 * Las seis cajas. [id] viaja a la PC y se guarda: no cambiar los números.
 * [cells]: casillas de la H para los botones 2 a 6, con la marcha de rango alto y la de rango bajo.
 */
enum class Box(val id: Int, val title: String, val examples: String, val cells: List<Pair<String, String>> = emptyList()) {
    SEQUENTIAL(1, "SECUENCIAL", "Raiden, de 5 a 22 velocidades y 18 + RET"),
    AUTOMATIC(2, "AUTOMÁTICA", "Allison, DT12, I-Shift, mDRIVE, PACCAR TX-12, UltraShift, Opticruise"),
    EATON10(3, "EATON FULLER 10", "FRO-15210C, FRO-16210C", listOf("6" to "1", "7" to "2", "8" to "3", "9" to "4", "10" to "5")),
    EATON13(4, "EATON FULLER 13", "RTLO-16913A, RTLO-18913A, RTLO-20913A", listOf("L" to "L", "5" to "1", "6" to "2", "7" to "3", "8" to "4")),
    EATON18(5, "EATON FULLER 18", "RTLO-18918B, RTLO-20918B, RTLO-22918B", listOf("LO" to "LO", "5" to "1", "6" to "2", "7" to "3", "8" to "4")),
    OTHER(6, "OTRAS", "Eaton 8LL, 9, 11 y 15. Fuller RT 18. Mack y Maxitorque");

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
    val models get() = when (this) { SEQUENTIAL -> Model.RAIDEN; AUTOMATIC -> Model.AUTOMATICS; OTHER -> Model.OTHERS; else -> emptyList() }
}

/**
 * Un modelo de caja. [reverse] va de la más lenta a la más rápida, que es el orden en que entran al bajar desde N.
 * [groups]: filas o columnas de la placa o, en las que llevan palanca en H, sus rangos, con título y cuántas marchas tiene cada uno.
 * [retarders]: niveles de retardador que puede traer según la versión, primero la de fábrica; 0 es sin retardador.
 */
class Model(val brand: String, val number: String, val forward: List<String>, val reverse: List<String>, val groups: List<Pair<String, Int>>,
            val retarders: List<Int>, val note: String) {
    val id get() = "$brand $number"
    /** Nombre corto para el botón de la cabina. */
    val short get() = if (this in AUTOMATICS) number.substringBefore(" (").split(" ").last { w -> w.any { it.isDigit() } } else number
    /** En modo PALANCA se maneja con una H de varios rangos; las demás de subir y bajar enseñan todas sus marchas. */
    val lever get() = brand == "RAIDEN" || brand == "EATON" || brand == "FULLER"
    /** Las Raiden y las Eaton 9, 11 y 15 en H van como la Eaton 18: cada casilla lleva pares de marchas que divide el splitter, y el rango es LO o HI. */
    val splits = brand == "RAIDEN" || brand == "EATON" && number in listOf("9", "11", "15")
    /**
     * Pares de marchas (con el splitter en L y en H) de cada casilla, por rango; null si ahí no hay. Con tres pares no hace falta rango.
     * Las Raiden van mitad y mitad; en las Eaton, HI son sus ALTAS y quedan sobre las últimas casillas. La que sobra de un número impar va sola.
     */
    private val pairs: List<List<Pair<Int, Int>?>> = if (!splits) emptyList() else {
        val n = forward.size; val half = (n + 1) / 2; val raiden = brand == "RAIDEN"
        val low = if (!raiden) n - groups.last().second else if (half > 3) (half + 1) / 2 * 2 else n
        val odd = if (!raiden && low % 2 == 1) 1 else 0
        val lo = (if (odd == 1) listOf(1 to 1) else emptyList()) + (1 + odd..low step 2).map { it to minOf(it + 1, low) }
        val hi = (low + 1..n step 2).map { it to minOf(it + 1, n) }; val gap = List(lo.size - hi.size) { null }
        if (hi.isEmpty()) listOf(lo) else listOf(lo, if (raiden) hi + gap else gap + hi)
    }
    val ranges = if (splits) pairs.size else groups.size
    /** Casillas de reversa en la H: dos solo si no hay rango ni splitter que elija entre RL y RH. */
    private val backs = if (ranges == 1 && !splits) reverse.size else 1
    private val most = if (splits) pairs[0].size else groups.maxOf { it.second }
    /** Casillas de la H, contando la reversa. */
    val slots = backs + most
    /** Marcha de la casilla [slot] (desde 1) en [range], con el splitter en H si [high]: positivo adelante, negativo reversa, 0 si no hay. */
    fun at(slot: Int, range: Int, high: Boolean = false): Int {
        if (slot <= backs) {
            if (backs == 2) return slot - 3
            // Con tres reversas, LO da las dos lentas según el splitter y HI la rápida.
            val i = if (splits && reverse.size == 3) (if (range > 0) 2 else if (high) 1 else 0) else if (ranges == 1 && high) 1 else range
            return -(minOf(i, reverse.size - 1) + 1)
        }
        if (splits) return pairs[range].getOrNull(slot - backs - 1)?.let { if (high) it.second else it.first } ?: 0
        val count = groups[range].second
        // En la Eaton 8LL las altas quedan sobre 1 a 4: la 5 comparte casilla con la 1.
        val i = slot - backs - if (brand == "EATON" && range > 0) most - count else 0
        return if (i !in 1..count) 0 else groups.take(range).sumOf { it.second } + i
    }
    /** Lo escrito en una casilla, de arriba abajo; "" donde un rango no tiene marcha. */
    fun labels(slot: Int, high: Boolean = false): List<String> =
        if (slot <= backs && backs == 1 && ranges > 1 && !(splits && reverse.size == 3)) reverse.reversed()
        else (0 until ranges).reversed().map { at(slot, it, high).let { n -> if (n == 0) "" else if (n > 0) forward[n - 1] else reverse[-n - 1] } }

    companion object {
        /**
         * Todas las cajas con modelo: marca|nombre|marchas, con "/" entre grupos|reversas|niveles de retardador|nota.
         * El orden viaja a la PC (pc/modelos.go lleva la misma tabla): los modelos nuevos van al final de su lista.
         * El mod llama "5 VEL." a una Raiden que trae 6 marchas, y "18 VEL. + RET." a una que trae 20.
         */
        private const val TABLE = """
# SECUENCIAL
RAIDEN|5|L1-6|R|0|
RAIDEN|6|L1-6|RL RH|0,5|La versión + RET lleva retardador.
RAIDEN|10|L1-5 / L6-10|R|0|
RAIDEN|12|L1-6 / L7-12|RL RH|0,5|La versión + RET lleva retardador.
RAIDEN|13|L1-7 / L8-13|R|0,5|La versión + RET lleva retardador.
RAIDEN|15|L1-5 / L6-10 / L11-15|R|0|
RAIDEN|18|L1-6 / L7-12 / L13-18|R|0|
RAIDEN|21|L1-7 / L8-14 / L15-21|RL RH|5,0|La versión + RET lleva retardador.
RAIDEN|22|L1-8 / L9-15 / L16-22|R|0|
RAIDEN|18 + RET|L1-7 / L8-14 / L15-20|R|5|
# AUTOMÁTICA
ALLISON|HT 740|1-4|R|0|
ALLISON|HT 750|1-5|R|0|
ALLISON|4000 / 4500|1-6|R|3,6|4500 R y 4500 RDS R: 3 niveles. Otras 4500 RDS y HS: 6.
ALLISON|4700 RDS|1-7|R1-2|3,6|4700 RDS R: 3 niveles. La otra versión: 6.
ALLISON|8|F1-6 / F7-8|R1-3|10|
ALLISON|TC10|1-6 / 7-10|R1-2|0|
ALLISON|12|F1-6 / F7-12|R1-2|10|
ALLISON|15|L1-6 / L7-12 / L13-15|R1-2|2|
ALLISON|16|L1-8 / L9-16|R1-2|2|
CATERPILLAR|CX31|1-6|R|3|
EATON|ULTRASHIFT 10|1-6 / 7-10|R1-2|0,3|La versión R lleva retardador.
EATON|ENDURANT 11|1-6 / 7-11|R1-2|0,3|La versión R lleva retardador.
EATON|ENDURANT 12|1-6 / 7-12|R1-2|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT VMS 11|1-6 / 7-11|R1-3|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT MHP 13|1-6 / 7-12 / 13|R1-3|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT LSE 16|1-8 / 9-16|R1-2|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT 18|1-6 / 7-12 / 13-18|R1-4|0,3|La versión R lleva retardador.
EATON|ENDURANT XD 18|1-6 / 7-12 / 13-18|R1-3|0,3|La versión R lleva retardador.
EATON|ENDURANT XD PRO 18|1-6 / 7-12 / 13-18|R1-6|0,3|La versión R lleva retardador.
PACCAR|TX-12|1-6 / 7-12|R1-2|0|
DETROIT|DT12|1-6 / 7-12|R1-4|0|
MACK|mDRIVE 12|1-6 / 7-12|R1-2|0|
MACK|mDRIVE HD 13|1-6 / 7-12 / 13|R1-4|0|
MACK|mDRIVE HD 14|C1-2 1-5 / 6-12|RC R1-3|0|
VOLVO|I-SHIFT 12|1-6 / 7-12|R1-4|0,4|La versión R lleva retardador.
VOLVO|I-SHIFT 13|C 1-5 / 6-11 / 12|R1-4|0|
VOLVO|I-SHIFT 14|C1-2 1-5 / 6-12|R1-4|0,4|La versión R lleva retardador.
VOLVO|I-SHIFT 12 (2 REV.)|1-6 / 7-12|R1-2|2|
SCANIA|GA867|1-6|R|0,3|La versión R lleva retardador.
SCANIA|OPTICRUISE 12|1-6 / 7-12|R1-2|0,5|La versión R lleva retardador.
SCANIA|OPTICRUISE 14|1-7 / 8-14|R1-2|0,5|La versión R lleva retardador.
RAIDEN|DYNAMICPERFORM 12|1L 1H 2L 2H 3L 3H / 4L 4H 5L 5H 6L 6H|RLL RL RH RHH|0,3|2611 y 3021: con retardador. 2610 y 3020: sin él.
RAIDEN|DYNAMICPERFORM 16|1L 1H 2L 2H 3L 3H 4L 4H / 5L 5H 6L 6H 7L 7H 8L 8H|RLL RL RH RHH|0,3|3041: con retardador. 3040: sin él.
RAIDEN|FO-VXP 18|L 1L 1H 2L 2H 3L / 3H 4L 4H 5L 5H 6L / 6H 7L 7H 8L 9L 9H|RLL RL RH RHH|0|
# OTRAS
EATON|9|L 1-4 / 5-8|RL RH|0,3|La versión R lleva retardador.
EATON|11|LL1 L LL2 / 1-4 / 5-8|R1-3|0,3|La versión R lleva retardador.
EATON|15|DR1 DR2 DR3 1 DR4 / 2 DR5 3 4 5 / 6-10|RDR RL RH|0,3|La versión R lleva retardador.
MAXITORQUE|5|1-5|R|0|
MAXITORQUE|6|1-3 / 4-6|R1-5|0|
MAXITORQUE|10|1-5 / 6-10|R1-5|0|
MAXITORQUE|12|1-6 / 7-12|R1-5|0|
EATON|8LL|LL L / 1-4 / 5-8|R1-3|0,3|La versión R lleva retardador.
FULLER|RT 18|L1-6 / L7-12 / L13-18|R1-2|3|
MACK|T-306|1-3 / 4-6|R|0|
MACK|T-309|L 1-4 / 5-8|RL RH|0|
MACK|T-310|1-5 / 6-10|RL RH|0|
MACK|T-313|L 1-4 / 5L 5H 6L 6H / 7L 7H 8L 8H|RL RH|0|
MACK|T-318|LL LH 1L 1H 2L 2H / 3L 3H 4L 4H 5L 5H / 6L 6H 7L 7H 8L 8H|RLL RLH RHH|0|
"""
        /** "C 1-3" es C, 1, 2 y 3. */
        private fun gears(s: String) = s.trim().split(" ").flatMap { w ->
            val (name, from, to) = Regex("([A-Z]*)(\\d+)-(\\d+)").matchEntire(w)?.destructured ?: return@flatMap listOf(w)
            (from.toInt()..to.toInt()).map { "$name$it" }
        }
        private fun titles(sizes: List<Int>) = when {
            sizes.size == 1 -> listOf("MARCHAS")
            sizes.size == 2 -> listOf("BAJAS", "ALTAS")
            sizes[0] < sizes[1] -> listOf("LENTAS", "BAJAS", "ALTAS")
            else -> listOf("BAJAS", "MEDIAS", "ALTAS")
        }
        private val lists = TABLE.split("\n# ").drop(1).map { part ->
            part.trim().lines().drop(1).map { line ->
                val (brand, number, forward, reverse, retarders, note) = line.split("|")
                val rows = forward.split("/").map(::gears)
                Model(brand, number, rows.flatten(), gears(reverse), titles(rows.map { it.size }).zip(rows.map { it.size }), retarders.split(",").map { it.toInt() }, note)
            }
        }
        private operator fun <T> List<T>.component6() = this[5]
        val RAIDEN = lists[0]
        val AUTOMATICS = lists[1]
        val OTHERS = lists[2]
        val DEFAULT = RAIDEN.first { it.number == "21" }
    }
}

/** La caja elegida; [model] en las secuenciales y, si se dijo cuál es, en la automática. */
class Choice(val box: Box, model: Model? = null) {
    /** Lugar del modelo en la lista de su caja, desde 1; 0 si no lleva. */
    val modelNumber get() = box.models.indexOf(model) + 1
    val model = if (box.isSequence) model ?: if (box == Box.SEQUENTIAL) Model.DEFAULT else box.models[0] else model?.takeIf { box == Box.AUTOMATIC }

    val title get() = model?.id ?: box.title
    /** Niveles de retardador que puede traer, según la versión; 0 es sin él. El primero es el de fábrica. */
    val retarders get() = model?.retarders ?: when (box) { Box.EATON10 -> listOf(0, 3); Box.EATON13, Box.EATON18 -> listOf(0, 3, 4); else -> listOf(0) }
    /** Cómo saber cuál versión es. */
    val note get() = model?.note ?: if (box == Box.EATON10) "La versión R lleva retardador." else "Las versiones R llevan 3 niveles; la Super ${box.title.takeLast(2)}R, 4."

    fun save() = if (model == null) "${box.id}" else "${box.id}:${model.id}"
    override fun equals(other: Any?) = other is Choice && other.save() == save()
    override fun hashCode() = save().hashCode()

    companion object {
        val FACTORY = Choice(Box.EATON18)
        /** Lo guardado; si falta o no se entiende, la caja de fábrica. */
        fun load(saved: String?): Choice {
            val part = saved.orEmpty().split(":", limit = 2)
            val box = Box.entries.find { "${it.id}" == part[0] } ?: return FACTORY
            if (!box.isSequence) return Choice(box, box.models.find { it.id == part.getOrNull(1) })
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

/** Niveles de retardador elegidos para cada caja que pregunta. */
object Versions {
    fun save(levels: Map<String, Int>) = levels.entries.joinToString(";") { "${it.key}=${it.value}" }
    fun load(saved: String?) = saved.orEmpty().split(";").mapNotNull { s -> s.substringAfterLast("=", "").toIntOrNull()?.let { s.substringBeforeLast("=") to it } }.toMap()
}

/** Cajas puestas en modo SECUENCIAL; las demás van en PALANCA. */
object Modes {
    fun save(boxes: Set<Box>) = boxes.map { it.id }.sorted().joinToString(",")
    fun load(saved: String?): Set<Box> = saved.orEmpty().split(",").mapNotNull { s -> Box.entries.find { "${it.id}" == s } }.toSet()
}
