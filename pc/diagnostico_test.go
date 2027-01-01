package main

import (
	"strings"
	"testing"
	"time"
)

func good() []reading {
	r := make([]reading, 6)
	for i := range r {
		r[i] = reading{Phone: true, Sent: [4]int{50, 0, 0, 0}}
	}
	r[1].Sent[1], r[2].Sent[2], r[3].Sent[3], r[4].Sent[0], r[4].Btn = 100, 100, 100, 70, bits(3)
	r[5] = reading{Sent: [4]int{50, 0, 0, 0}}
	for i := range r {
		r[i].Win, r[i].WinBtn, r[i].Pov = [4]int{r[i].Sent[0], 50 + r[i].Sent[1]/2, 50 + r[i].Sent[2]/2, 50 + r[i].Sent[3]/2}, r[i].Btn[0], 65535
	}
	return r
}

func mouse(r []reading, px ...int) {
	for i, v := range px {
		r[i].Mouse = v
	}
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
		{"freno perdido", func(r []reading, _ *facts) { r[2].Win[2] = 0 }, "paso 3 el freno (Z) debía verse en 100% y Windows leyó 0%"},
		{"pedal desde abajo", func(r []reading, _ *facts) { r[0].Win[1] = 0 }, "paso 1 el gas (Y) debía verse en 50% y Windows leyó 0%"},
		{"embrague perdido", func(r []reading, _ *facts) { r[3].Win[3] = 50 }, "paso 4 el embrague (Rx) debía verse en 100%"},
		{"botón perdido", func(r []reading, _ *facts) { r[4].WinBtn = 0 }, "paso 5 los botones"},
		{"cruceta arriba", func(r []reading, f *facts) { r[0].Pov, f.Povs = 0, 1 }, "cruceta (POV) de vJoy está empujada en 0°"},
		{"cruceta suelta", func(r []reading, f *facts) { f.Povs = 1 }, "falta ajustarlo en el juego"},
		{"vJoy sin cruceta", func(r []reading, _ *facts) { r[0].Pov = 0 }, "falta ajustarlo en el juego"},
		{"mouse por el freno", func(r []reading, _ *facts) { mouse(r, -300, -300, 250, -300, -300, 0) }, "al desconectarlo se detuvo. Cambia con el freno (Z)."},
		{"mouse ajeno", func(r []reading, _ *facts) { mouse(r, -300, -300, -300, -300, -300, -300) }, "otro mando o programa"},
	} {
		r, f := good(), facts{Found: true, Controls: []string{"x"}}
		c.edit(r, &f)
		got := strings.Join(conclude(r, f), "\n")
		if !strings.Contains(got, c.want) {
			t.Errorf("%s:\n%s", c.name, got)
		}
		if strings.Contains(c.want, "falta ajustarlo") && strings.Contains(got, "FALLA") {
			t.Error(got)
		}
	}
}

func TestGrep(t *testing.T) {
	if g := grep("a\r\nInput JOY\r\nb\njoy2\njoy3", 2, "joy"); len(g) != 2 || g[0] != "Input JOY" {
		t.Fatal(g)
	}
}

// El diagnóstico también compara los botones de subir y bajar marcha.
func TestSentIncludesShiftButtons(t *testing.T) {
	p := &Panel{}
	p.set(State{Wheel: 32768, Buttons: bits(31, 32)}, time.Now())
	if _, _, b := p.sent(); b != bits(31, 32) {
		t.Fatalf("%s", b)
	}
}
