package main

import (
	"fmt"
	"image"
	"math"
)

// La ventana enseña las dos pantallas de la app, una debajo de otra, con las mismas
// medidas de CabinView.kt, y encima un encabezado con las conexiones.
const (
	sceneW  = 915.
	headH   = 72.
	screenH = 412.
	sceneH  = headH + 2*screenH

	ink    = 0xFF0B0B0C
	cream  = 0xFFF6EFE4
	amber  = 0xFFFFB640
	dim    = 0xFFA9ABAF
	green  = 0xFF5DFF97
	red    = 0xFFFF4A3D
	white  = 0xFFFFFFFF
	chrome = 0xFF8B8E93
)

// Look es todo lo que decide cómo se ve la ventana.
type Look struct {
	View
	Open bool   // lista de teléfonos desplegada
	IPs  string // direcciones de esta PC
	Only string // teléfono elegido, nobody tras desconectar, o "" en automático
}

// zone es un sitio de la ventana donde se puede hacer clic.
type zone struct {
	l, t, r, b float64
	do         string
}

type band struct {
	top, bottom float64
	shown       any // lo que tiene pintado
	zones       []zone
}

type scene struct {
	*canvas
	back  *image.RGBA // lo que nunca cambia
	bands [3]band     // encabezado, cabina y tablero: se repinta solo la que cambió
}

func newScene(scale float64) *scene {
	s := &scene{canvas: newCanvas(sceneW, sceneH, scale)}
	s.fade(0, 0, sceneW, headH, 0, 0xFF2A2B2E, 0xFF121315)
	s.box(0, headH-2, sceneW, headH, 0, 0xFF8B8E93)
	s.oy = headH
	s.pic("bg1.webp", 0, 0, sceneW, screenH)
	s.fixed()
	s.oy = headH + screenH
	s.pic("bg2.webp", 0, 0, sceneW, screenH)
	clear(s.sprites) // los fondos ya no hacen falta aparte
	s.oy = 0
	s.bands = [3]band{{top: 0, bottom: headH}, {top: headH, bottom: headH + screenH}, {top: headH + screenH, bottom: sceneH}}
	s.back = image.NewRGBA(s.img.Rect)
	copy(s.back.Pix, s.img.Pix)
	return s
}

// hit dice qué hay en un punto, en píxeles de la ventana.
func (s *scene) hit(x, y int) string {
	px, py := float64(x)/s.scale, float64(y)/s.scale
	for _, b := range s.bands {
		for _, z := range b.zones {
			if px >= z.l && px < z.r && py >= z.t && py < z.b {
				return z.do
			}
		}
	}
	return ""
}

func (s *scene) zone(x, y, w, h float64, do string) {
	b := &s.bands[0]
	if y >= headH {
		b = &s.bands[1]
	}
	b.zones = append(b.zones, zone{x, y, x + w, y + h, do})
}

// shifts son los botones de marcha de las cajas sin H: 1 a 3, 31 y 32.
const shifts = 7 | 3<<30

