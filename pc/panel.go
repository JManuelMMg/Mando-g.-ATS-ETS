package main

import (
	"fmt"
	"math"
	"net"
	"slices"
	"strings"
	"sync"
	"time"
)

// glow es lo que sigue encendido un botón en pantalla después de soltarse.
const glow = 250 * time.Millisecond

// Panel guarda lo que enseña la ventana. Lo escribe el programa y lo lee la ventana.
type Panel struct {
	mu    sync.Mutex
	state State
	// Última caja vista: se queda en pantalla aunque el teléfono se pierda.
	box, model uint8
	seq        bool
	full       bool // lo que sigue lo mandó el teléfono; también se queda
	on         mask
	ret, max   uint8
	page, jake uint8
	turn       int
	fast       bool
	until      [maxButtons + 1]time.Time
	buttons    int // los que tiene el mando; 0 mientras se abre
	phone      string
	orders     chan string // de la ventana al programa: a qué teléfono obedecer
	phones     map[string]found
	vjoy       string // estado de vJoy, para mostrar
	ready      bool
	err        error
	game       Game
	note       string // aviso del diagnóstico en marcha
}

type found struct {
	medium string
	last   time.Time
}

// Phone es un teléfono con la app abierta, maneje o no.
type Phone struct{ IP, Medium string }

// forget es lo que tarda en salir de la lista un teléfono que dejó de buscar.
const forget = 3 * time.Second

// see anota que un teléfono habló. La app busca una vez por segundo.
func (p *Panel) see(ip string, now time.Time) {
	p.mu.Lock()
	defer p.mu.Unlock()
	f, ok := p.phones[ip]
	if !ok {
		f.medium = medium(adapterFor(ip))
		if p.phones == nil {
			p.phones = map[string]found{}
		}
	}
	f.last = now
	p.phones[ip] = f
}

// forgetPhones vacía la lista; los que sigan buscando vuelven a salir en un segundo.
func (p *Panel) forgetPhones() { p.mu.Lock(); clear(p.phones); p.mu.Unlock() }

// medium dice por dónde llegó un teléfono según el nombre que Windows da a la red.
func medium(adapter string) string {
	n := strings.ToLower(adapter)
	switch {
	case strings.Contains(n, "bluetooth"):
		return "Bluetooth"
	case strings.Contains(n, "wi-fi"), strings.Contains(n, "wifi"), strings.Contains(n, "wlan"):
		return "Wi-Fi"
	}
	return "Red local"
}

// adapterFor da el nombre de la red de esta PC a la que pertenece ip.
func adapterFor(ip string) string {
	all, _ := net.Interfaces()
	for _, i := range all {
		addrs, _ := i.Addrs()
		for _, a := range addrs {
			if n, ok := a.(*net.IPNet); ok && n.Contains(net.ParseIP(ip)) {
				return i.Name
			}
		}
	}
	return ""
}

// View es una foto del panel, lista para pintar.
type View struct {
	Wheel              int  // grados, de -Turn/2 a Turn/2
	Turn               int  // grados de tope a tope
	Turned, Fast       bool // el teléfono dice el giro; regreso RÁPIDO
	Gas, Brake, Clutch int  // por ciento
	Gear               string
	Box, Model         uint8
	Sequential         bool
	Slot               int  // casilla de la palanca: botón 1 a 6, o 0 en neutral
	High, Split        bool // rango alto y splitter H
	Lit                mask
	Full               bool  // el teléfono dice qué tiene encendido
	On                 mask  // interruptores encendidos en el teléfono
	Retarder, MaxRet   uint8 // nivel del retardador y cuántos hay
	Page, EngineBrake  uint8
	Buttons            int // botones del mando; 0 si no se sabe
	Phone              string
	Phones             [4]Phone
	VJoy               string
	Ready              bool
	Err                string
	Note               string
	Game               bool // el juego dice qué está encendido
}

func (p *Panel) set(s State, now time.Time) {
	p.mu.Lock()
	defer p.mu.Unlock()
	// Los que se sueltan ahora brillan un momento más.
	for b := range p.until {
		if p.state.Buttons.has(b) || s.Buttons.has(b) {
			p.until[b] = now.Add(glow)
		}
	}
	p.state = s
	if s.Box != 0 {
		p.box, p.model, p.seq = s.Box, s.Model, s.Sequential
		p.full, p.on, p.ret, p.max, p.page, p.jake = s.Full, s.On, s.Retarder, s.MaxRet, s.Page, s.EngineBrake
		p.turn, p.fast = int(s.Turn), s.Fast
	}
}

