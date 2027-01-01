package main

import (
	"bytes"
	"embed"
	"image"
	"image/color"
	"image/draw"
	_ "image/png"
	"math"
	"strings"

	xdraw "golang.org/x/image/draw"
	"golang.org/x/image/font"
	"golang.org/x/image/font/opentype"
	"golang.org/x/image/math/f64"
	"golang.org/x/image/math/fixed"
	"golang.org/x/image/vector"
	_ "golang.org/x/image/webp"
)

// Imágenes, letras e íconos de la app del teléfono.
//
//go:embed recursos
var files embed.FS

// canvas dibuja con bordes suaves en medidas de la app, ampliadas por scale.
type canvas struct {
	img     *image.RGBA
	scale   float64
	ox, oy  float64 // desplazamiento de la pantalla que se pinta
	sprites map[spriteKey]*image.RGBA
	narrow  *opentype.Font
	plate   *opentype.Font
	faces   map[faceKey]font.Face
	ras     vector.Rasterizer
}

type spriteKey struct {
	name string
	w, h int
	tint uint32
}
type faceKey struct {
	f    *opentype.Font
	size float64 // en píxeles
}

type align int

const (
	center align = iota
	left
	right
)

func newCanvas(w, h, scale float64) *canvas {
	load := func(name string) *opentype.Font {
		b, err := files.ReadFile("recursos/" + name)
		if err != nil {
			panic(err)
		}
		f, err := opentype.Parse(b)
		if err != nil {
			panic(err)
		}
		return f
	}
	return &canvas{
		img:   image.NewRGBA(image.Rect(0, 0, int(math.Round(w*scale)), int(math.Round(h*scale)))),
		scale: scale, sprites: map[spriteKey]*image.RGBA{}, faces: map[faceKey]font.Face{},
		narrow: load("barlow_condensed_bold.ttf"), plate: load("plate_bold.ttf"),
	}
}

// argb pasa un color como los de la app, 0xAARRGGBB.
func argb(c uint32) color.Color {
	return color.NRGBA{uint8(c >> 16), uint8(c >> 8), uint8(c), uint8(c >> 24)}
}

// sprite da una imagen al tamaño pedido. Con tint, usa solo su forma con ese color.
// Guarda el resultado ya reducido y descarta el original, que es grande.
func (c *canvas) sprite(name string, w, h float64, tint uint32) *image.RGBA {
	k := spriteKey{name, int(math.Round(w * c.scale)), int(math.Round(h * c.scale)), tint}
	if s := c.sprites[k]; s != nil {
		return s
	}
	src := c.source(name)
	s := image.NewRGBA(image.Rect(0, 0, k.w, k.h))
	xdraw.CatmullRom.Scale(s, s.Bounds(), src, src.Bounds(), draw.Src, nil)
	if tint != 0 {
		t := image.NewRGBA(s.Bounds())
		draw.DrawMask(t, t.Bounds(), image.NewUniform(argb(tint)), image.Point{}, s, image.Point{}, draw.Src)
		s = t
	}
	if name == "park.webp" { // la app sube la saturación de esta válvula
		saturate(s, 1.5)
	}
	c.sprites[k] = s
	return s
}

func (c *canvas) source(name string) image.Image {
	b, err := files.ReadFile("recursos/" + name)
	if err != nil {
		panic(err)
	}
	src, _, err := image.Decode(bytes.NewReader(b))
	if err != nil {
		panic(err)
	}
	return src
}

func solid(c uint32) image.Image { return image.NewUniform(argb(c)) }

func saturate(m *image.RGBA, k float64) {
	for i := 0; i < len(m.Pix); i += 4 {
		p := m.Pix[i : i+4]
		gray := .213*float64(p[0]) + .715*float64(p[1]) + .072*float64(p[2])
		for j := range 3 {
			p[j] = uint8(min(max(gray+(float64(p[j])-gray)*k, 0), float64(p[3])))
		}
	}
}

func (c *canvas) pt(x, y float64) image.Point {
	return image.Pt(int(math.Round((x+c.ox)*c.scale)), int(math.Round((y+c.oy)*c.scale)))
}

func (c *canvas) pic(name string, x, y, w, h float64) { c.tinted(name, x, y, w, h, 0) }
func (c *canvas) tinted(name string, x, y, w, h float64, tint uint32) {
	s := c.sprite(name, w, h, tint)
	draw.Draw(c.img, s.Bounds().Add(c.pt(x, y)), s, image.Point{}, draw.Over)
}