// paint pone la ventana al día y devuelve las filas que cambiaron.
func (s *scene) paint(v Look) image.Rectangle {
	type head struct {
		phone, vjoy, err, only, note string
		ready, open                  bool
		phones                       [4]Phone
	}
	type list struct {
		phone, ips string
		phones     [4]Phone
	}
	type cab struct {
		wheel, gas, brake, clutch, slot int
		gear                            string
		box                             uint8
		high, split, on                 bool
		lit                             uint32
	}
	var middle any = cab{v.Wheel, v.Gas, v.Brake, v.Clutch, v.Slot, v.Gear, v.Box, v.High, v.Split, v.Phone != "", v.Lit & (1<<8 | 1<<10 | 1<<11 | shifts)}
	var bottom any = v.Lit &^ shifts
	if v.Err != "" {
		middle, bottom = v.Err, v.Err
	} else if v.Open {
		middle = list{v.Phone, v.IPs, v.Phones}
	}
	var dirty image.Rectangle
	for i, want := range [3]any{head{v.Phone, v.VJoy, v.Err, v.Only, v.Note, v.Ready, v.Open, v.Phones}, middle, bottom} {
		b := &s.bands[i]
		if b.shown == want {
			continue
		}
		b.shown, b.zones = want, b.zones[:0]
		r := image.Rect(0, int(math.Round(b.top*s.scale)), s.img.Rect.Dx(), int(math.Round(b.bottom*s.scale)))
		from, to := s.img.PixOffset(0, r.Min.Y), s.img.PixOffset(0, r.Max.Y)
		copy(s.img.Pix[from:to], s.back.Pix[from:to])
		dirty = dirty.Union(r)
		switch s.oy = b.top; i {
		case 0:
			s.header(v)
		case 1:
			if !v.Open || v.Err != "" {
				s.cabin(v)
			}
			s.oy = 0
			if v.Open && v.Err == "" {
				s.list(v)
			}
		case 2:
			s.dash(v)
		}
		s.oy = 0
	}
	if v.Err != "" && !dirty.Empty() {
		s.failure(v.Err)
	}
	return dirty
}

func (v Look) lit(b int) bool { return v.Lit>>(b-1)&1 == 1 }
func pick(on bool, a, b uint32) uint32 {
	if on {
		return a
	}
	return b
}

// ---------- Encabezado ----------

func (s *scene) header(v Look) {
	if v.Note != "" {
		s.box(0, 0, sceneW, headH-2, 0, amber)
		s.text("DIAGNÓSTICO", 20, 36, 24, ink, s.narrow, left)
		s.text(v.Note, 170, 36, 26, ink, s.narrow, left)
		return
	}
	s.text("CABINA 18", 20, 36, 30, amber, s.narrow, left)
	chip := func(x float64, ok bool, title, sub string) {
		s.disc(x, 26, 6, pick(ok, green, red))
		s.text(title, x+16, 26, 21, cream, s.narrow, left)
		s.text(sub, x+16, 49, 17, dim, s.narrow, left)
	}
	switch {
	case v.Err != "":
		chip(176, false, "TELÉFONO", "Detenido")
	case v.Phone != "":
		how := ""
		for _, p := range v.Phones {
			if p.IP == v.Phone {
				how = "  ·  " + p.Medium
			}
		}
		chip(176, true, "TELÉFONO CONECTADO", v.Phone+how)
	case v.Only == nobody:
		chip(176, false, "DESCONECTADO", "Elige un teléfono en Conexiones")
	case v.Only != "":
		chip(176, false, "ESPERANDO TELÉFONO…", v.Only)
	default:
		chip(176, false, "BUSCANDO TELÉFONO…", "Abre Cabina 18 en el teléfono")
	}
	vj := v.VJoy
	if vj == "" {
		vj = map[bool]string{true: "Detenido", false: "Abriendo…"}[v.Err != ""]
	}
	chip(450, v.Ready, "MANDO VIRTUAL", vj)
	if v.Err == "" {
		s.button("CONEXIONES", 715, 13, 180, 46, v.Open, "toggle")
	}
}

func (s *scene) button(name string, x, y, w, h float64, on bool, do string) {
	s.key(x, y, w, h, name, 20, on)
	s.zone(x, y, w, h, do)
}

