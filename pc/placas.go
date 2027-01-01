package main

import (
	"fmt"
	"image"
	"slices"
)

// Las placas de las cajas y el modo secuencial, con las medidas de CabinView.kt.

func (s *scene) knob(x, y, r float64, name string, size float64) {
	s.shadow(x, y+r*.18, r*1.28)
	s.disc(x, y, r, 0xFFD5D7D9)
	i := r * .935
	s.pic("knob.webp", x-i, y-i, 2*i, 2*i)
	s.text(name, x, y, size, amber, s.plate, center)
}

// gate es la base de metal con tornillos y la ranura por donde corre la palanca.
func (s *scene) gate(l, t, r, b, x, from, to float64) {
	s.fade(l, t, r, b, 14, 0xFF5A5D63, 0xFF232427)
	s.frame(l, t, r, b, 14, 2, 0xFFC4C7CB)
	for _, sx := range [2]float64{l + 12, r - 12} {
		for _, sy := range [2]float64{t + 12, b - 12} {
			s.disc(sx, sy, 4.5, 0xFFAEB1B6)
			s.box(sx-3.5, sy-.7, sx+3.5, sy+.7, 0, 0xFF3A3C40)
		}
	}
	if from == to { // la ranura la pone quien llama
		return
	}
	s.box(x-11, from, x+11, to, 11, 0xFF000000)
	s.frame(x-11, from, x+11, to, 11, 2, 0xFFC4C7CB)
}

// plateSmall es cuánto se achica la placa para dejar sitio al retardador.
const plateSmall = .836

// retarder son el − y el + junto a la placa, y abajo el deslizador de niveles.
func (s *scene) retarder(v Look) {
	for i, name := range [2]string{"+", "−"} {
		s.key(690, 25+float64(i)*212, 42, 92, name, 44, v.Lit.has(25-i))
	}
	s.text("RETAR-", 711, 136, 14, cream, s.narrow, center)
	s.text("DADOR", 711, 150, 14, cream, s.narrow, center)
	if v.Retarder == 0 {
		s.text("OFF", 711, 190, 28, cream, s.narrow, center)
	} else {
		s.text(fmt.Sprint(v.Retarder), 711, 190, 58, amber, s.narrow, center)
	}
	s.text(fmt.Sprint("DE ", v.MaxRet), 711, 222, 14, dim, s.narrow, center)
	s.slide(412, 325, 355, int(v.Retarder), int(v.MaxRet), v.missing(45))
}