// sent da lo último que se mandó al mando, con los ejes en por ciento.
func (p *Panel) sent() (phone bool, axes [4]int, buttons mask) {
	p.mu.Lock()
	defer p.mu.Unlock()
	s := p.state
	for i, v := range [4]uint16{s.Wheel, s.Gas, s.Brake, s.Clutch} {
		axes[i] = (int(v)*100 + 32767) / 65535
	}
	return p.phone != "", axes, s.Buttons
}

func (p *Panel) setPhone(ip string)   { p.mu.Lock(); p.phone = ip; p.mu.Unlock() }
func (p *Panel) setReady(vjoy string) { p.mu.Lock(); p.vjoy, p.ready = vjoy, true; p.mu.Unlock() }
func (p *Panel) setButtons(n int)     { p.mu.Lock(); p.buttons = n; p.mu.Unlock() }
func (p *Panel) fail(err error) {
	p.mu.Lock()
	p.err, p.phone, p.vjoy, p.ready = err, "", "", false
	p.mu.Unlock()
}

func (p *Panel) View(now time.Time) View {
	p.mu.Lock()
	defer p.mu.Unlock()
	s := p.state
	if s == (State{}) {
		s = neutral
	}
	pct := func(v uint16) int { return int(math.Round(float64(v) / 65535 * 100)) }
	turn := p.turn
	if turn == 0 { // las apps hasta la 1.9 no lo dicen
		turn = 900
	}
	v := View{
		Turn: turn, Turned: p.turn != 0, Fast: p.fast,
		Wheel: int(math.Round((float64(s.Wheel)/65535 - .5) * float64(turn))),
		Gas:   pct(s.Gas), Brake: pct(s.Brake), Clutch: pct(s.Clutch),
		Gear: s.Gear, Box: p.box, Model: p.model, Sequential: p.seq, Phone: p.phone, VJoy: p.vjoy, Ready: p.ready, Note: p.note,
		Full: p.full, On: p.on, Retarder: p.ret, MaxRet: p.max, Page: p.page, EngineBrake: p.jake, Buttons: p.buttons,
	}
	if v.Box == 0 {
		v.Box = eaton18
	}
	h := isH(v.Box) && !v.Sequential
	if h {
		v.Slot, v.High, v.Split = slot(s.Buttons), s.Buttons.has(7), s.Buttons.has(8)
	}
	if v.Gear == "" { // sin teléfono: en las H todo suelto es neutral; en las demás no se sabe
		v.Gear = "–"
		if h {
			v.Gear = gear(s.Buttons)
		}
	}
	for b := 1; b <= maxButtons; b++ {
		if h && b <= 8 { // la palanca, el rango y el splitter van aparte
			continue
		}
		if s.Buttons.has(b) || now.Before(p.until[b]) {
			v.Lit.set(b)
		}
	}
	ips := make([]string, 0, len(p.phones))
	for ip, f := range p.phones {
		if now.Sub(f.last) > forget {
			delete(p.phones, ip)
		} else {
			ips = append(ips, ip)
		}
	}
	slices.Sort(ips)
	for i, ip := range ips[:min(len(ips), len(v.Phones))] {
		v.Phones[i] = Phone{ip, p.phones[ip].medium}
	}
	v.Game = p.game.tail(now) != ""
	if p.err != nil {
		v.Err = p.err.Error()
	}
	return v
}

// slot devuelve la casilla de la palanca (botones 1 a 6), o 0 en neutral.
func slot(b mask) int {
	for n := 1; n <= 6; n++ {
		if b.has(n) {
			return n
		}
	}
	return 0
}

// gear arma el nombre de la marcha de la Eaton 18, que la versión 1 no manda: botón 7 rango alto, 8 splitter H.
func gear(b mask) string {
	half, high := "L", 0
	if b.has(8) {
		half = "H"
	}
	if b.has(7) {
		high = 4
	}
	switch n := slot(b); n {
	case 0:
		return "N"
	case 1:
		return "R·" + half
	case 2:
		return "LO·" + half
	default:
		return fmt.Sprintf("%d%s", n-2+high, half)
	}
}

// panelPad es un mando que además enseña en el panel lo que se le manda.
type panelPad struct {
	Pad
	panel *Panel
}

func (p panelPad) Apply(s State) error {
	err := p.Pad.Apply(s)
	if err == nil {
		p.panel.set(s, time.Now())
	}
	return err
}
