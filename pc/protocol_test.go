package main

import (
	"context"
	"encoding/binary"
	"net"
	"testing"
	"time"
)

type fake struct {
	got      []State
	fail     error // lo que devuelve Apply
	released int
	late     bool // llegó un estado después de liberar
}

func (f *fake) Apply(s State) error {
	f.got = append(f.got, s)
	f.late = f.late || f.released > 0
	return f.fail
}
func (f *fake) Buttons() int   { return 64 }
func (f *fake) Release() error { f.released++; return nil }
func (f *fake) last() State    { return f.got[len(f.got)-1] }

func pkt(seq uint32, gas uint16, buttons uint32) []byte {
	b := append([]byte("C18"), 1)
	b = binary.BigEndian.AppendUint32(b, seq)
	for _, v := range []uint16{32768, gas, 0, 0} {
		b = binary.BigEndian.AppendUint16(b, v)
	}
	return binary.BigEndian.AppendUint32(b, buttons)
}

// Los mismos bytes que comprueba la prueba de la app.
func TestMatchesPhoneBytes(t *testing.T) {
	s, err := decode([]byte{67, 49, 56, 1, 0, 0, 1, 2, 128, 0, 255, 255, 0, 0, 128, 0, 128, 0, 0, 1})
	if want := (State{Seq: 258, Wheel: 32768, Gas: 65535, Clutch: 32768, Buttons: bits(1, 32), Box: eaton18, Gear: "R·L"}); err != nil || s != want {
		t.Fatal(s, err)
	}
	if a := axisValues(s); a != [4]uintptr{16385, 32768, 16384, 24576} {
		t.Fatal(a)
	}
	if a := axisValues(neutral); a != [4]uintptr{16385, 16384, 16384, 16384} {
		t.Fatal("sueltos, los pedales van en el centro:", a)
	}
	if a := axisValues(State{Gas: 65535, Brake: 65535, Clutch: 65535}); a != [4]uintptr{1, 32768, 32768, 32768} {
		t.Fatal(a)
	}
}

func TestGarbageOldAndRestart(t *testing.T) {
	f := &fake{}
	s := &Session{pad: f}
	now := time.Now()
	for _, b := range [][]byte{nil, []byte("hola"), pkt(1, 1, 1)[:19], append(pkt(1, 1, 1), 0)} {
		s.Packet("a", b, now)
	}
	if len(f.got) != 0 || s.phone != "" {
		t.Fatal("aceptó basura")
	}
	s.Packet("a", pkt(5000, 10, 0), now)
	s.Packet("a", pkt(4999, 99, 0), now)
	s.Packet("a", pkt(5000, 99, 0), now)
	if len(f.got) != 1 {
		t.Fatal("aceptó un paquete viejo")
	}
	s.Packet("a", pkt(0, 20, 0), now)
	if f.last().Gas != 20 {
		t.Fatal("no aceptó la app reiniciada")
	}
}

func TestOnePhoneAndTimeout(t *testing.T) {
	f := &fake{}
	s := &Session{pad: f}
	now := time.Now()
	if ack, _ := s.Packet("a", pkt(1, 65535, 7), now); !ack {
		t.Fatal("sin confirmación")
	}
	s.Packet("b", pkt(1, 5, 0), now)
	if f.last().Gas != 65535 {
		t.Fatal("obedeció a otro teléfono")
	}
	if lost, _ := s.Tick(now.Add(499 * time.Millisecond)); lost {
		t.Fatal("cortó antes")
	}
	if lost, _ := s.Tick(now.Add(501 * time.Millisecond)); !lost || f.last() != neutral {
		t.Fatal("no soltó los controles")
	}
	s.Packet("b", pkt(1, 5, 0), now.Add(time.Second))
	if f.last().Gas != 5 {
		t.Fatal("no aceptó el segundo teléfono")
	}
}

func TestOverNetwork(t *testing.T) {
	srv, err := net.ListenUDP("udp4", &net.UDPAddr{IP: net.IPv4(127, 0, 0, 1)})
	if err != nil {
		t.Fatal(err)
	}
	f := &fake{}
	done := make(chan struct{})
	go func() { serve(context.Background(), srv, &Session{pad: f}, func(string) {}); close(done) }()
	c, _ := net.DialUDP("udp4", nil, srv.LocalAddr().(*net.UDPAddr))
	ask := func(b []byte) string {
		c.Write(b)
		c.SetReadDeadline(time.Now().Add(time.Second))
		r := make([]byte, 64)
		n, err := c.Read(r)
		if err != nil {
			t.Fatal(err)
		}
		return string(r[:n])
	}
	if r := ask([]byte("C18?")); r != "C18!" {
		t.Fatal(r)
	}
	if r := ask(pkt(1, 40000, 4)); r != "C18OK" {
		t.Fatal(r)
	}
	time.Sleep(750 * time.Millisecond)
	srv.Close()
	<-done
	if f.got[0].Buttons != bits(3) || f.last() != neutral {
		t.Fatal(f.got)
	}
}