// automatic es la automática con modelo: enseña sus marchas y reversas, y se ilumina R, N, D o M.
func (s *scene) automatic(v Look, m *model) {
	n := len(m.groups)
	h := min(40, 106/float64(n))
	if v.Sequential {
		h = 26
	}
	s.fitText(m.id(), 417, 34, 20, 311, white, s.narrow, left)
	cols := 6
	for _, g := range m.groups {
		cols = max(cols, g.count)
	}
	cell := func(l, t, w float64, name string, bg, col uint32) {
		s.box(l, t, l+w-3, t+h-3, 5, bg)
		s.frame(l, t, l+w-3, t+h-3, 5, 1.5, white)
		s.fitText(name, l+(w-3)/2, t+(h-3)/2, min(20, (h-3)*.74), w-10, col, s.plate, center)
	}
	w, at, y := 315/float64(cols), 0, 48.
	for i, g := range m.groups {
		for k := range g.count {
			cell(415+float64(k)*w, y, w, m.forward[at], pick(i == 0, 0xFF000000, pick(i < n-1, 0xFFB4B7BC, white)), pick(i == 0, white, ink))
			at++
		}
		y += h
	}
	y += 5
	s.text("REVERSA", 417, y+h/2-1.5, 15, dim, s.narrow, left)
	w = 255 / float64(max(len(m.reverse), 4))
	for i, g := range m.reverse {
		on := len(m.reverse) == 1 && v.Gear == "R" // con una sola sí se sabe cuál es
		cell(475+float64(i)*w, y, w, g, pick(on, amber, 0xFF000000), pick(on, ink, white))
	}
	if v.Sequential {
		s.number(415, 164, 585, 276, "MARCHA", v.Gear, 72)
		s.neutralKey(v, 415, 286, 585, 383, 50, "MANTÉN: EMPAREJAR")
		s.pusher(v, 595, 164, 730, 386, 275, 26, 36, v.Gear)
		return
	}
	s.gate(415, 200, 600, 386, 0, 0, 0)
	s.box(431, 323, 584, 345, 11, 0xFF000000)
	s.frame(431, 323, 584, 345, 11, 2, 0xFFC4C7CB)
	kx := 507.5
	for i, g := range [3]string{"R", "N", "D"} {
		x, on := 449+float64(i)*58.5, v.Gear == g
		if on {
			kx = x
		}
		s.tile(x-25, 222, x+25, 280, on, false)
		s.text(g, x, 251, 38, pick(on, ink, white), s.plate, center)
		s.box(x-1.5, 283, x+1.5, 321, 0, 0xFFC4C7CB)
	}
	s.knob(kx, 334, 33, v.Gear, 24)
	for i, g := range [2][2]string{{"+", "SUBIR"}, {"−", "BAJAR"}} {
		t, on := 200+float64(i)*95, v.lit(31+i)
		s.key(610, t, 120, 88, "", 1, on)
		s.text(g[0], 670, t+34, 56, pick(on, ink, cream), s.narrow, center)
		s.text(g[1], 670, t+72, 17, pick(on, ink, cream), s.narrow, center)
	}
}

// pusher es la palanca de subir y bajar. Se ve empujada mientras dura el toque.
func (s *scene) pusher(v Look, l, t, r, b, cy, travel, radius float64, name string) {
	x, y, up, down := (l+r)/2, cy, v.lit(31), v.lit(32)
	if up && !down {
		y -= travel
	} else if down && !up {
		y += travel
	}
	s.gate(l, t, r, b, x, cy-travel-radius*.5, cy+travel+radius*.5)
	s.triangle(x, t+15, -1, 8, pick(up, amber, cream))
	s.text("SUBIR", x, t+32, 16, pick(up, amber, cream), s.narrow, center)
	s.triangle(x, b-15, 1, 8, pick(down, amber, cream))
	s.text("BAJAR", x, b-32, 16, pick(down, amber, cream), s.narrow, center)
	s.knob(x, y, radius, name, 21)
}

func (s *scene) number(l, t, r, b float64, title, gear string, size float64) {
	s.box(l, t, r, b, 12, 0xFF000000)
	s.frame(l, t, r, b, 12, 2, chrome)
	s.text(title, (l+r)/2, t+14, 15, dim, s.narrow, center)
	s.text(gear, (l+r)/2, (t+b)/2+9, size, amber, s.narrow, center)
}

func (s *scene) neutralKey(v Look, l, t, r, b, size float64, hint string) {
	on := v.lit(2) || v.Gear == "N"
	s.key(l, t, r-l, b-t, "", 1, on)
	s.text("N", (l+r)/2, (t+b)/2-8, size, pick(on, ink, cream), s.narrow, center)
	s.text(hint, (l+r)/2, b-13, 15, pick(on, ink, cream), s.narrow, center)
}

// fitGears es la letra más grande con la que caben esas marchas apiladas.
func fitGears(w, h float64, gears []string) float64 {
	long := 1
	for _, g := range gears {
		long = max(long, len(g))
	}
	return min(30, h/float64(len(gears))*.68, (w-12)/(float64(long)*.62))
}

