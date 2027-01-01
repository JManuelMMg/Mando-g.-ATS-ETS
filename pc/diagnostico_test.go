package main

import (
	"strings"
	"testing"
)

func good() []reading {
	r := make([]reading, 4)
	for i := range r {
		r[i] = reading{Phone: true, Sent: [4]int{50, 0, 0, 0}}
	}
	r[1].Sent[1], r[2].Sent[2], r[3].Sent[0], r[3].Btn = 100, 100, 70, bits(3)
	for i := range r {
		r[i].Win, r[i].WinBtn = r[i].Sent, r[i].Btn
	}
	return r
}

func TestConclude(t *testing.T) {
	for _, c := range []struct {
		name string
		edit func(r []reading, f *facts)
		want string
	}{
		{"todo bien", func([]reading, *facts) {}, "falta ajustarlo en el juego"},
		{"sin teléfono", func(r []reading, _ *facts) { r[0].Phone = false }, "no estaba conectado"},
		{"no pisó", func(r []reading, _ *facts) { r[1].Sent[1] = 20 }, "INCOMPLETO"},
		{"sin vJoy", func(_ []reading, f *facts) { f.Found = false }, "no ve el mando"},
		{"freno perdido", func(r []reading, _ *facts) { r[2].Win[2] = 0 }, "paso 3 el freno (Z) iba en 100% y Windows leyó 0%"},
		{"botón perdido", func(r []reading, _ *facts) { r[3].WinBtn = 0 }, "paso 4 los botones"},
		{"mouse con el gas", func(r []reading, _ *facts) { r[0].Mouse, r[1].Mouse = -300, 250 }, "usa el gas como palanca del mouse"},
		{"mouse sube igual", func(r []reading, _ *facts) { r[0].Mouse, r[1].Mouse = -300, -300 }, "sube solo"},
	} {
		r, f := good(), facts{Found: true, Controls: []string{"x"}}
		c.edit(r, &f)
		got := strings.Join(conclude(r, f), "\n")
		if !strings.Contains(got, c.want) {
			t.Errorf("%s:\n%s", c.name, got)
		}
		if c.name == "todo bien" && strings.Contains(got, "FALLA") {
			t.Error(got)
		}
	}
}

func TestGrep(t *testing.T) {
	if g := grep("a\r\nInput JOY\r\nb\njoy2\njoy3", 2, "joy"); len(g) != 2 || g[0] != "Input JOY" {
		t.Fatal(g)
	}
}
