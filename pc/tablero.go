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
		s.wiperKnob(v, 120, 137)
		s.strobes(v, 714, 7, 189, 344)
		s.rocker(v, control{38, "BAJAR\nUN NIVEL", "rm", tap}, 20, 241, 98, 102)
		s.rocker(v, control{19, "SIGUIENTE\nNIVEL", "limpia", tap}, 122, 241, 98, 102)
	}
	for r, row := range p.rows {
		for i, k := range row {
			x, y, w, h := p.place(n, r, i)
			if k.button == 39 {
				s.strobes(v, x, y, w, h)
			} else {
				s.rocker(v, k, x, y, w, h)
			}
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
	size, letter, at := 38., 17., .74
	if w > 120 {
		size, letter, at = 104, 34, .68
	}
	s.tinted("ic_estrobo.png", x+w/2-size/2, y+h*.42-size/2, size, size, col)
	s.text("ESTROBOS", x+w/2, y+h*at, letter, col, s.narrow, center)
}

// wiperKnob es la perilla del limpiaparabrisas, con el nivel que se tocó por última vez.
func (s *scene) wiperKnob(v Look, x, y float64) {
	s.tinted("ic_limpia.png", x-13, y-117, 26, 26, pick(v.lit(19), amber, cream))
	s.text("LIMPIAPARABRISAS", x, y+89, 17, cream, s.narrow, center)
	angle := func(i int) float64 { return (-116 + float64(i)*58) * math.Pi / 180 }
	level := 0
	for i := range 5 {
		sin, cos := math.Sincos(angle(i))
		px, py := x+sin*68, y+4-cos*66
		off := v.missing(33 + i)
		on := v.lit(33+i) && !off
		if v.lit(33 + i) {
			level = i
		}
		s.box(px-24, py-21.5, px+24, py+21.5, 10, pick(on, amber, 0xFF2B2C2F))
		s.frame(px-24, py-21.5, px+24, py+21.5, 10, 1.5, pick(off, grey, pick(on, amber, chrome)))
		name, size := fmt.Sprint(i), 24.
		if i == 0 {
			name, size = "OFF", 18
		}
		s.text(name, px, py, size, pick(off, grey, pick(on, ink, cream)), s.narrow, center)
	}
	s.shadow(x, y+8, 46)
	s.disc(x, y+4, 35, 0xFFD5D7D9)
	s.pic("knob.webp", x-33, y-29, 66, 66)
	sin, cos := math.Sincos(angle(level))
	at := func(side, up float64) (float64, float64) { return x + side*cos + up*sin, y + 4 + side*sin - up*cos }
	p := new(path)
	for i, q := range [4][2]float64{{-2.5, 10}, {2.5, 10}, {2.5, 29}, {-2.5, 29}} {
		if px, py := at(q[0], q[1]); i == 0 {
			p.move(px, py)
		} else {
			p.line(px, py)
		}
	}
	s.fill(p, solid(amber))
}

// retarderPanel es el retardador en FRENOS Y EJES, con el mismo nivel que la placa.
func (s *scene) retarderPanel(v Look) {
	s.metal(12, 7, 228, 351)
	s.text("RETARDADOR", 120, 27, 20, cream, s.narrow, center)
	s.key(22, 44, 62, 62, "−", 44, v.Lit.has(24))
	s.key(156, 44, 62, 62, "+", 44, v.Lit.has(25))
	n := int(v.MaxRet)
	if n == 0 {
		if v.Full {
			s.text("La caja elegida no", 120, 150, 20, cream, s.narrow, center)
			s.text("lleva retardador.", 120, 176, 20, cream, s.narrow, center)
		}
		return
	}
	s.text(fmt.Sprint(v.Retarder), 120, 70, 58, pick(n > 0 && v.Retarder > 0, amber, cream), s.narrow, center)
	s.text(fmt.Sprint("DE ", n), 120, 104, 15, dim, s.narrow, center)
	cols := 2
	if n > 5 {
		cols = 3
	}
	w, h := 200/float64(cols), 228/float64((n+cols)/cols)
	for i := range n + 1 {
		s.bar(v, 22+float64(i%cols)*w, 120+float64(i/cols)*h, w-5, h-6, i)
	}
}

func (s *scene) mainPage(v Look) {
	s.valve(v, 3, "FRENO DE PARQUEO", "park.webp", 13)
	s.valve(v, 179, "AIRE DEL REMOLQUE", "trail.webp", 14)
	s.metal(488.8, 7, 680, 234)
	s.wiperKnob(v, 584.4, 131)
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
	s.text("FRENO DE MOTOR", 702, 186, 16, cream, s.narrow, left)
	if v.Full {
		for i, name := range [4]string{"OFF", "1", "2", "3"} {
			s.key(702+float64(i)*49, 200, 43, 44, name, 20, int(v.EngineBrake) == i)
		}
	} else {
		s.key(702, 200, 92, 44, "−", 26, v.lit(27))
		s.key(800, 200, 92, 44, "+", 26, v.lit(26))
	}
	s.text("CRUCERO", 702, 281, 16, cream, s.narrow, left)
	s.key(702, 295, 52, 44, "−", 26, v.lit(29))
	name := "ON/OFF"
	if v.Full {
		name = map[bool]string{true: "ON", false: "OFF"}[v.On.has(28)]
	}
	s.key(760, 295, 74, 44, name, 20, v.lit(28))
	s.key(840, 295, 52, 44, "+", 26, v.lit(30))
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