// column son casillas de marcha apiladas, la primera abajo.
func (s *scene) column(v Look, l, t, w, h float64, gears []string, size float64) {
	hot, cell := false, h/float64(len(gears))
	for _, g := range gears {
		hot = hot || g == v.Gear
	}
	s.box(l, t, l+w, t+h, 9, pick(hot, 0xFF2A2115, 0xFF000000))
	for i, g := range gears {
		y, on := t+h-float64(i+1)*cell, g == v.Gear
		if i > 0 {
			s.box(l+5, y+cell-.5, l+w-5, y+cell+.5, 0, 0xFF6A6C70)
		}
		if on {
			s.box(l+3, y+3, l+w-3, y+cell-3, 6, amber)
		}
		s.text(g, l+w/2, y+cell/2, size, pick(on, ink, pick(hot || v.Gear == "N", white, dim)), s.plate, center)
	}
	s.frame(l, t, l+w, t+h, 9, float64(pick(hot, 3, 2)), pick(hot, amber, white))
}

// tile es una casilla como las de la Eaton 18: blanca o negra con borde blanco, y ámbar si está puesta.
func (s *scene) tile(l, t, r, b float64, on, light bool) {
	s.box(l, t, r, b, 8, pick(on, amber, pick(light, white, ink)))
	s.frame(l, t, r, b, 8, 2, white)
}

// plateLever es la palanca de la Raiden: el pomo y la línea de la Eaton 18, entre SUBIR y BAJAR.
func (s *scene) plateLever(v Look, l, r, radius, size float64) {
	x, y, up, down := (l+r)/2, 182., v.lit(31), v.lit(32)
	if up && !down {
		y -= 58
	} else if down && !up {
		y += 58
	}
	s.box(x-1.5, 60, x+1.5, 300, 0, white)
	s.tile(l, 27, r, 68, up, true)
	s.triangle(x, 37, -1, 6, ink)
	s.text("SUBIR", x, 55, 18, ink, s.narrow, center)
	s.tile(l, 297, r, 338, down, false)
	s.text("BAJAR", x, 310, 18, pick(down, ink, white), s.narrow, center)
	s.triangle(x, 328, 1, 6, pick(down, ink, white))
	s.knob(x, y, radius, v.Gear, size)
}

func (s *scene) plateNeutral(v Look, l, t, r, b, size float64, hint string) {
	s.tile(l, t, r, b, v.lit(2) || v.Gear == "N", true)
	s.text("N", (l+r)/2, (t+b)/2-8, size, ink, s.plate, center)
	s.text(hint, (l+r)/2, b-12, 15, ink, s.narrow, center)
}

// gridHead es lo de arriba en las H sin splitter: el nombre y el rango.
func (s *scene) gridHead(v Look, m *model, ranges, tier int) {
	s.text(m.brand, 422, 60, 20, white, s.narrow, left)
	s.text(m.heading(), 422, 87, 20, amber, s.narrow, left)
	if ranges == 1 {
		s.text(v.Gear, 660, 75, 84, amber, s.narrow, center)
	} else {
		forward := slices.Contains(m.forward, v.Gear)
		names, at := make([]string, ranges), nowhere
		for i, g := range m.groups {
			names[ranges-1-i] = g.title
		}
		if forward {
			at = uint32(ranges - 1 - tier)
		}
		s.chooser(563, 732, "RANGE SELECTOR", names, at, 88, 692, true)
		pic := "range_lo.webp"
		if forward && tier == ranges-1 {
			pic = "range_hi.webp"
		} else if forward && tier > 0 {
			pic = "range_mid.webp"
		}
		s.pic(pic, 666, 43, 57, 80)
	}
}

// nowhere es ninguna tecla puesta.
const nowhere = ^uint32(0)

