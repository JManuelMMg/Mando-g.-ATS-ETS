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
	{"Suelta el freno y pisa el EMBRAGUE a fondo", 4},
	{"Suéltalo, pon 1ª y mantén girado el volante", 4},
	{"Suelta todo: el programa desconecta el teléfono", 4},
}

// reading es lo que se vio en un paso, tomado al final, cuando ya se hizo el movimiento.
type reading struct {
	Phone  bool
	Sent   [4]int // X, Y, Z y Rx en por ciento, según el teléfono
	Win    [4]int // posición de los mismos ejes, según Windows
	Btn    mask   // botones según el teléfono
	WinBtn uint32 // los primeros 32, que son los que Windows deja leer por aquí
	Pov    int    // cruceta según Windows, en centésimas de grado; 65535 es suelta
	Mouse  int    // píxeles que se movió solo el mouse; negativo es hacia arriba
}

// expected es dónde debe ver Windows cada eje, en por ciento de su recorrido: los pedales
// salen del centro, así que sueltos van en 50 y a fondo en 100.
func (r reading) expected() [4]int {
	half := func(v int) int { return 50 + (v+1)/2 }
	return [4]int{r.Sent[0], half(r.Sent[1]), half(r.Sent[2]), half(r.Sent[3])}
}

// facts es lo que se sabe del resto del equipo.
type facts struct {
	Found    bool // Windows ve el mando vJoy
	Povs     int  // crucetas que tiene vJoy
	Programs []string
	Joys     []string // todos los mandos que ve Windows y sus valores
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
	if r[1].Sent[1] < 80 || r[2].Sent[2] < 80 || r[3].Sent[3] < 80 {
		say("INCOMPLETO: no se pisó a fondo el gas, el freno o el embrague en su paso. Repite siguiendo los avisos.")
	} else {
		say("BIEN: el programa recibe los pedales del teléfono.")
	}
	if !f.Found {
		say("FALLA: Windows no ve el mando vJoy.")
	} else {
		bad := false
		for i, x := range r {
			want := x.expected()
			for a, name := range []string{"volante (X)", "gas (Y)", "freno (Z)", "embrague (Rx)"} {
				if d := want[a] - x.Win[a]; d > 10 || d < -10 {
					say("FALLA: en el paso %d el %s debía verse en %d%% y Windows leyó %d%%.", i+1, name, want[a], x.Win[a])
					bad = true
				}
			}
			if x.Btn[0] != x.WinBtn {
				say("FALLA: en el paso %d los botones no coinciden con los que lee Windows.", i+1)
				bad = true
			}
		}
		if !bad {
			say("BIEN: Windows recibe de vJoy lo mismo que manda el teléfono. Si el camión no responde, falta ajustarlo en el juego.")
		}
	}
	// Sin cruceta, Windows puede informar 0, que no es "arriba" sino nada.
	if f.Found && f.Povs > 0 && r[0].Pov != 65535 {
		say("FALLA: la cruceta (POV) de vJoy está empujada en %d° sin tocarla.", r[0].Pov/100)
	}
	out = append(out, aboutMouse(r))
	for _, p := range f.Programs {
		say("ABIERTO: %s", p)
	}
	if len(f.Controls) == 0 {
		say("AVISO: no encontré los controles guardados de ATS.")
	}
	return
}

// aboutMouse busca qué mueve el mouse. El último paso, sin teléfono y con los cuatro ejes
// en el centro, decide si es nuestro mando.
func aboutMouse(r []reading) string {
	moves := func(i int) bool { return r[i].Mouse < -20 || r[i].Mouse > 20 }
	last := len(r) - 1
	if !moves(0) {
		return "BIEN: el mouse no se movió con todo suelto."
	}
	if moves(last) {
		return "FALLA: el mouse se mueve aunque los ejes de vJoy estén en el centro. Lo mueve otro mando o programa, no Cabina 18."
	}
	s := "FALLA: el mouse se mueve por lo que manda el teléfono: al desconectarlo se detuvo."
	for i, name := range []string{"gas (Y)", "freno (Z)", "embrague (Rx)"} {
		if d := r[i+1].Mouse - r[0].Mouse; d < -40 || d > 40 {
			s += " Cambia con el " + name + "."
		}
	}
	return s
}

func report(r []reading, f facts) string {
	var b strings.Builder
	b.WriteString("CABINA 18 - DIAGNÓSTICO\r\n\r\n")
	for _, l := range conclude(r, f) {
		b.WriteString("- " + l + "\r\n")
	}
	b.WriteString("\r\nPASOS (X volante, Y gas, Z freno, Rx embrague, en %)\r\nEn Windows los pedales salen del centro: suelto es 50 y a fondo 100. De los botones solo deja leer los primeros 32.\r\n")
	pov := func(v int) string {
		if f.Povs == 0 {
			return "no tiene"
		}
		return fmt.Sprint(v)
	}
	for i, x := range r {
		fmt.Fprintf(&b, "%d. %s\r\n   teléfono %v botones %s\r\n   Windows  %v botones %s\r\n   cruceta %s, mouse %+d\r\n", i+1, steps[i].ask, x.Sent, x.Btn, x.Win, mask{x.WinBtn}, pov(x.Pov), x.Mouse)
	}
	for _, s := range []struct {
		name  string
		lines []string
	}{{"MANDOS QUE VE WINDOWS", f.Joys}, {"CONTROLES DE ATS", f.Controls}, {"REGISTRO DE ATS", f.Log}} {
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
