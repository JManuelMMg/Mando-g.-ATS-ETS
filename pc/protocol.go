package main

import (
	"encoding/binary"
	"errors"
	"strings"
	"time"
)

const (
	port        = 28460
	packetSize  = 20 // versión 1: la app anterior, siempre Eaton 18
	packetSize2 = 25 // versión 2: agrega el tipo de caja y la marcha
	packetSize3 = 27 // versión 3: agrega el modelo y el modo
	timeout     = 500 * time.Millisecond
	ackEvery    = 250 * time.Millisecond
)

// State es lo que manda el teléfono. Los ejes van de 0 a 65535.
type State struct {
	Seq                       uint32
	Wheel, Gas, Brake, Clutch uint16
	Buttons                   uint32
	Box                       uint8  // tipo de caja, de 1 a 6; 0 si no se sabe
	Model                     uint8  // modelo de las cajas 1 y 6, desde 1; 0 si no tiene o no se sabe
	Sequential                bool   // modo secuencial
	Gear                      string // marcha que muestra el teléfono
}

// Tipos de caja, los mismos números que Gearbox.kt.
const (
	sequential = iota + 1
	automatic
	eaton10
	eaton13
	eaton18
	other
)

// neutral: volante al centro y nada pisado.
var neutral = State{Wheel: 32768}

func decode(b []byte) (State, error) {
	bad := errors.New("paquete desconocido")
	if len(b) < packetSize || string(b[:3]) != "C18" {
		return State{}, bad
	}
	u := binary.BigEndian
	s := State{Seq: u.Uint32(b[4:]), Wheel: u.Uint16(b[8:]), Gas: u.Uint16(b[10:]), Brake: u.Uint16(b[12:]), Clutch: u.Uint16(b[14:]), Buttons: u.Uint32(b[16:])}
	switch {
	case b[3] == 1 && len(b) == packetSize:
		s.Box, s.Gear = eaton18, gear(s.Buttons)
	case b[3] == 2 && len(b) == packetSize2:
		var ok bool
		s.Box = b[20]
		if s.Gear, ok = gearText(b[21:]); !ok || s.Box < sequential || s.Box > other {
			return State{}, bad
		}
	case b[3] == 3 && len(b) == packetSize3:
		g, ok := gearText(b[23:])
		s.Box, s.Model, s.Sequential, s.Gear = b[20], b[21], b[22] == 1, g
		// Las cajas 1 y 6 llevan modelo; las demás, 0.
		if !ok || s.Box < sequential || s.Box > other || b[22] > 1 ||
			(modelOf(s.Box, s.Model) != nil) != (len(models[s.Box]) > 0) || len(models[s.Box]) == 0 && s.Model != 0 ||
			!validGear(s.Box, s.Model, s.Sequential, s.Gear) {
			return State{}, bad
		}
	default:
		return State{}, bad
	}
	return s, nil
}

// gearText lee la marcha: mayúsculas, números y "·" en Latin-1, rellenada con ceros.
func gearText(b []byte) (string, bool) {
	text := strings.TrimRight(string(b), "\x00")
	out := make([]rune, len(text))
	for i := range len(text) {
		c := text[i]
		if (c < 'A' || c > 'Z') && (c < '0' || c > '9') && c != 0xB7 {
			return "", false
		}
		out[i] = rune(c)
	}
	return string(out), len(out) > 0
}

// Pad es el mando virtual.
type Pad interface {
	Apply(State) error
	Release() error // deja el mando libre; después no se usa más
}

// release suelta todos los controles y libera el mando.
func release(p Pad) error {
	err := p.Apply(neutral)
	return errors.Join(err, p.Release())
}

// Session decide a qué teléfono se obedece y cuándo soltar los controles.
type Session struct {
	pad     Pad
	only    string                         // IP del teléfono elegido; "" acepta al primero que llegue
	orders  <-chan string                  // elecciones hechas en la ventana
	see     func(ip string, now time.Time) // avisa de cada teléfono que habla
	phone   string
	last    time.Time
	lastAck time.Time
	seq     uint32
}

// Packet procesa un estado y dice si toca confirmar al teléfono.
func (s *Session) Packet(from string, b []byte, now time.Time) (ack bool, err error) {
	st, err := decode(b)
	if err != nil {
		return false, nil
	}
	if s.only != "" && !strings.HasPrefix(from, s.only+":") {
		return false, nil // se eligió otro
	}
	if s.phone != "" && s.phone != from {
		return false, nil // ya hay otro teléfono manejando
	}
	// Un paquete atrasado por la red se ignora; un salto grande es la app reiniciada.
	if s.phone != "" {
		if d := s.seq - st.Seq; d < 1000 {
			return false, nil
		}
	}
	ack = s.phone == "" || now.Sub(s.lastAck) >= ackEvery
	s.phone, s.last, s.seq = from, now, st.Seq
	if ack {
		s.lastAck = now
	}
	return ack, s.pad.Apply(st)
}

func (s *Session) seen(ip string, now time.Time) {
	if s.see != nil {
		s.see(ip, now)
	}
}

// nobody, en lugar de una IP, no acepta a ningún teléfono.
const nobody = "-"

// centered desconecta y deja los cuatro ejes al centro. Solo lo usa el diagnóstico.
const centered = "="

// Only deja manejar solo al teléfono de esa IP; "" vuelve a aceptar al primero.
// Si manejaba otro, suelta todo y devuelve true.
func (s *Session) Only(ip string) (bool, error) {
	if ip == centered {
		lost := s.phone != ""
		s.only, s.phone = nobody, ""
		return lost, s.pad.Apply(State{Wheel: 32768, Gas: 32768, Brake: 32768, Clutch: 32768})
	}
	s.only = ip
	if ip == nobody { // suelta siempre: los ejes pueden venir centrados del diagnóstico
		lost := s.phone != ""
		s.phone = ""
		return lost, s.pad.Apply(neutral)
	}
	if s.phone == "" || ip == "" || strings.HasPrefix(s.phone, ip+":") {
		return false, nil
	}
	s.phone = ""
	return true, s.pad.Apply(neutral)
}

// Tick suelta todo si el teléfono dejó de hablar. Devuelve true al perderlo.
func (s *Session) Tick(now time.Time) (bool, error) {
	if s.phone == "" || now.Sub(s.last) < timeout {
		return false, nil
	}
	s.phone = ""
	return true, s.pad.Apply(neutral)
}

// axisValues pasa los ejes al rango de vJoy, de 1 a 32768, en el orden X, Y, Z, Rx.
func axisValues(s State) [4]uintptr {
	f := func(v uint16) uintptr { return uintptr(v)/2 + 1 }
	return [4]uintptr{f(s.Wheel), f(s.Gas), f(s.Brake), f(s.Clutch)}
}
