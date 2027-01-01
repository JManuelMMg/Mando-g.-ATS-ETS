package main

import (
	"fmt"
	"math"
	"strings"
)

// El tablero por páginas, con las medidas de Dash.kt: muestra la página que se ve en el
// teléfono, o la última. Las apps anteriores a la 1.6 no mandan qué quedó encendido; con
// ellas solo se ven los toques.

const (
	tabsY = 362.
	tabW  = 129.5
	grey  = 0xFF55565A // lo que no puede funcionar
)

// missing dice que vJoy no tiene ese botón.
func (v Look) missing(b int) bool { return v.Buttons > 0 && b > v.Buttons }

func (s *scene) dash(v Look) {
	n := int(v.Page)
	p := &pages[n]
	if n == pageMain {
		s.pic("bg2.webp", 0, 0, sceneW, tabsY)
		s.mainPage(v)
	} else {
		s.pic("bg3.webp", 0, 0, sceneW, tabsY)
	}
	if n == pageBrakes {
		s.retarderPanel(v)
	}
	if n == pageLights {
		s.metal(12, 7, 228, 351)
		s.metal(236, 7, 496, 351)
		s.tinted("ic_limpia.png", 101, 21, 38, 38, pick(v.wipers() > 0, amber, cream))
		s.text("LIMPIAPARABRISAS", 120, 76, 20, cream, s.narrow, center)
		if v.running() {
			s.text("ENCENDIDO", 120, 113, 34, amber, s.narrow, center)
		} else {
			s.state(v, 120, 113, 34, v.wipers(), v.missing(33), center)
		}
		s.slide(26, 188, 160, v.wipers(), 4, v.missing(33))
		s.beam(v)
		s.strobes(v, 714, 7, 189, 344)
		s.rocker(v, control{38, "BAJAR\nUN NIVEL", "rm", tap}, 20, 241, 98, 102)
		s.rocker(v, control{19, "SIGUIENTE\nNIVEL", "limpia", tap}, 122, 241, 98, 102)
	}
	if n == pageGame {
		s.wheelSettings(v)
	}
	for r, row := range p.rows {
		for i, k := range row {
			x, y, w, h := p.place(n, r, i)
			s.rocker(v, k, x, y, w, h)
		}
	}
	s.box(0, tabsY, sceneW, screenH, 0, ink)
	s.box(0, tabsY, sceneW, tabsY+1.5, 0, chrome)
	for i := range pageCount + 1 {
		x := 6 + float64(i)*tabW
		if i == 0 {
			s.key(x, 367, tabW-5, 39, "", 1, false)
			s.tinted("ic_volante.png", x+11, 374, 26, 26, amber)
			s.text("VOLANTE", x+76, 387, 18, amber, s.narrow, center)
			continue
		}
		s.key(x, 367, tabW-5, 39, pages[i-1].title, 17, n == i-1)
	}
}

// rocker es un botón de tablero; se estira sin deformar las esquinas ni la luz.
func (s *scene) rocker(v Look, k control, x, y, w, h float64) {
	off := v.missing(k.button)
	on := v.lit(k.button) && !off
	s.box(x+1, y+5, x+w-1, y+h+5, 14, 0x90000000)
	s.wide(map[bool]string{true: "rocker_on.webp", false: "rocker_off.webp"}[on], x, y, w, h)
	col := pick(off, grey, pick(on, amber, cream))
	lines := strings.Split(k.label, "\n")
	size, at := 34., .46
	if len(lines) == 2 {
		size, at = 30, .39
	}
	s.tinted("ic_"+k.icon+".png", x+w/2-size/2, y+h*at-size/2, size, size, col)
	letter := 16.5
	if w < 100 {
		letter = 15.5
	}
	for i, l := range lines {
		cy := .74
		if len(lines) == 2 {
			cy = .6 + float64(i)*.155
		}
		s.text(l, x+w/2, y+h*cy, letter, col, s.narrow, center)
	}
}