// list es el panel que se abre bajo el encabezado.
func (s *scene) list(v Look) {
	const l, t, r, b = 20., headH + 8, 895., headH + 392
	s.box(l-4, t-2, r+4, b+8, 18, 0x90000000)
	s.box(l, t, r, b, 14, 0xFF17181B)
	s.frame(l, t, r, b, 14, 2, 0xFF8B8E93)

	s.text("TELÉFONOS", 44, t+30, 22, amber, s.narrow, left)
	n := 0
	for i, p := range v.Phones {
		if p.IP == "" {
			break
		}
		n++
		y := t + 54 + float64(i)*62
		on := p.IP == v.Phone
		s.box(44, y, 454, y+54, 9, 0xFF26272B)
		s.disc(62, y+27, 5, pick(on, green, dim))
		s.text(p.IP, 78, y+18, 20, cream, s.narrow, left)
		s.text(p.Medium+map[bool]string{true: "  ·  Manejando", false: "  ·  Disponible"}[on], 78, y+39, 16, dim, s.narrow, left)
		if on {
			s.button("DESCONECTAR", 318, y+6, 128, 40, false, "drop")
		} else {
			s.button("CONECTAR", 318, y+6, 128, 40, true, "pick:"+p.IP)
		}
	}
	if n == 0 {
		s.box(44, t+54, 454, t+178, 9, 0xFF26272B)
		s.text("Buscando…", 249, t+92, 24, cream, s.narrow, center)
		s.text("Abre Cabina 18 en el teléfono y aparecerá aquí.", 249, t+126, 17, dim, s.narrow, center)
	}
	s.button("BUSCAR DE NUEVO", 44, b-68, 200, 48, false, "search")
	s.button("DIAGNÓSTICO", 254, b-68, 200, 48, false, "diagnose")

	const x = 486.
	s.box(470, t+20, 471, b-20, 0, 0xFF55575B)
	s.text("POR WI-FI", x, t+30, 22, amber, s.narrow, left)
	y := s.wrap("Pon el teléfono y la PC en la misma red. Si no aparece, toca la marcha en la app y escribe:", x, t+58, 385, 18, cream)
	ips := v.IPs
	if ips == "" {
		ips = "La PC no tiene red"
	}
	s.wrap(ips, x, y+4, 220, 20, amber)
	s.button("RED WI-FI", 741, t+98, 134, 44, false, "wifi")

	s.box(x, t+160, 875, t+161, 0, 0xFF55575B)
	s.text("POR BLUETOOTH", x, t+186, 22, amber, s.narrow, left)
	s.wrap("1. Empareja el teléfono con esta PC.\n2. En el teléfono, activa Compartir Internet por Bluetooth.\n3. En Windows, abre el teléfono en Dispositivos y, en Red de área personal (PAN), pulsa Unirse.\n4. Abre Cabina 18, sin IP escrita.", x, t+214, 385, 18, cream)
	s.button("EMPAREJAR BLUETOOTH", 675, b-64, 200, 44, true, "bluetooth")
}

func (s *scene) failure(msg string) {
	s.box(0, headH, sceneW, sceneH, 0, 0xB0000000)
	s.box(140, 200, 775, 500, 14, 0xFF17181B)
	s.frame(140, 200, 775, 500, 14, 2, 0xFF8B8E93)
	s.text("NO SE PUEDE CONTINUAR", 170, 240, 30, amber, s.narrow, left)
	y := s.wrap(msg, 170, 282, 575, 22, cream)
	s.wrap("Cuando lo arregles, cierra esta ventana y vuelve a abrir el programa.", 170, y+14, 575, 20, dim)
}

// ---------- Cabina ----------

const (
	wheelX, wheelY  = 242., 220.
	gx, gt, gw, gh  = 408., 109., 329., 285.
	gy              = gt + gh/2
	cellTop, cellBo = gt + .125*gh, gt + .875*gh
)

var cols = [3]float64{.18, .5, .82}

// fixed pinta lo que no cambia nunca: la sombra del volante y el fondo de la placa.
func (s *scene) fixed() {
	for i := range 8 { // sombra del aro
		w := 46 - float64(i)*5
		s.frame(wheelX-131-w/2, wheelY+8-131-w/2, wheelX+131+w/2, wheelY+8+131+w/2, 131+w/2, w, 0x1C000000)
	}
	s.box(407, 17, 738, 395, 13, ink)
}

