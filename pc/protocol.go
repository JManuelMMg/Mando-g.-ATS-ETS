package main

import (
	"encoding/binary"
	"errors"
	"slices"
	"strings"
	"time"
)

const (
	port        = 28460
	packetSize  = 20 // versión 1: la app anterior, siempre Eaton 18
	packetSize2 = 25 // versión 2: agrega el tipo de caja y la marcha
	packetSize3 = 27 // versión 3: agrega el modelo y el modo
	packetSize4 = 59 // versión 4: 128 botones y lo que tiene encendido el tablero
	packetSize5 = 61 // versión 5: agrega el giro del volante y su regreso al centro
	timeout     = 500 * time.Millisecond
	ackEvery    = 250 * time.Millisecond
)

// State es lo que manda el teléfono. Los ejes van de 0 a 65535.
type State struct {
	Seq                       uint32
	Wheel, Gas, Brake, Clutch uint16
	Buttons                   mask
	Box                       uint8  // tipo de caja, de 1 a 6; 0 si no se sabe
	Model                     uint8  // modelo de las cajas 1 y 6, desde 1; 0 si no tiene o no se sabe
	Sequential                bool   // modo secuencial
	Gear                      string // marcha que muestra el teléfono
	// Desde aquí, solo desde la versión 4; son para la ventana, no para el mando.
	Full              bool  // el teléfono manda lo que tiene encendido
	On                mask  // interruptores encendidos en el teléfono
	Retarder, MaxRet  uint8 // nivel del retardador y cuántos tiene la caja; 0 si no tiene
	Page, EngineBrake uint8 // página del tablero y nivel del freno de motor
	// Solo la versión 5.
	Turn uint16 // grados de tope a tope del volante; 0 si no se sabe, y entonces son 900
	Fast bool   // regreso al centro RÁPIDO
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
	s := State{Seq: u.Uint32(b[4:]), Wheel: u.Uint16(b[8:]), Gas: u.Uint16(b[10:]), Brake: u.Uint16(b[12:]), Clutch: u.Uint16(b[14:]), Buttons: mask{u.Uint32(b[16:])}}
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
		if !s.gearbox(b[20], b[21], b[22], b[23:]) {
			return State{}, bad
		}
	case b[3] == 4 && len(b) == packetSize4, b[3] == 5 && len(b) == packetSize5:
		for i := range s.Buttons {
			s.Buttons[i], s.On[i] = u.Uint32(b[16+4*i:]), u.Uint32(b[32+4*i:])
		}
		s.Full, s.Retarder, s.MaxRet, s.Page, s.EngineBrake = true, b[51], b[52], b[53], b[54]
		if b[3] == 5 {
			s.Turn, s.Fast = uint16(b[59])*10, b[60] == 1
			if !slices.Contains(turns[:], s.Turn) || b[60] > 1 {
				return State{}, bad
			}
		}
		if !s.gearbox(b[48], b[49], b[50], b[55:packetSize4]) || s.Retarder > s.MaxRet || s.MaxRet > 10 || s.Page >= pageCount || s.EngineBrake > 3 {
			return State{}, bad
		}
	default:
		return State{}, bad
	}
	return s, nil
}

// gearbox lee la caja, el modelo, el modo y la marcha, y dice si valen juntos.
func (s *State) gearbox(box, model, mode byte, text []byte) bool {
	g, ok := gearText(text)
	s.Box, s.Model, s.Sequential, s.Gear = box, model, mode == 1, g
	// Las cajas 1 y 6 llevan modelo, la automática puede llevarlo y las H no tienen.
	known := modelOf(box, model) != nil || model == 0 && box != sequential && box != other
	return ok && box >= sequential && box <= other && mode <= 1 && known && validGear(box, model, s.Sequential, g)
}

// turns son los giros del volante que se pueden elegir, los mismos de Wheel.TURNS.
var turns = [4]uint16{360, 540, 720, 900}

// pageCount son las páginas del tablero, las mismas de Pages.kt.
const pageCount = 6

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
	Buttons() int   // cuántos botones tiene, de 32 a 128
	Release() error // deja el mando libre; después no se usa más
}

// release suelta todos los controles y libera el mando.
func release(p Pad) error {
	err := p.Apply(neutral)
	return errors.Join(err, p.Release())
}

// reply confirma un paquete. Desde la versión 4 le dice además cuántos botones tiene el mando,
// para que apague los que no pueden funcionar; las anteriores esperan solo "C18OK".
func reply(packet []byte, pad Pad) []byte {
	if len(packet) >= packetSize4 {
		return append([]byte("C18OK"), byte(pad.Buttons()))
	}
	return []byte("C18OK")
}

// Session decide a qué teléfono se obedece y cuándo soltar los controles.
type Session struct {
	pad     Pad
	only    string                         // IP del teléfono elegido; "" acepta al primero que llegue
	orders  <-chan string                  // elecciones hechas en la ventana
	see     func(ip string, now time.Time) // avisa de cada teléfono que habla
	game    *Game                          // lo que dice el juego; nil si no se escucha
	told    string                         // lo último que se le dijo al teléfono del juego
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

// Only deja manejar solo al teléfono de esa IP; "" vuelve a aceptar al primero.
// Si manejaba otro, suelta todo y devuelve true.
func (s *Session) Only(ip string) (bool, error) {
	s.only = ip
	if ip == nobody { // suelta siempre, aunque no maneje nadie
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
// Los pedales salen del centro: suelto es 16384 y a fondo 32768. Para un juego, un eje en
// el centro está suelto; en el extremo bajo sería una palanca empujada, que mueve los menús.
func axisValues(s State) [4]uintptr {
	pedal := func(v uint16) uintptr { return 16384 + uintptr(v)*16384/65535 }
	return [4]uintptr{uintptr(s.Wheel)/2 + 1, pedal(s.Gas), pedal(s.Brake), pedal(s.Clutch)}
}