// wide pinta un botón de tablero estirado: las esquinas y la luz, entre los 153 y 303 de
// los 456 puntos de ancho, conservan su forma.
func (c *canvas) wide(name string, x, y, w, h float64) {
	k := spriteKey{name + "|", int(math.Round(w * c.scale)), int(math.Round(h * c.scale)), 0}
	s := c.sprites[k]
	if s == nil {
		src := c.source(name)
		b := src.Bounds()
		z := float64(k.h) / float64(b.Dy())
		side := (float64(k.w) - 270*z) / 2
		from := [6]int{0, 60, 153, 303, 396, b.Dx()}
		at := [6]float64{0, 60 * z, 60*z + side, 210*z + side, 210*z + 2*side, float64(k.w)}
		s = image.NewRGBA(image.Rect(0, 0, k.w, k.h))
		for i := range 5 {
			to := image.Rect(int(math.Round(at[i])), 0, int(math.Round(at[i+1])), k.h)
			xdraw.CatmullRom.Scale(s, to, src, image.Rect(from[i], 0, from[i+1], b.Dy()), draw.Src, nil)
		}
		c.sprites[k] = s
	}
	draw.Draw(c.img, s.Bounds().Add(c.pt(x, y)), s, image.Point{}, draw.Over)
}

// spun pinta una imagen girada sobre su centro.
func (c *canvas) spun(name string, cx, cy, size, deg float64) {
	s := c.sprite(name, size, size, 0)
	sin, cos := math.Sincos(deg * math.Pi / 180)
	h := float64(s.Rect.Dx()) / 2
	x, y := (cx+c.ox)*c.scale, (cy+c.oy)*c.scale
	xdraw.ApproxBiLinear.Transform(c.img, f64.Aff3{cos, -sin, x - h*cos + h*sin, sin, cos, y - h*sin - h*cos}, s, s.Bounds(), draw.Over, nil)
}

// path es una figura cerrada en medidas de la app.
type path struct{ ops []op }
type op struct {
	kind byte // m, l, c
	p    [6]float64
}

func (p *path) move(x, y float64) *path {
	p.ops = append(p.ops, op{'m', [6]float64{x, y}})
	return p
}
func (p *path) line(x, y float64) *path {
	p.ops = append(p.ops, op{'l', [6]float64{x, y}})
	return p
}
func (p *path) curve(a, b, c, d, x, y float64) *path {
	p.ops = append(p.ops, op{'c', [6]float64{a, b, c, d, x, y}})
	return p
}

// round añade un rectángulo de esquinas redondas; con hole se recorre al revés y abre un hueco.
func (p *path) round(l, t, r, b, rad float64, hole bool) *path {
	rad = min(rad, (r-l)/2, (b-t)/2)
	k := rad * .4477
	if hole {
		return p.move(l+rad, t).curve(l+k, t, l, t+k, l, t+rad).line(l, b-rad).curve(l, b-k, l+k, b, l+rad, b).
			line(r-rad, b).curve(r-k, b, r, b-k, r, b-rad).line(r, t+rad).curve(r, t+k, r-k, t, r-rad, t)
	}
	return p.move(l+rad, t).line(r-rad, t).curve(r-k, t, r, t+k, r, t+rad).line(r, b-rad).curve(r, b-k, r-k, b, r-rad, b).
		line(l+rad, b).curve(l+k, b, l, b-k, l, b-rad).line(l, t+rad).curve(l, t+k, l+k, t, l+rad, t)
}

func (c *canvas) fill(p *path, src image.Image) {
	x0, y0, x1, y1 := math.Inf(1), math.Inf(1), math.Inf(-1), math.Inf(-1)
	for _, o := range p.ops {
		for i := 0; i < len(o.p); i += 2 {
			if o.kind != 'c' && i > 0 {
				break
			}
			x0, x1 = min(x0, o.p[i]), max(x1, o.p[i])
			y0, y1 = min(y0, o.p[i+1]), max(y1, o.p[i+1])
		}
	}
	r := image.Rect(int(math.Floor((x0+c.ox)*c.scale)), int(math.Floor((y0+c.oy)*c.scale)), int(math.Ceil((x1+c.ox)*c.scale))+1, int(math.Ceil((y1+c.oy)*c.scale))+1).Intersect(c.img.Rect)
	X := func(v float64) float32 { return float32((v+c.ox)*c.scale) - float32(r.Min.X) }
	Y := func(v float64) float32 { return float32((v+c.oy)*c.scale) - float32(r.Min.Y) }
	c.ras.Reset(r.Dx(), r.Dy())
	for _, o := range p.ops {
		switch q := o.p; o.kind {
		case 'm':
			c.ras.ClosePath()
			c.ras.MoveTo(X(q[0]), Y(q[1]))
		case 'l':
			c.ras.LineTo(X(q[0]), Y(q[1]))
		case 'c':
			c.ras.CubeTo(X(q[0]), Y(q[1]), X(q[2]), Y(q[3]), X(q[4]), Y(q[5]))
		}
	}
	c.ras.ClosePath()
	c.ras.Draw(c.img, r, src, r.Min)
}

func (c *canvas) box(l, t, r, b, rad float64, col uint32) {
	c.fill(new(path).round(l, t, r, b, rad, false), image.NewUniform(argb(col)))
}
func (c *canvas) frame(l, t, r, b, rad, width float64, col uint32) {
	c.fill(new(path).round(l, t, r, b, rad, false).round(l+width, t+width, r-width, b-width, rad-width, true), image.NewUniform(argb(col)))
}
func (c *canvas) disc(x, y, r float64, col uint32) { c.box(x-r, y-r, x+r, y+r, r, col) }