func (s *scene) metal(l, t, r, b float64) {
	s.box(l, t, r, b, 14, 0xFF161617)
	s.frame(l, t, r, b, 14, 2.5, chrome)
}

func (s *scene) strobes(v Look, x, y, w, h float64) {
	off := v.missing(39)
	on := v.lit(39) && !off
	s.box(x+1, y+5, x+w-1, y+h+5, 14, 0x90000000)
	if on {
		s.fade(x, y, x+w, y+h, 14, 0xFFFFD27A, 0xFFF09A1C)
	} else {
		s.fade(x, y, x+w, y+h, 14, 0xFF4A3410, 0xFF2A1D08)
	}
	s.frame(x, y, x+w, y+h, 14, 2.5, pick(off, grey, amber))
	col := pick(off, grey, pick(on, ink, amber))
	s.tinted("ic_estrobo.png", x+w/2-52, y+h*.42-52, 104, 104, col)
	s.text("ESTROBOS", x+w/2, y+h*.68, 34, col, s.narrow, center)
}

// wipers es el nivel del limpiaparabrisas, lo último que se tocó.
func (v Look) wipers() int {
	if v.running() {
		return 1
	}
	return v.stays(33, 4)
}

// running: el juego dice que anda, pero no en qué nivel. Entonces el teléfono no enciende ninguno, ni el de apagado.
func (v Look) running() bool {
	return v.Full && v.On.only(bits(33, 34, 35, 36, 37)) == mask{}
}

// lights es la luz puesta: 0 apagadas, 1 posición, 2 bajas.
func (v Look) lights() int { return v.stays(42, 2) }

func (v Look) stays(first, n int) int {
	for i := n; i > 0; i-- {
		if v.On.has(first + i) {
			return i
		}
	}
	return 0
}

// slide es un interruptor deslizante de 0 a n, como los de metal: placa, ranura y botón negro
// con estrías. Los números van debajo; y es el centro.
func (s *scene) slide(l, w, y float64, at, n int, off bool) {
	cell := w / float64(n+1)
	from, to, k := l+cell/2, l+w-cell/2, min(17, cell*.58)
	x := from + float64(at)*cell
	a, b := max(from-k-6, l-3), min(to+k+6, l+w+3)
	s.box(a, y-13, b, y+20, 4, 0xA0000000)
	s.fade(a, y-17, b, y+17, 4, pick(off, 0xFF66686A, 0xFFE2E2DE), pick(off, 0xFF46484A, 0xFF9A9C9C))
	for i := range 5 {
		s.box(a+3, y-14+float64(i)*7, b-3, y-13.4+float64(i)*7, 0, 0x30FFFFFF)
	}
	s.box(from-k-1, y-11, to+k+1, y+11, 2, 0xFF0B0B0C)
	if !off && at > 0 {
		s.box(from-k+2, y-2, x, y+2, 2, amber)
	}
	s.box(x-k-1, y-11, x+k+3, y+17, 3, 0x80000000)
	s.fade(x-k, y-15, x+k, y+14, 3, 0xFF4B4C50, 0xFF17181A)
	s.frame(x-k, y-15, x+k, y+14, 3, 1, 0xFF09090A)
	rib := k * 2 / 5
	for i := range 5 {
		m := x - k + rib*float64(i)
		s.box(m+rib*.18, y-13, m+rib*.5, y+11, 0, pick(off, grey, 0xFF85878C))
		s.box(m+rib*.5, y-13, m+rib*.86, y+11, 0, 0xFF050506)
	}
	for i := range n + 1 {
		on, name, size := i == at && !off, fmt.Sprint(i), 18.
		if i == 0 && cell > 34 {
			name = "OFF"
		}
		if on {
			size = 21
		}
		s.text(name, from+float64(i)*cell, y+28, min(size, cell*.95), pick(off, grey, pick(on, amber, cream)), s.narrow, center)
	}
}

