package main

import (
	"fmt"
	"math"
	"sync"
	"time"
)

// glow es lo que sigue encendido un botón en pantalla después de soltarse.
const glow = 250 * time.Millisecond

// Panel guarda lo que enseña la ventana. Lo escribe el programa y lo lee la ventana.
type Panel struct {
	mu    sync.Mutex
	state State
	until [32]time.Time
	phone string
	vjoy  string // estado de vJoy, para mostrar
	ready bool
	err   error
}

// View es una foto del panel, lista para pintar.
type View struct {
	Wheel              int // grados, de -450 a 450
	Gas, Brake, Clutch int // por ciento
	Gear               string
	Slot               int // casilla de la palanca: botón 1 a 6, o 0 en neutral
	Lit                uint32
	Phone              string
	VJoy               string
	Ready              bool
	Err                string
}

func (p *Panel) set(s State, now time.Time) {
	p.mu.Lock()
	defer p.mu.Unlock()
	// Los que se sueltan ahora brillan un momento más.
	for b := range p.until {
		if (p.state.Buttons|s.Buttons)>>b&1 == 1 {
			p.until[b] = now.Add(glow)
		}
	}
	p.state = s
}

func (p *Panel) setPhone(ip string)   { p.mu.Lock(); p.phone = ip; p.mu.Unlock() }
func (p *Panel) setReady(vjoy string) { p.mu.Lock(); p.vjoy, p.ready = vjoy, true; p.mu.Unlock() }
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
	v := View{
		Wheel: int(math.Round((float64(s.Wheel)/65535 - .5) * 900)),
		Gas:   pct(s.Gas), Brake: pct(s.Brake), Clutch: pct(s.Clutch),
		Gear: gear(s.Buttons), Slot: slot(s.Buttons), Phone: p.phone, VJoy: p.vjoy, Ready: p.ready,
	}
	for b := 8; b < 30; b++ {
		if s.Buttons>>b&1 == 1 || now.Before(p.until[b]) {
			v.Lit |= 1 << b
		}
	}
	if p.err != nil {
		v.Err = p.err.Error()
	}
	return v
}

// slot devuelve la casilla de la palanca (botones 1 a 6), o 0 en neutral.
func slot(b uint32) int {
	for n := 1; n <= 6; n++ {
		if b>>(n-1)&1 == 1 {
			return n
		}
	}
	return 0
}

// gear arma el nombre de la marcha igual que la app: botón 7 rango alto, 8 splitter H.
func gear(b uint32) string {
	half := "L"
	if b>>7&1 == 1 {
		half = "H"
	}
	switch n := slot(b); n {
	case 0:
		return "N"
	case 1:
		return "R·" + half
	case 2:
		return "LO·" + half
	default:
		return fmt.Sprintf("%d%s", n-2+int(b>>6&1)*4, half)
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
