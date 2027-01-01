package main

import (
	"errors"
	"net"
	"sync"
	"time"
)

// Game guarda lo que dice el complemento de ATS (juego/complemento.cpp): qué está encendido de verdad.
// Llega por un puerto que solo se abre dentro de esta PC.
type Game struct {
	mu   sync.Mutex
	data [gameBytes]byte // lo que se sabe u32, lo encendido u32 y el nivel del retardador
	last time.Time
}

const (
	gamePort  = 28461
	gameBytes = 9
	gameLost  = 3 * time.Second // sin noticias, el juego se cerró o no tiene el complemento
)

// set lee un paquete del complemento; los que no entiende los ignora.
func (g *Game) set(b []byte, now time.Time) {
	if len(b) != 5+gameBytes || string(b[:5]) != "C18J\x01" {
		return
	}
	g.mu.Lock()
	copy(g.data[:], b[5:])
	g.last = now
	g.mu.Unlock()
}

// tail es lo que se agrega a la respuesta al teléfono; nada si el juego no habla.
func (g *Game) tail(now time.Time) string {
	if g == nil {
		return ""
	}
	g.mu.Lock()
	defer g.mu.Unlock()
	if g.last.IsZero() || now.Sub(g.last) > gameLost {
		return ""
	}
	return "J" + string(g.data[:])
}

// listen atiende al complemento hasta que se cierra conn.
func (g *Game) listen(conn *net.UDPConn) {
	buf := make([]byte, 64)
	for {
		n, _, err := conn.ReadFromUDP(buf)
		if errors.Is(err, net.ErrClosed) {
			return
		}
		if err == nil {
			g.set(buf[:n], time.Now())
		}
	}
}
