package main

import "image"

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
	s.box(x-11, from, x+11, to, 11, 0xFF000000)
	s.frame(x-11, from, x+11, to, 11, 2, 0xFFC4C7CB)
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

// raiden es la placa de las Raiden: cada grupo en una fila, o el modo secuencial.
func (s *scene) raiden(v Look, m *model) {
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
	s.text(m.brand, 417, 39, 21, white, s.narrow, left)
	s.text(m.number+" VELOCIDADES", 417, 63, 21, amber, s.narrow, left)
	s.text(v.Gear, 606, 50, 60, amber, s.narrow, center)
	s.box(417, 80, 650, 81, 0, 0xFF55575B)
	most, long, at := 1, 1, 0
	for _, g := range m.groups {
		most = max(most, g.count)
	}
	for _, g := range m.forward {
		long = max(long, len(g))
	}
	cell := 199 / float64(most)
	size := min(30, (cell-5)/(float64(long)*.46))
	for i, g := range m.groups {
		list, y, hot := m.forward[at:at+g.count], 95+float64(i)*59, false
		at += g.count
		for _, name := range list {
			hot = hot || name == v.Gear
		}
		s.box(451+float64(g.count)*cell, y+25.5, 693, y+28.5, 0, white)
		s.text(g.title, 413, y+27, 14, pick(hot, amber, cream), s.narrow, left)
		for k, name := range list {
			x := 453 + float64(k)*cell
			s.tile(x, y, x+cell-2, y+54, name == v.Gear, hot)
			s.text(name, x+cell/2-1, y+27, size, pick(hot, ink, white), s.narrow, center)
		}
	}
	n := len(m.reverse)
	w := (118 - float64(n-1)*6) / float64(n)
	for i := range n { // la que entra primero al bajar desde N queda junto a la N
		g, x := m.reverse[n-1-i], 415+float64(i)*(w+6)
		s.tile(x, 272, x+w, 338, g == v.Gear, false)
		s.text(g, x+w/2, 305, 30, pick(g == v.Gear, ink, white), s.plate, center)
	}
	s.plateNeutral(v, 539, 272, 650, 338, 40, "MANTÉN")
	s.plateLever(v, 658, 730, 36, 21)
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