// shadow es la sombra redonda de la app: oscura en el centro y nada en el borde.
func (c *canvas) shadow(x, y, r float64) {
	k := spriteKey{name: "sombra", w: int(math.Round(2 * r * c.scale))}
	m := c.sprites[k]
	if m == nil {
		m = image.NewRGBA(image.Rect(0, 0, k.w, k.w))
		h := float64(k.w) / 2
		for i := range m.Pix {
			if i%4 != 3 {
				continue
			}
			d := math.Hypot(float64(i/4%k.w)+.5-h, float64(i/4/k.w)+.5-h) / h
			a := 240 - d/.72*64
			if d > .72 {
				a = 176 * (1 - d) / .28
			}
			m.Pix[i] = uint8(max(a, 0))
		}
		c.sprites[k] = m
	}
	draw.Draw(c.img, m.Rect.Add(c.pt(x-r, y-r)), m, image.Point{}, draw.Over)
}

// stripes es un color distinto por fila, desde la fila top.
type stripes struct {
	top int
	col []color.RGBA
}

func (*stripes) ColorModel() color.Model { return color.RGBAModel }
func (*stripes) Bounds() image.Rectangle { return image.Rect(-1e9, -1e9, 1e9, 1e9) }
func (s *stripes) At(_, y int) color.Color {
	return &s.col[min(max(y-s.top, 0), len(s.col)-1)]
}

// fade pinta un rectángulo redondo que pasa de un color a otro de arriba abajo.
func (c *canvas) fade(l, t, r, b, rad float64, from, to uint32) {
	st := &stripes{top: c.pt(l, t).Y, col: make([]color.RGBA, int((b-t)*c.scale)+2)}
	for i := range st.col {
		k := float64(i) / float64(len(st.col)-1)
		mix := func(s uint) uint8 { return uint8(float64(from>>s&255)*(1-k) + float64(to>>s&255)*k) }
		st.col[i] = color.RGBA{mix(16), mix(8), mix(0), 255}
	}
	c.fill(new(path).round(l, t, r, b, rad, false), st)
}

func (c *canvas) face(f *opentype.Font, size float64) font.Face {
	k := faceKey{f, size * c.scale}
	if c.faces[k] == nil {
		face, err := opentype.NewFace(f, &opentype.FaceOptions{Size: size * c.scale, DPI: 72})
		if err != nil {
			panic(err)
		}
		c.faces[k] = face
	}
	return c.faces[k]
}

// text escribe una línea centrada en la altura cy.
func (c *canvas) text(s string, x, cy, size float64, col uint32, f *opentype.Font, a align) {
	c.textIn(c.img, s, x, cy, size, col, f, a)
}

// textIn escribe solo dentro de dst, que puede ser un recorte del lienzo.
func (c *canvas) textIn(dst *image.RGBA, s string, x, cy, size float64, col uint32, f *opentype.Font, a align) {
	d := font.Drawer{Dst: dst, Src: image.NewUniform(argb(col)), Face: c.face(f, size)}
	w := float64(d.MeasureString(s)) / 64
	px := (x + c.ox) * c.scale
	if a == center {
		px -= w / 2
	} else if a == right {
		px -= w
	}
	d.Dot = fixed.Point26_6{X: fixed.Int26_6(px * 64), Y: fixed.Int26_6((cy + size*.355 + c.oy) * c.scale * 64)}
	d.DrawString(s)
}

// fitText escribe una línea centrada, más chica si no cabe en width.
func (c *canvas) fitText(s string, x, cy, size, width float64, col uint32, f *opentype.Font, a align) {
	if w := float64(font.MeasureString(c.face(f, size), s)) / 64 / c.scale; w > width {
		size = math.Floor(size*width/w*10) / 10
	}
	c.text(s, x, cy, size, col, f, a)
}

// shrink pinta draw más chico, con la esquina x, y en su sitio.
func (c *canvas) shrink(x, y, k float64, draw func()) {
	scale, ox, oy := c.scale, c.ox, c.oy
	c.scale, c.ox, c.oy = scale*k, (x+ox)/k-x, (y+oy)/k-y
	draw()
	c.scale, c.ox, c.oy = scale, ox, oy
}

// wrap escribe un texto largo en varias líneas y devuelve la altura de la siguiente.
func (c *canvas) wrap(s string, x, cy, width, size float64, col uint32) float64 {
	face := c.face(c.narrow, size)
	for _, par := range strings.Split(s, "\n") {
		line := ""
		for _, word := range strings.Fields(par) {
			if line != "" && float64(font.MeasureString(face, line+" "+word))/64 > width*c.scale {
				c.text(line, x, cy, size, col, c.narrow, left)
				cy += size * 1.25
				line = ""
			}
			line = strings.TrimSpace(line + " " + word)
		}
		c.text(line, x, cy, size, col, c.narrow, left)
		cy += size * 1.25
	}
	return cy
}