// grid es una Raiden, o una Eaton de Otras, en palanca: una H como la de la Eaton 18 con una marcha por rango en cada casilla.
// El teléfono solo manda la marcha, así que en neutral no se sabe qué rango está elegido.
func (s *scene) grid(v Look, m *model) {
	high := m.splits() && v.On.has(8)
	find := func(slots [][]string) (int, int) {
		for i, names := range slots {
			if k := slices.Index(names, v.Gear); k >= 0 {
				return i, len(names) - 1 - k
			}
		}
		return -1, 0
	}
	slots, ranges := m.grid(high), len(m.groups)
	here, tier := find(slots)
	if here < 0 && m.splits() { // una app anterior no dice dónde va el splitter: lo dice la marcha
		if h, t := find(m.grid(!high)); h >= 0 {
			high, here, tier = !high, h, t
			slots = m.grid(high)
		}
	}
	others := m.grid(!high)
	if m.splits() {
		s.splitter(high, true)
		if len(slots[1]) > 1 {
			s.ranger(v.On.has(7))
		} else {
			s.text(v.Gear, 653, 77, 84, amber, s.narrow, center)
		}
	} else {
		s.gridHead(v, m, ranges, tier)
	}

	const top, mid, bottom = 164., 236., 308.
	xs := [][]float64{{.2, .8}, {.18, .5, .82}, {.14, .38, .62, .86}, {.115, .3075, .5, .6925, .885}}[(len(slots)+1)/2-2]
	xs = slices.Clone(xs)
	for i := range xs {
		xs[i] = gx + xs[i]*gw
		end := bottom
		if i*2+2 > len(slots) { // esa columna solo tiene casilla arriba
			end = mid + 1.5
		}
		s.box(xs[i]-1.5, top, xs[i]+1.5, end, 0, white)
	}
	gap := xs[1] - xs[0]
	s.box(xs[0], mid-1.5, xs[len(xs)-1], mid+1.5, 0, white)
	word, wx := min(14, gap*.178), xs[0]+gap*.47
	if len(xs) == 2 {
		wx = xs[0] + gap*.24
	}
	s.box(wx-word*2, mid-10, wx+word*2, mid+10, 0, ink)
	s.text("Neutral", wx, mid, word, white, s.plate, center)
	half := min(36, gap/2-2.5)
	for n, names := range slots {
		x, y, last := xs[n/2], top, len(names)-1
		if n%2 == 1 {
			y = bottom
		}
		h, size := 66/float64(len(names)), [3]float64{34, 28, 21}[last]
		color := func(i int) uint32 {
			switch {
			case names[i] == v.Gear:
				return amber
			case names[i] == "":
				return 0xFF303236
			case i == 0:
				return white
			case i == last:
				return ink
			}
			return 0xFFB4B7BC
		}
		s.box(x-half, y-33, x+half, y+33, 12, color(0))
		if last == 2 {
			s.box(x-half, y-33+h, x+half, y-33+2*h, 0, color(1))
		}
		if last > 0 {
			t := y + 33 - h
			s.fill(new(path).move(x-half, t).line(x+half, t).line(x+half, y+21).curve(x+half, y+27.6, x+half-5.4, y+33, x+half-12, y+33).
				line(x-half+12, y+33).curve(x-half+5.4, y+33, x-half, y+27.6, x-half, y+21), image.NewUniform(argb(color(last))))
		}
		for i, g := range names {
			cy, col := y-33+(float64(i)+.5)*h, pick(i > 0 && i == last && g != v.Gear, white, ink)
			if g == others[n][i] {
				s.text(g, x, cy, size, col, s.plate, center)
				continue
			}
			// Con splitter, como en la Eaton 18: la marcha que da y la flecha de H o L.
			letter := 25.
			if len(g) > 2 {
				letter = 20
				if g[1] >= 'A' { // DR2 y LL2 son más anchas
					letter = 17
				}
			}
			s.text(g, x-13.5, cy, letter, col, s.plate, center)
			s.halves(x+6, cy, [2]float64{17, 14}[last], col, high)
		}
		s.frame(x-half, y-33, x+half, y+33, 12, 2, white)
	}
	kx, ky := gx+.5*gw, mid
	if here >= 0 {
		kx, ky = xs[here/2], [2]float64{mid - .08*170, mid + .08*170}[here%2]
	}
	s.knob(kx, ky, 24, v.Gear, 17)
}