// plaque pinta lo fijo de la placa en H.
func (s *scene) plaque(box uint8) {
	if box == eaton10 {
		s.text("EATON FULLER", 424, 47, 20, white, s.narrow, left)
		s.text("10 VELOCIDADES", 424, 72, 20, amber, s.narrow, left)
	}
	s.text("RANGE", 595, 60, 12, white, s.plate, left)
	s.box(417, 107, 728, 108, 0, 0xFF55575B)
	s.box(gx+cols[0]*gw, gy-1.5, gx+cols[2]*gw, gy+1.5, 0, white)
	for _, c := range cols {
		s.box(gx+c*gw-1.5, cellTop, gx+c*gw+1.5, cellBo, 0, white)
	}
	s.box(472, gy-11, 535, gy+11, 0, ink)
	s.text("Neutral", 503, gy, 17, white, s.plate, center)
}

func (s *scene) cabin(v Look) {
	s.pedal(13, "EMBRAGUE", v.Clutch, false)
	s.pedal(754, "FRENO", v.Brake, false)
	s.pedal(834, "GAS", v.Gas, true)
	s.arrow(123, -1, v.lit(11))
	s.arrow(295, 1, v.lit(12))
	s.text(v.Gear, 209, 36, 34, amber, s.narrow, center)
	s.disc(246, 24, 4, pick(v.Phone != "", green, red))
	s.tinted("ic_grid.png", 347, 21, 30, 30, cream)

	deg := float64(v.Wheel)
	s.spun("wheel.webp", wheelX, wheelY, 300, deg)
	r := 51.
	if v.lit(9) {
		r = 48
	}
	s.pic("hub.webp", wheelX-r, wheelY-r, 2*r, 2*r)
	s.text("CLAXON", wheelX, wheelY, 17, pick(v.lit(9), amber, cream), s.narrow, center)
	s.box(170, 382, 314, 394, 6, 0xFF0B0504)
	x := wheelX + deg/450*58
	s.box(x-12, 384, x+12, 392, 4, amber)
	s.chip(v.Box)
	switch v.Box {
	case sequential, other:
		s.sequence(v)
	case automatic:
		s.selector(v)
	default:
		s.plaque(v.Box)
		s.lever(v)
	}
}

// chip dice qué caja usa el teléfono. El modelo de las secuenciales no viaja.
func (s *scene) chip(box uint8) {
	s.key(92, 350, 68, 47, "", 1, false)
	top, name, size := "EATON", "", 23.
	switch box {
	case sequential:
		top, name, size = "CAJA", "SECUENCIAL", 13.5
	case automatic:
		top, name = "AUTO", "R N D"
	case eaton10:
		name = "10"
	case eaton13:
		name = "13"
	case eaton18:
		name = "18"
	case other:
		top, name = "CAJA", "OTRA"
	}
	s.text(top, 126, 363, 15, cream, s.narrow, center)
	s.text(name, 126, 383, size, amber, s.narrow, center)
}

const leverX, leverY, leverTravel = 653., 206., 72.

// sequence es la palanca de subir y bajar, con las medidas de drawSequence en la app.
func (s *scene) sequence(v Look) {
	up, down, n := v.lit(31), v.lit(32), v.lit(2)
	s.box(421, 31, 566, 195, 12, 0xFF000000)
	s.frame(421, 31, 566, 195, 12, 2, chrome)
	s.text("MARCHA", 493.5, 52, 17, dim, s.narrow, center)
	s.text(v.Gear, 493.5, 124, 92, amber, s.narrow, center)
	s.key(421, 211, 145, 166, "", 1, n)
	s.text("N", 493.5, 281, 88, pick(n, ink, cream), s.narrow, center)
	s.text("MANTÉN: EMPAREJAR", 493.5, 353, 16, pick(n, ink, dim), s.narrow, center)
	s.triangle(leverX, 48, -1, pick(up, amber, cream))
	s.text("SUBIR", leverX, 74, 20, pick(up, amber, cream), s.narrow, center)
	s.triangle(leverX, 364, 1, pick(down, amber, cream))
	s.text("BAJAR", leverX, 338, 20, pick(down, amber, cream), s.narrow, center)
	s.box(leverX-11, leverY-100, leverX+11, leverY+100, 11, 0xFF000000)
	s.frame(leverX-11, leverY-100, leverX+11, leverY+100, 11, 2, chrome)
	y := leverY
	if up && !down {
		y -= leverTravel
	} else if down && !up {
		y += leverTravel
	}
	s.shadow(leverX, y+8, 58)
	s.disc(leverX, y, 45, 0xFFD5D7D9)
	s.pic("knob.webp", leverX-42, y-42, 84, 84)
}

