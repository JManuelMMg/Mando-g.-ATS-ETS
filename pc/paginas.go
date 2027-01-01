package main

// kind es cómo se toca un botón en la app; en la ventana solo se ve.
type kind uint8

const (
	tap kind = iota
	toggle
	hold
)

// control es un botón del tablero. Con "\n" el nombre va en dos líneas.
type control struct {
	button      int
	label, icon string
	kind        kind
}

type page struct {
	title string
	rows  [][]control
}

// Los números de página que manda el teléfono.
const (
	pageMain = iota
	pageLights
	pageBrakes
	pageCab
	pageViews
	pageGame
)

// pages son las páginas del tablero, iguales a las de Pages.kt (lo comprueba TestPagesMatchApp).
var pages = [pageCount]page{
	{"PRINCIPAL", [][]control{
		{{20, "ENGANCHE", "eng", hold}, {119, "ASISTENTE\nDE ENGANCHE", "enganche", tap}, {23, "ACTIVAR", "act", hold}},
		{{21, "CÁMARA", "cam", hold}, {22, "MAPA", "mapa", hold}, {10, "CORNETA", "aire", hold}},
		{{110, "SISTEMA\nELÉCTRICO", "electrico", toggle}, {113, "MODO DE\nPOTENCIA", "potencia", tap}, {121, "HABLAR\n(MULTIJUGADOR)", "hablar", hold}},
	}},
	{"LUCES Y CLIMA", [][]control{ // y los estrobos, el limpiaparabrisas y la perilla de luces
		{{41, "CAMBIO\nDE LUCES", "destello", hold}},
		{{18, "EMERGENCIA", "emer", toggle}},
		{{40, "LUZ INTERIOR", "interior", toggle}},
	}},
	{"FRENOS Y EJES", [][]control{ // y los niveles del retardador y del freno de motor
		{{51, "FRENO MOTOR\nMANTENER", "motor", hold}, {52, "FRENO MOTOR\nSÍ / NO", "retardo", toggle}, {105, "FRENO MOTOR\nAUTOMÁTICO", "motor_auto", toggle}, {106, "RETARDADOR\nAUTOMÁTICO", "retardo_auto", toggle}, {53, "FRENO DEL\nREMOLQUE", "remolque", hold}, {54, "BLOQUEO\nDIFERENCIAL", "diferencial", toggle}},
		{{55, "EJE DEL\nCAMIÓN", "eje_camion", toggle}, {56, "EJE DEL\nREMOLQUE", "eje_remolque", toggle}, {107, "MOVER EJES\nSÍ / NO", "ejes_mover", toggle}, {108, "EJES\nADELANTE", "ejes_adelante", hold}, {109, "EJES\nATRÁS", "ejes_atras", hold}, {63, "SUSPENSIÓN\nNORMAL", "normal", tap}},
		{{57, "REMOLQUE\nSUBIR", "remolque_subir", hold}, {58, "REMOLQUE\nBAJAR", "remolque_bajar", hold}, {59, "DELANTERA\nSUBIR", "delantera_subir", hold}, {60, "DELANTERA\nBAJAR", "delantera_bajar", hold}, {61, "TRASERA\nSUBIR", "trasera_subir", hold}, {62, "TRASERA\nBAJAR", "trasera_bajar", hold}},
	}},
	{"CABINA", [][]control{
		{{64, "VENTANA IZQ.\nABRIR", "ventana_abrir", hold}, {65, "VENTANA IZQ.\nCERRAR", "ventana_cerrar", hold}, {66, "VENTANA DER.\nABRIR", "ventana_abrir", hold}, {67, "VENTANA DER.\nCERRAR", "ventana_cerrar", hold}, {78, "ASIENTO\nY ESPEJOS", "asiento", tap}},
		{{68, "CORTINA IZQ.\nSUBIR", "cortina_subir", hold}, {69, "CORTINA IZQ.\nBAJAR", "cortina_bajar", hold}, {70, "CORTINA DER.\nSUBIR", "cortina_subir", hold}, {71, "CORTINA DER.\nBAJAR", "cortina_bajar", hold}, {72, "ASISTENTE\nDE CARRIL", "carril", toggle}},
		{{74, "PANTALLA\nDEL TABLERO", "pantalla", tap}, {75, "PANTALLA\nMULTIMEDIA", "multimedia", tap}, {76, "ZOOM\nDEL MAPA", "mapa_zoom", tap}, {77, "REINICIAR\nVIAJE", "viaje", tap}, {112, "MODO DE\nCARRIL", "carril_modo", tap}},
	}},
	{"CÁMARAS Y RADIO", [][]control{
		{{84, "CÁMARA 1", "cam1", tap}, {85, "CÁMARA 2", "cam2", tap}, {86, "CÁMARA 3", "cam3", tap}, {87, "CÁMARA 4", "cam4", tap}, {88, "CÁMARA 5", "cam5", tap}, {89, "CÁMARA 6", "cam6", tap}, {90, "CÁMARA 7", "cam7", tap}, {91, "CÁMARA 8", "cam8", tap}},
		{{115, "MIRAR A LA\nIZQUIERDA", "mirar_izq", hold}, {116, "MIRAR A LA\nDERECHA", "mirar_der", hold}, {117, "CENTRAR\nCÁMARA", "cam_centrar", tap}, {92, "ACERCAR\nVISTA", "acercar", hold}, {93, "ESPEJOS\nEN PANTALLA", "espejos", toggle}, {114, "CÁMARAS DE\nESTACIONAR", "cam_parking", tap}},
		{{79, "RADIO", "radio", toggle}, {81, "ANTERIOR", "anterior", tap}, {80, "SIGUIENTE", "siguiente", tap}, {83, "VOLUMEN −", "vol_menos", tap}, {82, "VOLUMEN +", "vol_mas", tap}, {118, "RADIO\nFAVORITA", "radio_fav", tap}},
	}},
	{"JUEGO", [][]control{ // y los ajustes del volante
		{{95, "GPS:\nCAMBIAR DATO", "gps", tap}, {96, "GPS:\nZOOM", "gps_zoom", tap}, {97, "GPS:\nOPCIONES", "gps_opciones", tap}, {101, "MOSTRAR\nINDICADORES", "indicadores", toggle}, {99, "ADMINISTRAR\nGARAJE", "garaje", tap}, {120, "MODO\nFOTO", "foto", tap}, {122, "CHAT\nRÁPIDO", "chat", tap}},
		{{94, "MENÚ", "menu", tap}, {103, "PAUSA", "pausa", tap}, {98, "SERVICIOS", "servicios", tap}},
		{{102, "GUARDADO\nRÁPIDO", "guardar", tap}, {104, "CAPTURA\nDE PANTALLA", "captura", tap}, {100, "ESTACIONADO\nRÁPIDO", "parking", tap}},
	}},
}

// place da dónde va un botón, con las medidas de Pages.kt.
func (p *page) place(n, row, i int) (x, y, w, h float64) {
	l, total, count, height, drop := 12., 899., len(p.rows[row]), 110., 0.
	switch {
	case n == pageMain:
		l, total = 190, 498
	case n == pageLights:
		l, total = 504, 202
	case n == pageBrakes:
		l, total = 236, 675
	case n == pageGame:
		height = 108
		if row > 0 {
			l, total, drop = 190, 539, 6
		}
	}
	w = total / float64(count)
	return l + float64(i)*w, 7 + float64(row)*117 + drop, w - 8, height
}