// state escribe APAGADO o el nivel. Una app vieja no manda en cuál está.
func (s *scene) state(v Look, x, y, size float64, n int, off bool, a align) {
	if !v.Full {
		return
	}
	name := "APAGADO"
	if n > 0 {
		name = fmt.Sprint("NIVEL ", n)
	}
	s.text(name, x, y, size, pick(off, grey, pick(n > 0, amber, dim)), s.narrow, a)
}

// head es el nombre a la izquierda y el estado a la derecha, arriba de un deslizador chico.
func (s *scene) head(v Look, name string, l, r, y float64, n int, off bool) {
	s.text(name, l, y, 16, cream, s.narrow, left)
	s.state(v, r, y, 16, n, off, right)
}

// knobAt es una perilla que gira hasta deg.
func (s *scene) knobAt(x, y, r, deg float64) {
	s.shadow(x, y+4, r*1.35)
	s.disc(x, y, r, 0xFFD5D7D9)
	s.pic("knob.webp", x-r*.94, y-r*.94, r*1.88, r*1.88)
	sin, cos := math.Sincos(deg * math.Pi / 180)
	p := new(path)
	for i, q := range [4][2]float64{{-.07, .3}, {.07, .3}, {.07, .85}, {-.07, .85}} {
		px, py := x+r*(q[0]*cos+q[1]*sin), y+r*(q[0]*sin-q[1]*cos)
		if i == 0 {
			p.move(px, py)
		} else {
			p.line(px, py)
		}
	}
	s.fill(p, solid(amber))
}

var beams = [4]string{"OFF", "POSICIÓN", "BAJAS", "ALTAS"}

// beam es la perilla de luces de LUCES Y CLIMA.
func (s *scene) beam(v Look) {
	const x, y = 366., 182.
	angles := [4]float64{-100, -33, 33, 100}
	off, now := v.missing(42), v.lights()
	if now == 2 && v.On.has(17) {
		now = 3
	}
	s.tinted(map[bool]string{true: "ic_altas.png", false: "ic_luces.png"}[now == 3], x-15, 17, 30, 30, pick(now > 0, amber, cream))
	s.text("LUCES", x, 60, 20, cream, s.narrow, center)
	for i, name := range beams {
		sin, cos := math.Sincos(angles[i] * math.Pi / 180)
		dead := off && i < 3 // sin el botón 42 quedan ALTAS (17) y el centro (16)
		px, py, on := x+sin*86, y-cos*88, !dead && v.Full && (i == now || off && v.On.has(17))
		s.box(px-36, py-19, px+36, py+19, 9, pick(on, amber, 0xFF2B2C2F))
		s.frame(px-36, py-19, px+36, py+19, 9, 1.5, pick(dead, grey, pick(on, amber, chrome)))
		s.text(name, px, py, 18, pick(dead, grey, pick(on, ink, cream)), s.narrow, center)
	}
	s.knobAt(x, y, 44, angles[now])
	if v.Full {
		name := beams[now]
		if now == 0 {
			name = "APAGADAS"
		}
		s.text(name, x, 290, 32, pick(now > 0, amber, dim), s.narrow, center)
	}
	s.text("TOCA EL CENTRO: SIGUIENTE LUZ", x, 326, 16, dim, s.narrow, center)
}

// wheelSettings son los ajustes del volante, en JUEGO. Una app anterior no los dice.
func (s *scene) wheelSettings(v Look) {
	s.metal(12, 124, 182, 351)
	s.text("GIRO DEL VOLANTE", 97, 146, 18, cream, s.narrow, center)
	for i, n := range turns {
		s.key(22+float64(i%2)*77, 166+float64(i/2)*62, 73, 52, fmt.Sprint(n, "°"), 20, v.Turned && int(n) == v.Turn)
	}
	s.metal(733, 124, 903, 351)
	s.text("REGRESO AL CENTRO", 818, 146, 18, cream, s.narrow, center)
	speed := "700° POR SEGUNDO"
	if v.Fast {
		speed = "1200° POR SEGUNDO"
	}
	for i, name := range [2]string{"NORMAL", "RÁPIDO"} {
		s.key(743, 166+float64(i)*62, 150, 52, name, 20, v.Turned && v.Fast == (i == 1))
	}
	if v.Turned {
		s.text(fmt.Sprint(v.Turn/2, "° POR LADO"), 97, 318, 18, amber, s.narrow, center)
		s.text(speed, 818, 318, 18, amber, s.narrow, center)
	}
}