func (s *scene) triangle(x, y, dir float64, col uint32) {
	s.fill(new(path).move(x, y+dir*11).line(x-17, y-dir*11).line(x+17, y-dir*11), image.NewUniform(argb(col)))
}

// selector es la automática: R, N, D y cambio manual.
func (s *scene) selector(v Look) {
	for i, g := range [3]string{"R", "N", "D"} {
		y, on := 31+float64(i)*118, v.Gear == g
		s.key(421, y, 145, 110, g, 76, on)
	}
	for i, g := range [2][2]string{{"+", "SUBIR"}, {"−", "BAJAR"}} {
		y, on := 31+float64(i)*177, v.lit(31+i)
		s.key(582, y, 142, 169, "", 1, on)
		s.text(g[0], 653, y+68, 96, pick(on, ink, cream), s.narrow, center)
		s.text(g[1], 653, y+138, 20, pick(on, ink, cream), s.narrow, center)
	}
}

func (s *scene) pedal(x float64, name string, pct int, gas bool) {
	h, travel, img := 112., 212., "pedal.webp"
	if gas {
		h, travel, img = 156, 168, "gas.webp"
	}
	travel *= float64(pct) / 100
	s.text(name, x+34, 30, 15, cream, s.narrow, center)
	s.text(fmt.Sprintf("%d%%", pct), x+34, 48, 18, amber, s.narrow, center)
	s.box(x+31, 67, x+37, 387, 3, 0xFF000000)
	if pct > 0 {
		s.box(x+31, 387-travel, x+37, 387, 3, amber)
	}
	top := 391 - h - travel
	s.box(x+4, top+5, x+66, top+h+7, 14, 0xA0000000)
	s.pic(img, x+3, top, 62, h)
}

func (s *scene) arrow(cx, dir float64, on bool) {
	p := new(path)
	for i, q := range [][2]float64{{15, 0}, {3, -12}, {3, -5}, {-15, -5}, {-15, 5}, {3, 5}, {3, 12}} {
		if x, y := cx+dir*q[0], 36+q[1]; i == 0 {
			p.move(x, y)
		} else {
			p.line(x, y)
		}
	}
	s.fill(p, image.NewUniform(argb(pick(on, green, 0xFF8D8A86))))
}

// cells son las casillas de los botones 2 a 6: marcha de rango alto y de rango bajo.
var cells = map[uint8][5][2]string{
	eaton10: {{"6", "1"}, {"7", "2"}, {"8", "3"}, {"9", "4"}, {"10", "5"}},
	eaton13: {{"L", "L"}, {"5", "1"}, {"6", "2"}, {"7", "3"}, {"8", "4"}},
	eaton18: {{"LO", "LO"}, {"5", "1"}, {"6", "2"}, {"7", "3"}, {"8", "4"}},
}

