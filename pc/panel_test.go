package main

import (
	"errors"
	"testing"
	"time"
)

func bits(b ...int) (m uint32) {
	for _, n := range b {
		m |= 1 << (n - 1)
	}
	return
}

// Los mismos nombres de marcha que muestra la app.
func TestGearName(t *testing.T) {
	for _, c := range []struct {
		b    uint32
		want string
	}{
		{0, "N"}, {bits(7, 8), "N"}, {bits(1), "R·L"}, {bits(1, 8), "R·H"}, {bits(2), "LO·L"},
		{bits(3), "1L"}, {bits(6, 8), "4H"}, {bits(3, 7), "5L"}, {bits(6, 7, 8), "8H"},
	} {
		if g := gear(c.b); g != c.want {
			t.Errorf("%b: %s, esperaba %s", c.b, g, c.want)
		}
	}
}

func TestPanelFollowsPad(t *testing.T) {
	f, p, now := &fake{}, &Panel{}, time.Now()
	pad := panelPad{f, p}
	s := State{Wheel: 65535, Gas: 65535, Brake: 32768, Buttons: bits(3, 16)}
	if err := pad.Apply(s); err != nil || f.last() != s {
		t.Fatal("no llegó al mando", err)
	}
	v := p.View(now)
	if v.Wheel != 450 || v.Gas != 100 || v.Brake != 50 || v.Clutch != 0 || v.Gear != "1L" || v.Slot != 3 {
		t.Fatalf("%+v", v)
	}
	// Un toque dura 120 ms: la luz queda un poco más para que se alcance a ver.
	pad.Apply(neutral)
	if v = p.View(time.Now()); v.Lit != bits(16) || v.Gas != 0 || v.Wheel != 0 || v.Slot != 0 {
		t.Fatalf("%+v", v)
	}
	if v = p.View(time.Now().Add(time.Second)); v.Lit != 0 {
		t.Fatalf("la luz no se apagó: %b", v.Lit)
	}
}

// Si el mando no acepta el estado, el panel no debe mostrarlo como enviado.
func TestPanelIgnoresFailedApply(t *testing.T) {
	p := &Panel{}
	pad := panelPad{&fake{fail: errors.New("roto")}, p}
	if pad.Apply(State{Wheel: 32768, Gas: 65535}) == nil || p.View(time.Now()).Gas != 0 {
		t.Fatal("mostró un estado que no llegó")
	}
}