// ranges es la placa de las Raiden y las Eaton de Otras: la H, o el modo secuencial.
func (s *scene) ranges(v Look, m *model) {
	for i, name := range [2]string{"PALANCA", "SECUENCIAL"} {
		x, on := 415+float64(i)*159.5, v.Sequential == (i == 1)
		s.tile(x, 347, x+155.5, 385, on, false)
		s.text(name, x+77.75, 366, 20, pick(on, ink, white), s.narrow, center)
	}
	if v.Sequential {
		s.frame(415, 27, 590, 182, 12, 2, white)
		s.text(m.id(), 502.5, 43, 18, white, s.narrow, center)
		s.text(v.Gear, 502.5, 114, 112, amber, s.narrow, center)
		s.plateNeutral(v, 415, 192, 590, 338, 80, "MANTÉN: EMPAREJAR")
		s.plateLever(v, 600, 730, 52, 30)
		return
	}
	s.grid(v, m)
}

// gears es la placa de Otras: todas las marchas, N, reversas y palanca.
func (s *scene) gears(v Look, m *model) {
	n := float64(len(m.groups))
	w, size, at := (162-(n-1)*6)/n, 30., 0
	for _, g := range m.groups {
		size = min(size, fitGears(w, 248, m.forward[at:at+g.count]))
		at += g.count
	}
	at = 0
	for i, g := range m.groups {
		list, x := m.forward[at:at+g.count], 415+float64(i)*(w+6)
		at += g.count
		hot := false
		for _, name := range list {
			hot = hot || name == v.Gear
		}
		s.text(g.title, x+w/2, 32, 16, pick(hot, amber, cream), s.narrow, center)
		s.column(v, x, 43, w, 248, list, size)
	}
	s.neutralKey(v, 415, 302, 499, 386, 50, "MANTÉN")
	cols := 1
	if len(m.reverse) > 3 {
		cols = 2
	}
	rows := (len(m.reverse) + cols - 1) / cols
	rw, rh := (72-float64(cols-1)*4)/float64(cols), (84-float64(rows-1)*4)/float64(rows)
	for i, g := range m.reverse {
		width, one := rw, []string{g}
		if cols == 2 && i == len(m.reverse)-1 && i%2 == 0 { // la última de un número impar ocupa toda la fila
			width = 72
		}
		s.column(v, 505+float64(i%cols)*(rw+4), 302+float64(i/cols)*(rh+4), width, rh, one, fitGears(width, rh, one))
	}
	s.number(585, 27, 730, 122, m.id(), v.Gear, 78)
	s.pusher(v, 585, 130, 730, 386, 256, 40, 44, v.Gear)
}

// simple es el modo secuencial de Otras: número, N y palanca más grandes.
func (s *scene) simple(v Look, title string) {
	s.number(415, 27, 590, 196, title, v.Gear, 116)
	s.neutralKey(v, 415, 210, 590, 383, 92, "MANTÉN: EMPAREJAR")
	s.pusher(v, 600, 27, 730, 386, 206, 74, 54, "")
}

var stepX = [3]float64{440, 496, 552}

