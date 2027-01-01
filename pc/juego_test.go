package main

import (
	"context"
	"net"
	"testing"
	"time"
)

var gamePacket = []byte{'C', '1', '8', 'J', 1, 0, 3, 0xDF, 0xFF, 0, 1, 0, 2, 3}

func TestGame(t *testing.T) {
	g, now := &Game{}, time.Now()
	if (*Game)(nil).tail(now) != "" || g.tail(now) != "" {
		t.Error("sin juego no se dice nada")
	}
	for _, b := range [][]byte{nil, gamePacket[:13], append([]byte("C18J\x02"), gamePacket[5:]...), append([]byte{}, append(gamePacket, 0)...)} {
		if g.set(b, now); g.tail(now) != "" {
			t.Error("aceptó", b)
		}
	}
	g.set(gamePacket, now)
	if got := g.tail(now.Add(gameLost)); got != "J"+string(gamePacket[5:]) { // los mismos bytes que lee GameTest.kt
		t.Errorf("%q", got)
	}
	if g.tail(now.Add(gameLost+time.Millisecond)) != "" {
		t.Error("el juego se cerró")
	}
}

// El teléfono recibe el estado del juego con la confirmación, y los cambios sin esperar la siguiente.
// Las apps de la versión 1 a la 3 no lo reciben.
func TestPhoneHearsGame(t *testing.T) {
	conn, err := net.ListenUDP("udp4", &net.UDPAddr{IP: net.IPv4(127, 0, 0, 1)})
	if err != nil {
		t.Fatal(err)
	}
	ctx, stop := context.WithCancel(context.Background())
	g, done := &Game{}, make(chan error)
	g.set(gamePacket, time.Now())
	go func() { done <- serve(ctx, conn, &Session{pad: &fake{}, game: g}, func(string) {}) }()
	defer func() { stop(); <-done; conn.Close() }()
	dial := func() *net.UDPConn {
		c, err := net.DialUDP("udp4", nil, conn.LocalAddr().(*net.UDPAddr))
		if err != nil {
			t.Fatal(err)
		}
		return c
	}
	buf := make([]byte, 64)
	hear := func(c *net.UDPConn, wait time.Duration) string {
		c.SetReadDeadline(time.Now().Add(wait))
		n, _ := c.Read(buf)
		return string(buf[:n])
	}
	old := dial()
	old.Write(pkt(1, 0, 0))
	if got := hear(old, time.Second); got != "C18OK" {
		t.Errorf("app anterior: %q", got)
	}
	old.Close()
	time.Sleep(timeout + 200*time.Millisecond)
	c := dial()
	defer c.Close()
	send := func(seq byte) {
		b := pkt5(32768, 540, 0)
		b[7] = seq
		c.Write(b)
	}
	send(1)
	if got := hear(c, time.Second); got != "C18OK@J"+string(gamePacket[5:]) {
		t.Errorf("%q", got)
	}
	send(2)
	if got := hear(c, 50*time.Millisecond); got != "" {
		t.Errorf("no cambió nada: %q", got)
	}
	g.set(append(gamePacket[:13:13], 4), time.Now())
	send(3)
	if got := hear(c, 100*time.Millisecond); len(got) != 16 || got[15] != 4 {
		t.Errorf("el cambio no llegó en seguida: %q", got)
	}
}
