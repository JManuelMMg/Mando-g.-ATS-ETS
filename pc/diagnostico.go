package main

import (
	"fmt"
	"strings"
)

// El diagnóstico pide unos movimientos y compara, en cada paso, lo que mandó el
// teléfono, lo que Windows lee de vJoy y si el mouse se movió solo.

type step struct {
	ask     string
	seconds int
}

var steps = []step{
	{"Suelta todo y no toques el mouse", 4},
	{"Pisa el GAS a fondo y mantenlo", 4},
	{"Suelta el gas y pisa el FRENO a fondo", 4},
	{"Suelta el freno, pon 1ª y mantén girado el volante", 4},
}

// reading es lo que se vio en un paso, tomado al final, cuando ya se hizo el movimiento.
type reading struct {
	Phone  bool
	Sent   [4]int // X, Y, Z y Rx en por ciento, según el teléfono
	Win    [4]int // lo mismo, según Windows
	Btn    uint32 // botones según el teléfono
	WinBtn uint32
	Mouse  int // píxeles que se movió solo el mouse; negativo es hacia arriba
}

// facts es lo que se sabe del resto del equipo.
type facts struct {
	Found    bool // Windows ve el mando vJoy
	Programs []string
	Controls []string // líneas de controls.sii que tocan al mando
	Log      []string // líneas de game.log.txt que tocan al mando
}

// conclude dice en palabras qué tramo falla.
func conclude(r []reading, f facts) (out []string) {
	say := func(s string, a ...any) { out = append(out, fmt.Sprintf(s, a...)) }
	if !r[0].Phone {
		say("FALLA: el teléfono no estaba conectado. Conéctalo y repite.")
		return
	}
	if r[1].Sent[1] < 80 || r[2].Sent[2] < 80 {
		say("INCOMPLETO: no se pisó a fondo el gas o el freno en su paso. Repite siguiendo los avisos.")
	} else {
		say("BIEN: el programa recibe el gas y el freno del teléfono.")
	}
	if !f.Found {
		say("FALLA: Windows no ve el mando vJoy.")
	} else {
		bad := false
		for i, x := range r {
			for a, name := range []string{"volante (X)", "gas (Y)", "freno (Z)"} {
				if d := x.Sent[a] - x.Win[a]; d > 10 || d < -10 {
					say("FALLA: en el paso %d el %s iba en %d%% y Windows leyó %d%%.", i+1, name, x.Sent[a], x.Win[a])
					bad = true
				}
			}
			if x.Btn != x.WinBtn {
				say("FALLA: en el paso %d los botones no coinciden con los que lee Windows.", i+1)
				bad = true
			}
		}
		if !bad {
			say("BIEN: Windows recibe de vJoy lo mismo que manda el teléfono. Si el camión no responde, falta ajustarlo en el juego.")
		}
	}
	rest, gas := r[0].Mouse, r[1].Mouse
	switch {
	case rest < -20 && gas > 20:
		say("FALLA: algo usa el gas como palanca del mouse: suelto lo sube y pisado lo baja.")
	case rest < -20:
		say("FALLA: el mouse sube solo con todo suelto.")
	case rest > 20 || gas < -20 || gas > 20:
		say("AVISO: el mouse se movió (%d y %d píxeles). Repite sin tocarlo.", rest, gas)
	default:
		say("BIEN: el mouse no se movió solo.")
	}
	for _, p := range f.Programs {
		say("ABIERTO: %s", p)
	}
	if len(f.Controls) == 0 {
		say("AVISO: no encontré los controles guardados de ATS.")
	}
	return
}

func report(r []reading, f facts) string {
	var b strings.Builder
	b.WriteString("CABINA 18 - DIAGNÓSTICO\r\n\r\n")
	for _, l := range conclude(r, f) {
		b.WriteString("- " + l + "\r\n")
	}
	b.WriteString("\r\nPASOS (X volante, Y gas, Z freno, Rx embrague, en %)\r\n")
	for i, x := range r {
		fmt.Fprintf(&b, "%d. %s\r\n   teléfono %v botones %032b\r\n   Windows  %v botones %032b\r\n   mouse %+d\r\n", i+1, steps[i].ask, x.Sent, x.Btn, x.Win, x.WinBtn, x.Mouse)
	}
	for _, s := range []struct {
		name  string
		lines []string
	}{{"CONTROLES DE ATS", f.Controls}, {"REGISTRO DE ATS", f.Log}} {
		fmt.Fprintf(&b, "\r\n%s\r\n", s.name)
		for _, l := range s.lines {
			b.WriteString(l + "\r\n")
		}
	}
	return b.String()
}

// grep deja las líneas que contienen alguna de las palabras, hasta un máximo.
func grep(text string, limit int, words ...string) (out []string) {
	for _, l := range strings.Split(text, "\n") {
		low := strings.ToLower(l)
		for _, w := range words {
			if strings.Contains(low, w) {
				out = append(out, strings.TrimSpace(l))
				break
			}
		}
		if len(out) == limit {
			break
		}
	}
	return
}

func (p *Panel) setNote(s string) { p.mu.Lock(); p.note = s; p.mu.Unlock() }