func (s *scene) lever(v Look) {
	if v.Box != eaton10 {
		const off = 0xFF4A4C50
		live := v.Box == eaton18 || v.High && v.Slot != 1 // la de 13 solo divide de 5 a 8
		s.text("SPLITTER", 415, 60, 12, pick(live, white, off), s.plate, left)
		s.text("H", 496, 45, 17, pick(live, pick(v.Split, amber, dim), off), s.plate, center)
		s.text("L", 496, 75, 17, pick(live, pick(v.Split, dim, amber), off), s.plate, center)
		s.pic(map[bool]string{true: "split_h.webp", false: "split_l.webp"}[v.Split], 506, 24, 86, 73)
		if !live {
			s.box(506, 24, 592, 97, 0, 0xB00B0B0C)
		}
	}
	s.text("HI", 661, 45, 17, pick(v.High, amber, dim), s.plate, center)
	s.text("LO", 661, 75, 17, pick(v.High, dim, amber), s.plate, center)
	s.pic(map[bool]string{true: "range_hi.webp", false: "range_lo.webp"}[v.High], 677, 20, 58, 81)

	var cx [3]float64
	for i, c := range cols {
		cx[i] = gx + c*gw
	}

	s.cell(cx[0], cellTop, v, 1, "", "")
	for i, n := range cells[v.Box] {
		s.cell(cx[(i+1)/2], [2]float64{cellTop, cellBo}[(i+1)%2], v, i+2, n[0], n[1])
	}

	kx, ky := gx+.5*gw, gy
	if v.Slot > 0 {
		kx, ky = cx[(v.Slot-1)/2], gt+[]float64{.34, .66}[(v.Slot-1)%2]*gh
	}
	s.shadow(kx, ky+6, 40)
	s.disc(kx, ky, 32, 0xFFD5D7D9)
	s.pic("knob.webp", kx-30, ky-30, 60, 60)
	s.text(v.Gear, kx, ky, 18, amber, s.plate, center)
}

// cell es una casilla de la placa: arriba la marcha de rango alto y abajo la de rango bajo.
func (s *scene) cell(x, y float64, v Look, n int, hi, lo string) {
	here := v.Slot == n
	top, bottom := pick(here && v.High, amber, white), pick(here && !v.High, amber, ink)
	if n > 1 && hi == lo { // LO y L no tienen rango alto
		top = pick(here, amber, white)
		bottom = top
	}
	s.box(x-37, y-33, x+37, y+33, 13, white)
	s.box(x-35, y-31, x+35, y+31, 11, top)
	if bottom != top {
		s.fill(new(path).move(x-35, y).line(x+35, y).line(x+35, y+20).curve(x+35, y+26, x+30, y+31, x+24, y+31).
			line(x-24, y+31).curve(x-30, y+31, x-35, y+26, x-35, y+20), image.NewUniform(argb(bottom)))
	}
	low := pick(here && !v.High, ink, white)
	switch {
	case n == 1:
		a, m, b := s.pt(x-37, y-33), s.pt(x+37, y), s.pt(x+37, y+33)
		up := s.img.SubImage(image.Rectangle{Min: a, Max: m}).(*image.RGBA)
		down := s.img.SubImage(image.Rect(a.X, m.Y, b.X, b.Y)).(*image.RGBA)
		s.textIn(up, "R", x, y, 31, ink, s.plate, center)
		s.textIn(down, "R", x, y, 31, low, s.plate, center)
		s.text("HI", x, y-22, 14, ink, s.plate, center)
		s.text("LO", x, y+22, 14, low, s.plate, center)
	case hi == lo && v.Box == eaton18:
		s.text(lo, x-12, y, 27, ink, s.plate, center)
		s.halves(x+10, y, 17, ink, v.Split)
	case hi == lo:
		s.text(lo, x, y, 36, ink, s.plate, center)
	default:
		half := func(name string, y float64, col uint32, split bool) {
			if !split {
				s.text(name, x, y, 30, col, s.plate, center)
				return
			}
			s.text(name, x-15, y, 30, col, s.plate, center)
			s.halves(x+6, y, 14, col, v.Split)
		}
		half(hi, y-15.5, ink, v.Box != eaton10)
		half(lo, y+15.5, low, v.Box == eaton18)
	}
}

// halves pinta H y L con la flecha rellena en la posición del splitter.
func (s *scene) halves(x, cy, step float64, col uint32, high bool) {
	for i, n := range [2]string{"H", "L"} {
		y := cy + (float64(i)-.5)*step
		s.text(n, x+4, y, 12, col, s.plate, center)
		p := new(path).move(x+21.7, y-6).line(x+11.5, y).line(x+21.7, y+6)
		if (i == 0) != high { // hueca
			p.move(x+20.3, y-3.6).line(x+20.3, y+3.6).line(x+14, y)
		}
		s.fill(p, image.NewUniform(argb(col)))
	}
}

