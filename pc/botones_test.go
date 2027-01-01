package main

import (
	"bytes"
	"context"
	"encoding/binary"
	"net"
	"testing"
	"time"
)

// pkt4 arma un paquete versión 4 con la Eaton 18 en neutral.
func pkt4(seq uint32, pressed, on mask) []byte {
	b := pkt(seq, 0, pressed[0])
	b[3] = 4
	for _, w := range pressed[1:] {
		b = binary.BigEndian.AppendUint32(b, w)
	}
	for _, w := range on {
		b = binary.BigEndian.AppendUint32(b, w)
	}
	return append(b, 5, 0, 0, 0, 0, 0, 0, 'N', 0, 0, 0)
}

// Los mismos bytes que comprueba ButtonsTest.kt.
func TestVersion4Bytes(t *testing.T) {
	s, err := decode([]byte{67, 49, 56, 4, 0, 0, 1, 2, 128, 0, 255, 255, 0, 0, 128, 0,
		64, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 2, 128, 0, 0, 0,
		0, 0, 16, 0, 0, 0, 0, 64, 0, 0, 0, 0, 0, 0, 0, 0,
		1, 8, 1, 3, 5, 2, 1, 76, 50, 49, 0})
	want := State{Seq: 258, Wheel: 32768, Gas: 65535, Clutch: 32768, Buttons: bits(31, 33, 66, 128), Box: sequential, Model: 8, Sequential: true, Gear: "L21",
		Full: true, On: bits(13, 39), Retarder: 3, MaxRet: 5, Page: 2, EngineBrake: 1}
	if err != nil || s != want {
		t.Fatalf("%+v %v", s, err)
	}
}

// Cada botón, del 1 al 128, llega solo y con su número.
func TestEveryButtonArrives(t *testing.T) {
	for b := 1; b <= maxButtons; b++ {
		s, err := decode(pkt4(1, bits(b), mask{}))
		if err != nil || s.Buttons != bits(b) || !s.Buttons.has(b) {
			t.Fatalf("botón %d: llegó %s %v", b, s.Buttons, err)
		}
	}
	if bits(1, 32, 33, 128).String() != "1 32 33 128" || (mask{}).String() != "-" || (mask{}).has(0) || (mask{}).has(129) {
		t.Fatal(bits(1, 32, 33, 128))
	}
}

func TestVersion4RejectsGarbage(t *testing.T) {
	ok := pkt4(1, mask{}, mask{})
	with := func(i int, v byte) []byte { b := bytes.Clone(ok); b[i] = v; return b }
	for name, b := range map[string][]byte{
		"corto": ok[:58], "largo": append(bytes.Clone(ok), 0), "caja 7": with(48, 7), "modelo en una H": with(49, 1), "modo 2": with(50, 2),
		"nivel sin retardador": with(51, 1), "11 niveles": with(52, 11), "página 6": with(53, 6), "freno de motor 4": with(54, 4), "sin marcha": with(55, 0),
	} {
		if s, err := decode(b); err == nil {
			t.Errorf("%s: aceptó %+v", name, s)
		}
	}
	if _, err := decode(ok); err != nil {
		t.Fatal(err)
	}
}

// A la app nueva se le dice cuántos botones hay; las anteriores reciben lo de siempre.
func TestReplyTellsButtons(t *testing.T) {
	srv, err := net.ListenUDP("udp4", &net.UDPAddr{IP: net.IPv4(127, 0, 0, 1)})
	if err != nil {
		t.Fatal(err)
	}
	ctx, stop := context.WithCancel(context.Background())
	done := make(chan struct{})
	go func() { serve(ctx, srv, &Session{pad: &fake{}}, func(string) {}); close(done) }()
	defer func() { stop(); <-done; srv.Close() }()
	c, _ := net.DialUDP("udp4", nil, srv.LocalAddr().(*net.UDPAddr))
	defer c.Close()
	for i, want := range []string{"C18OK\x40", "C18OK", "C18OK", "C18OK"} {
		if i > 0 {
			time.Sleep(ackEvery + 20*time.Millisecond)
		}
		c.Write([][]byte{pkt4(10, mask{}, mask{}), pkt3(1011, 0, 1, 8, 0, "N"), pkt2(2012, 0, 1, "L21"), pkt(3013, 0, 0)}[i])
		c.SetReadDeadline(time.Now().Add(time.Second))
		r := make([]byte, 64)
		if n, err := c.Read(r); err != nil || string(r[:n]) != want {
			t.Fatalf("%d: %q %v", i, r[:n], err)
		}
	}
}

// Lo encendido en el teléfono se queda en la ventana; los toques se apagan solos.
func TestPanelKeepsPhoneLights(t *testing.T) {
	p, now := &Panel{}, time.Now()
	s, _ := decode(pkt4(1, bits(41), bits(39)))
	p.set(s, now)
	if v := p.View(now); !v.Full || v.Lit != bits(41) || v.On != bits(39) {
		t.Fatalf("%+v", v)
	}
	p.set(neutral, now)
	if v := p.View(now.Add(time.Second)); v.Lit != (mask{}) || v.On != bits(39) {
		t.Fatalf("%+v", v)
	}
	s, _ = decode(pkt3(2, 0, 1, 8, 0, "N")) // una app anterior no dice qué tiene encendido
	p.set(s, now)
	if v := p.View(now); v.Full || v.On != (mask{}) {
		t.Fatalf("%+v", v)
	}
}
