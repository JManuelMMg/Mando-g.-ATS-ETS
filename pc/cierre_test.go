package main

import (
	"context"
	"errors"
	"net"
	"testing"
	"time"
)

// El teléfono sigue mandando gas y botones antes, durante y después del cierre.
func TestCloseReleasesEverything(t *testing.T) {
	srv, err := net.ListenUDP("udp4", &net.UDPAddr{IP: net.IPv4(127, 0, 0, 1)})
	if err != nil {
		t.Fatal(err)
	}
	defer srv.Close()
	c, err := net.DialUDP("udp4", nil, srv.LocalAddr().(*net.UDPAddr))
	if err != nil {
		t.Fatal(err)
	}
	defer c.Close()
	quit, sent := make(chan struct{}), make(chan struct{})
	go func() {
		defer close(sent)
		for seq := uint32(1); ; seq++ {
			select {
			case <-quit:
				return
			case <-time.After(time.Millisecond):
				c.Write(pkt(seq, 65535, 7))
			}
		}
	}()
	f := &fake{}
	ctx, stop := context.WithCancel(context.Background())
	done := make(chan error, 1)
	go func() {
		done <- serve(ctx, srv, &Session{pad: f}, func(string) { time.AfterFunc(50*time.Millisecond, stop) })
	}()
	select {
	case err = <-done:
	case <-time.After(2 * time.Second):
		t.Fatal("no se detuvo")
	}
	n := len(f.got)
	time.Sleep(50 * time.Millisecond)
	close(quit)
	<-sent
	if err != nil {
		t.Fatal(err)
	}
	if n < 2 || f.got[n-2].Gas != 65535 || f.got[n-2].Buttons != bits(1, 2, 3) {
		t.Fatal("la prueba no llegó a pisar el gas y los botones")
	}
	if f.last() != neutral || f.released != 1 {
		t.Fatalf("quedó pisado: %+v, liberado %d veces", f.last(), f.released)
	}
	if len(f.got) != n || f.late {
		t.Fatal("llegó un estado después de soltar")
	}
}

// Si el mando falla a mitad de camino, también se suelta.
func TestErrorReleasesEverything(t *testing.T) {
	srv, err := net.ListenUDP("udp4", &net.UDPAddr{IP: net.IPv4(127, 0, 0, 1)})
	if err != nil {
		t.Fatal(err)
	}
	defer srv.Close()
	c, err := net.DialUDP("udp4", nil, srv.LocalAddr().(*net.UDPAddr))
	if err != nil {
		t.Fatal(err)
	}
	defer c.Close()
	c.Write(pkt(1, 65535, 7))
	broken := errors.New("mando roto")
	f := &fake{fail: broken}
	ctx, stop := context.WithTimeout(context.Background(), 2*time.Second)
	defer stop()
	if err := serve(ctx, srv, &Session{pad: f}, func(string) {}); !errors.Is(err, broken) {
		t.Fatal(err)
	}
	if f.last() != neutral || f.released != 1 || f.late {
		t.Fatalf("quedó pisado: %+v, liberado %d veces", f.last(), f.released)
	}
}
