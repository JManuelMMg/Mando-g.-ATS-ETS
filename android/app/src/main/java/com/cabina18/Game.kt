package com.cabina18

/** Lo que el juego dice que está encendido. Llega por la PC, desde el complemento de ATS (juego/complemento.cpp). */
class Game(private val known: Int, private val on: Int, private val level: Int) {
    /** true o false si el juego lo dice; null si no se sabe. */
    operator fun get(what: Int): Boolean? = if (known shr what and 1 == 0) null else on shr what and 1 == 1
    /** Nivel del retardador; null si no se sabe. */
    val retarder get() = if (get(RETARDER) == null) null else level

    companion object {
        /** El número de cada dato es el lugar en la tabla del complemento. */
        const val ELECTRIC = 0; const val ENGINE = 1; const val PARK = 2; const val ENGINE_BRAKE = 3; const val LEFT = 4; const val RIGHT = 5; const val HAZARD = 6
        const val PARKING_LIGHT = 7; const val LOW_BEAM = 8; const val HIGH_BEAM = 9; const val BEACON = 10; const val WIPERS = 11; const val DIFF_LOCK = 12
        const val LIFT_AXLE = 13; const val TRAILER_AXLE = 14; const val CRUISE = 15; const val RETARDER = 16; const val TRAILER = 17
        /** Interruptores de la app que son tal cual uno del juego. */
        val SWITCHES = mapOf(ELECTRIC to 110, ENGINE to Btn.ENGINE, PARK to Btn.PARK, ENGINE_BRAKE to 52, HAZARD to 18, HIGH_BEAM to Btn.HIGH, BEACON to Page.STROBE,
            DIFF_LOCK to 54, LIFT_AXLE to 55, TRAILER_AXLE to 56, CRUISE to Btn.CRUISE, TRAILER to 20)
        /** Va al final de la respuesta de la PC: "J", lo que se sabe u32, lo encendido u32 y el nivel. null si el juego no está. */
        fun read(b: ByteArray, from: Int, size: Int): Game? = if (size - from < 10 || b[from] != 'J'.code.toByte()) null else java.nio.ByteBuffer.wrap(b, from + 1, 9).let { Game(it.getInt(), it.getInt(), it.get().toInt() and 0xFF) }
    }
}