// stepsH es una caja en H en modo secuencial: su placa en chico, el número y la palanca.
func (s *scene) stepsH(v Look) {
	for _, x := range stepX {
		s.box(x-1.5, 59, x+1.5, 258, 0, white)
	}
	s.box(stepX[0], 157, stepX[2], 160, 0, white)
	here, high := place(v.Box, v.Gear)
	first, title := [2]string{"RH", "RL"}, map[uint8]string{eaton10: "EATON 10", eaton13: "EATON 13", eaton18: "EATON 18"}[v.Box]
	if v.Box == eaton18 {
		first = [2]string{"R2", "R1"}
	}
	c := cells[v.Box]
	for i, n := range append([][2]string{first}, c[:]...) {
		x, y, on, single := stepX[i/2], 59., here == i+1, n[0] == n[1]
		if i%2 == 1 {
			y = 258
		}
		upOn, lowOn := on && (single || high), on && !single && !high
		s.box(x-25, y-32, x+25, y+32, 10, white)
		if upOn {
			s.box(x-23, y-30, x+23, y+30, 8, amber)
		}
		put := func(name string, y, size float64, on bool, col uint32) {
			if on {
				name = v.Gear // con splitter se escribe completa, como 5H
				if len(name) > 2 {
					size = 19
				}
			}
			s.text(name, x, y, size, col, s.plate, center)
		}
		if single {
			put(n[0], y, 27, on, ink)
			continue
		}
		s.fill(new(path).move(x-23, y).line(x+23, y).line(x+23, y+22).curve(x+23, y+26.4, x+19.4, y+30, x+15, y+30).
			line(x-15, y+30).curve(x-19.4, y+30, x-23, y+26.4, x-23, y+22), image.NewUniform(argb(pick(lowOn, amber, ink))))
		put(n[0], y-15.5, 23, upOn, ink)
		put(n[1], y+15.5, 23, lowOn, pick(lowOn, ink, white))
	}
	kx, ky := stepX[1], 158.5
	if here > 0 {
		kx, ky = stepX[(here-1)/2], [2]float64{118, 199}[(here-1)%2]
	}
	s.knob(kx, ky, 17, "", 1)
	s.neutralKey(v, 415, 302, 577, 386, 50, "MANTÉN: EMPAREJAR")
	s.number(585, 27, 730, 122, title, v.Gear, 78)
	s.pusher(v, 585, 130, 730, 386, 256, 40, 44, v.Gear)
}

// manual es la automática en modo secuencial.
func (s *scene) manual(v Look) {
	s.column(v, 415, 27, 78, 264, []string{"D", "N", "R"}, 30)
	s.column(v, 499, 27, 78, 264, []string{"M"}, 30)
	s.neutralKey(v, 415, 302, 577, 386, 50, "MANTÉN: EMPAREJAR")
	s.number(585, 27, 730, 122, "AUTOMÁTICA", v.Gear, 78)
	s.pusher(v, 585, 130, 730, 386, 256, 40, 44, v.Gear)
}

// selector es la consola de la automática: R, N, D y cambio manual.
func (s *scene) selector(v Look) {
	s.gate(415, 27, 590, 386, 465, 60, 353)
	ky := 206.5
	for i, g := range [3]string{"R", "N", "D"} {
		y, on := 87+float64(i)*119.5, v.Gear == g
		if on {
			ky = y
		}
		s.box(465, y-1.5, 515, y+1.5, 0, 0xFFC4C7CB)
		s.box(518, y-36, 580, y+36, 10, pick(on, amber, 0xFF000000))
		s.frame(518, y-36, 580, y+36, 10, 2, pick(on, amber, white))
		s.text(g, 549, y, 46, pick(on, ink, white), s.plate, center)
	}
	s.knob(465, ky, 42, v.Gear, 30)
	for i, g := range [2][2]string{{"+", "SUBIR"}, {"−", "BAJAR"}} {
		y, on := 27+float64(i)*183, v.lit(31+i)
		s.key(600, y, 130, 172, "", 1, on)
		s.text(g[0], 665, y+70, 96, pick(on, ink, cream), s.narrow, center)
		s.text(g[1], 665, y+140, 20, pick(on, ink, cream), s.narrow, center)
	}
}

// mode es el interruptor de modo, encendido en SECUENCIAL.
func (s *scene) mode(seq bool) {
	s.key(321, 350, 76, 47, "", 1, seq)
	s.text("MODO", 359, 363, 15, pick(seq, ink, cream), s.narrow, center)
	if seq {
		s.text("SECUENCIAL", 359, 383, 15, ink, s.narrow, center)
	} else {
		s.text("PALANCA", 359, 383, 18, amber, s.narrow, center)
	}
}
