package com.cabina18

import com.cabina18.Kind.*

/** Cómo se toca: pulso corto, pulso que deja la luz encendida o apagada, o pisado mientras el dedo está encima. */
enum class Kind { TAP, SWITCH, HOLD }

/** Un botón del tablero. Con "\n" el nombre va en dos líneas. */
class Control(val button: Int, val label: String, val icon: Int, val kind: Kind)

/**
 * Páginas del tablero, por filas. Cada función está en una sola. Los números de botón son fijos: el jugador ya los asignó en ATS.
 * La PC repite esta lista en pc/paginas.go y una prueba comprueba que sean iguales.
 */
enum class Page(val title: String, vararg val rows: List<Control>) {
    MAIN("PRINCIPAL",
        listOf(Control(20, "ENGANCHE", R.drawable.ic_eng, HOLD), Control(119, "ASISTENTE\nDE ENGANCHE", R.drawable.ic_enganche, TAP), Control(23, "ACTIVAR", R.drawable.ic_act, HOLD)),
        listOf(Control(21, "CÁMARA", R.drawable.ic_cam, HOLD), Control(22, "MAPA", R.drawable.ic_mapa, HOLD), Control(10, "CORNETA", R.drawable.ic_aire, HOLD)),
        listOf(Control(110, "SISTEMA\nELÉCTRICO", R.drawable.ic_electrico, SWITCH), Control(113, "MODO DE\nPOTENCIA", R.drawable.ic_potencia, TAP), Control(121, "HABLAR\n(MULTIJUGADOR)", R.drawable.ic_hablar, HOLD))),
    LIGHTS("LUCES Y CLIMA", // y los estrobos, el limpiaparabrisas y la perilla de luces
        listOf(Control(41, "CAMBIO\nDE LUCES", R.drawable.ic_destello, HOLD)),
        listOf(Control(18, "EMERGENCIA", R.drawable.ic_emer, SWITCH)),
        listOf(Control(40, "LUZ INTERIOR", R.drawable.ic_interior, SWITCH))),
    BRAKES("FRENOS Y EJES", // y los niveles del retardador y del freno de motor
        listOf(Control(51, "FRENO MOTOR\nMANTENER", R.drawable.ic_motor, HOLD), Control(52, "FRENO MOTOR\nSÍ / NO", R.drawable.ic_retardo, SWITCH), Control(105, "FRENO MOTOR\nAUTOMÁTICO", R.drawable.ic_motor_auto, SWITCH),
            Control(106, "RETARDADOR\nAUTOMÁTICO", R.drawable.ic_retardo_auto, SWITCH), Control(53, "FRENO DEL\nREMOLQUE", R.drawable.ic_remolque, HOLD), Control(54, "BLOQUEO\nDIFERENCIAL", R.drawable.ic_diferencial, SWITCH)),
        listOf(Control(55, "EJE DEL\nCAMIÓN", R.drawable.ic_eje_camion, SWITCH), Control(56, "EJE DEL\nREMOLQUE", R.drawable.ic_eje_remolque, SWITCH), Control(107, "MOVER EJES\nSÍ / NO", R.drawable.ic_ejes_mover, SWITCH),
            Control(108, "EJES\nADELANTE", R.drawable.ic_ejes_adelante, HOLD), Control(109, "EJES\nATRÁS", R.drawable.ic_ejes_atras, HOLD), Control(63, "SUSPENSIÓN\nNORMAL", R.drawable.ic_normal, TAP)),
        listOf(Control(57, "REMOLQUE\nSUBIR", R.drawable.ic_remolque_subir, HOLD), Control(58, "REMOLQUE\nBAJAR", R.drawable.ic_remolque_bajar, HOLD), Control(59, "DELANTERA\nSUBIR", R.drawable.ic_delantera_subir, HOLD),
            Control(60, "DELANTERA\nBAJAR", R.drawable.ic_delantera_bajar, HOLD), Control(61, "TRASERA\nSUBIR", R.drawable.ic_trasera_subir, HOLD), Control(62, "TRASERA\nBAJAR", R.drawable.ic_trasera_bajar, HOLD))),
    CAB("CABINA",
        listOf(Control(64, "VENTANA IZQ.\nABRIR", R.drawable.ic_ventana_abrir, HOLD), Control(65, "VENTANA IZQ.\nCERRAR", R.drawable.ic_ventana_cerrar, HOLD), Control(66, "VENTANA DER.\nABRIR", R.drawable.ic_ventana_abrir, HOLD),
            Control(67, "VENTANA DER.\nCERRAR", R.drawable.ic_ventana_cerrar, HOLD), Control(78, "ASIENTO\nY ESPEJOS", R.drawable.ic_asiento, TAP)),
        listOf(Control(68, "CORTINA IZQ.\nSUBIR", R.drawable.ic_cortina_subir, HOLD), Control(69, "CORTINA IZQ.\nBAJAR", R.drawable.ic_cortina_bajar, HOLD), Control(70, "CORTINA DER.\nSUBIR", R.drawable.ic_cortina_subir, HOLD),
            Control(71, "CORTINA DER.\nBAJAR", R.drawable.ic_cortina_bajar, HOLD), Control(72, "ASISTENTE\nDE CARRIL", R.drawable.ic_carril, SWITCH)),
        listOf(Control(74, "PANTALLA\nDEL TABLERO", R.drawable.ic_pantalla, TAP), Control(75, "PANTALLA\nMULTIMEDIA", R.drawable.ic_multimedia, TAP), Control(76, "ZOOM\nDEL MAPA", R.drawable.ic_mapa_zoom, TAP),
            Control(77, "REINICIAR\nVIAJE", R.drawable.ic_viaje, TAP), Control(112, "MODO DE\nCARRIL", R.drawable.ic_carril_modo, TAP))),
    VIEWS("CÁMARAS Y RADIO",
        listOf(Control(84, "CÁMARA 1", R.drawable.ic_cam1, TAP), Control(85, "CÁMARA 2", R.drawable.ic_cam2, TAP), Control(86, "CÁMARA 3", R.drawable.ic_cam3, TAP),
            Control(87, "CÁMARA 4", R.drawable.ic_cam4, TAP), Control(88, "CÁMARA 5", R.drawable.ic_cam5, TAP), Control(89, "CÁMARA 6", R.drawable.ic_cam6, TAP),
            Control(90, "CÁMARA 7", R.drawable.ic_cam7, TAP), Control(91, "CÁMARA 8", R.drawable.ic_cam8, TAP)),
        listOf(Control(115, "MIRAR A LA\nIZQUIERDA", R.drawable.ic_mirar_izq, HOLD), Control(116, "MIRAR A LA\nDERECHA", R.drawable.ic_mirar_der, HOLD), Control(117, "CENTRAR\nCÁMARA", R.drawable.ic_cam_centrar, TAP),
            Control(92, "ACERCAR\nVISTA", R.drawable.ic_acercar, HOLD), Control(93, "ESPEJOS\nEN PANTALLA", R.drawable.ic_espejos, SWITCH), Control(114, "CÁMARAS DE\nESTACIONAR", R.drawable.ic_cam_parking, TAP)),
        listOf(Control(79, "RADIO", R.drawable.ic_radio, SWITCH), Control(81, "ANTERIOR", R.drawable.ic_anterior, TAP), Control(80, "SIGUIENTE", R.drawable.ic_siguiente, TAP),
            Control(83, "VOLUMEN −", R.drawable.ic_vol_menos, TAP), Control(82, "VOLUMEN +", R.drawable.ic_vol_mas, TAP), Control(118, "RADIO\nFAVORITA", R.drawable.ic_radio_fav, TAP))),
    GAME("JUEGO", // y los ajustes del volante
        listOf(Control(95, "GPS:\nCAMBIAR DATO", R.drawable.ic_gps, TAP), Control(96, "GPS:\nZOOM", R.drawable.ic_gps_zoom, TAP), Control(97, "GPS:\nOPCIONES", R.drawable.ic_gps_opciones, TAP),
            Control(101, "MOSTRAR\nINDICADORES", R.drawable.ic_indicadores, SWITCH), Control(99, "ADMINISTRAR\nGARAJE", R.drawable.ic_garaje, TAP), Control(120, "MODO\nFOTO", R.drawable.ic_foto, TAP),
            Control(122, "CHAT\nRÁPIDO", R.drawable.ic_chat, TAP)),
        listOf(Control(94, "MENÚ", R.drawable.ic_menu, TAP), Control(103, "PAUSA", R.drawable.ic_pausa, TAP), Control(98, "SERVICIOS", R.drawable.ic_servicios, TAP)),
        listOf(Control(102, "GUARDADO\nRÁPIDO", R.drawable.ic_guardar, TAP), Control(104, "CAPTURA\nDE PANTALLA", R.drawable.ic_captura, TAP), Control(100, "ESTACIONADO\nRÁPIDO", R.drawable.ic_parking, TAP)));

    /** Dónde va el botón [i] de la fila [row]: izquierda, arriba, ancho y alto. */
    fun place(row: Int, i: Int): FloatArray {
        val n = rows[row].size
        val l = when (this) { MAIN -> 190f; LIGHTS -> 504f; BRAKES -> 236f; GAME -> if (row > 0) 190f else 12f; else -> 12f }
        val w = when (this) { MAIN -> 498f / n; LIGHTS -> 202f; BRAKES -> 675f / n; GAME -> if (row > 0) 539f / n else 899f / n; else -> 899f / n }
        return floatArrayOf(l + i * w, 7f + row * 117 + if (this == GAME && row > 0) 6 else 0, w - 8, if (this == GAME) 108f else 110f)
    }

    companion object {
        /** El deslizador del limpiaparabrisas: apagado y cuatro niveles, del 33 al 37. */
        const val WIPER_OFF = 33; const val WIPER_LEVELS = 4; const val WIPER_BACK = 38
        const val STROBE = 39; const val LIGHTS_OFF = 42; const val RESUME = 73; const val ADAPTIVE = 111
        /** Cámaras: solo una queda encendida. */
        val CAMERAS = 84..91
        /** Altura donde empiezan las pestañas. */
        const val TABS = 362f
    }
}