// ---------- Tablero ----------

var rockers = [11]struct {
	button      int
	label, icon string
}{
	{16, "LUCES", "luces"}, {17, "ALTAS", "altas"}, {18, "EMERGENCIA", "emer"}, {19, "LIMPIADOR", "limpia"},
	{20, "ENGANCHE", "eng"}, {21, "CÁMARA", "cam"}, {22, "MAPA", "mapa"}, {23, "ACTIVAR", "act"},
	{10, "CORNETA", "aire"}, {24, "RETARDER −", "rm"}, {25, "RETARDER +", "rp"},
}

// dash enseña los toques. El teléfono no dice si un interruptor quedó encendido, así
// que aquí no se escribe PUESTO, EN MARCHA ni el nivel del freno de motor.
func (s *scene) dash(v Look) {
	s.valve(13, "FRENO DE PARQUEO", "park.webp", v.lit(13))
	s.valve(212, "AIRE DEL REMOLQUE", "trail.webp", v.lit(14))
	for i := range 12 {
		x, y := 192+float64(i%4)*124.75, 11+float64(i/4)*134
		s.box(x+1, y+5, x+114, y+127, 14, 0x90000000)
		if i == len(rockers) { // en la app, este vuelve al volante
			s.pic("rocker_off.webp", x, y, 115, 122)
			s.tinted("ic_volante.png", x+39.5, y+38, 36, 36, amber)
			s.text("VOLANTE", x+57.5, y+91, 17, amber, s.narrow, center)
			continue
		}
		r := rockers[i]
		on := v.lit(r.button)
		s.pic(map[bool]string{true: "rocker_on.webp", false: "rocker_off.webp"}[on], x, y, 115, 122)
		s.tinted("ic_"+r.icon+".png", x+39.5, y+38, 36, 36, pick(on, amber, cream))
		s.text(r.label, x+57.5, y+91, 17, pick(on, amber, cream), s.narrow, center)
	}
	s.shadow(765, 105, 72)
	s.pic(map[bool]string{true: "motor_on.webp", false: "motor_off.webp"}[v.lit(15)], 704, 37, 122, 122)
	s.text("MOTOR", 765, 98, 20, white, s.narrow, center)
	s.text("FRENO DE MOTOR", 702, 213, 16, cream, s.narrow, left)
	s.key(702, 230, 92, 46, "−", 26, v.lit(27))
	s.key(800, 230, 92, 46, "+", 26, v.lit(26))
	s.text("CRUCERO", 702, 321, 16, cream, s.narrow, left)
	s.key(702, 338, 52, 46, "−", 26, v.lit(29))
	s.key(760, 338, 74, 46, "ON/OFF", 20, v.lit(28))
	s.key(840, 338, 52, 46, "+", 26, v.lit(30))
}

func (s *scene) valve(y float64, name, img string, on bool) {
	k, drop := 56., 6.
	if on {
		k, drop = 60, 12
	}
	s.text(name, 97, y+20, 17, pick(on, amber, cream), s.narrow, center)
	s.shadow(97, y+93+drop, k*.95)
	s.pic(img, 97-k, y+93-k, 2*k, 2*k)
}

func (s *scene) key(x, y, w, h float64, name string, size float64, on bool) {
	s.box(x, y+3, x+w, y+h+4, 9, 0xA0000000)
	if on {
		s.fade(x, y, x+w, y+h, 9, 0xFFFFC566, 0xFFF09A1C)
	} else {
		s.fade(x, y, x+w, y+h, 9, 0xFF3B3C3F, 0xFF222325)
	}
	s.text(name, x+w/2, y+h/2, size, pick(on, ink, cream), s.narrow, center)
}

// fit da la escala más cómoda que cabe en una pantalla de esa altura útil.
func fit(dpi, height int) float64 {
	return math.Min(.75*float64(dpi)/96, float64(height)/sceneH)
}