// retarderPanel es el retardador en FRENOS Y EJES, con el mismo nivel que la placa, y el freno de motor.
func (s *scene) retarderPanel(v Look) {
	s.metal(12, 7, 228, 237)
	s.metal(12, 245, 228, 351)
	s.text("RETARDADOR", 120, 27, 20, cream, s.narrow, center)
	s.key(22, 178, 94, 48, "−", 40, v.Lit.has(24))
	s.key(124, 178, 94, 48, "+", 40, v.Lit.has(25))
	if n := int(v.MaxRet); n > 0 {
		s.state(v, 120, 61, 34, int(v.Retarder), false, center)
		s.text(fmt.Sprint("DE ", n), 120, 89, 15, dim, s.narrow, center)
		s.slide(26, 188, 124, int(v.Retarder), n, v.missing(45))
	} else if v.Full {
		s.text("La caja elegida no", 120, 75, 20, cream, s.narrow, center)
		s.text("lleva retardador.", 120, 102, 20, cream, s.narrow, center)
	}
	s.head(v, "FRENO DE MOTOR", 24, 216, 269, int(v.EngineBrake), false)
	s.slide(26, 188, 302, int(v.EngineBrake), 3, false)
}

func (s *scene) mainPage(v Look) {
	s.valve(v, 3, "FRENO DE PARQUEO", "park.webp", 13)
	s.valve(v, 179, "AIRE DEL REMOLQUE", "trail.webp", 14)
	s.shadow(762, 90, 68)
	s.pic(map[bool]string{true: "motor_on.webp", false: "motor_off.webp"}[v.lit(15)], 704, 27, 116, 116)
	s.text("MOTOR", 762, 85, 20, white, s.narrow, center)
	switch {
	case !v.Full:
	case v.On.has(15):
		s.text("EN", 861, 75, 17, amber, s.narrow, center)
		s.text("MARCHA", 861, 94, 17, amber, s.narrow, center)
	default:
		s.text("APAGADO", 861, 85, 17, cream, s.narrow, center)
	}
	s.text("CRUCERO", 702, 185, 16, cream, s.narrow, left)
	name := "ON/OFF"
	if v.Full {
		on := v.On.has(28)
		name = map[bool]string{true: "ON", false: "OFF"}[on]
		s.text(map[bool]string{true: "PUESTO", false: "APAGADO"}[on], 892, 185, 16, pick(on, amber, dim), s.narrow, right)
	}
	s.key(702, 199, 52, 46, "−", 26, v.lit(29))
	s.key(760, 199, 74, 46, name, 20, v.lit(28))
	s.key(840, 199, 52, 46, "+", 26, v.lit(30))
	for i, k := range []struct {
		button int
		name   string
	}{{73, "RETOMAR"}, {111, "ADAPTATIVO"}} {
		x := 702 + float64(i)*98
		s.key(x, 281, 92, 54, "", 1, v.lit(k.button))
		s.text(k.name, x+46, 308, 18, pick(v.missing(k.button), grey, pick(v.lit(k.button), ink, cream)), s.narrow, center)
	}
}

func (s *scene) valve(v Look, y float64, name, img string, b int) {
	k, drop, state := 47., 3., "SUELTO"
	if v.On.has(b) || !v.Full && v.lit(b) {
		k, drop, state = 54, 11, "PUESTO"
	}
	s.text(name, 97, y+22, 17, cream, s.narrow, center)
	s.shadow(97, y+88+drop, k*.95)
	s.pic(img, 97-k, y+88-k, 2*k, 2*k)
	if v.Full {
		s.text(state, 97, y+155, 17, pick(v.On.has(b), amber, cream), s.narrow, center)
	}
}
