package main

import (
	"slices"
	"strings"
)

// hSteps son las marchas en modo secuencial de las cajas en H: adelante y reversa.
var hSteps = map[uint8][2][]string{
	eaton10: {strings.Fields("1 2 3 4 5 6 7 8 9 10"), {"RL", "RH"}},
	eaton13: {strings.Fields("L 1 2 3 4 5L 5H 6L 6H 7L 7H 8L 8H"), {"RL", "RH"}},
	eaton18: {strings.Fields("LL LH 1L 1H 2L 2H 3L 3H 4L 4H 5L 5H 6L 6H 7L 7H 8L 8H"), {"R1L", "R1H", "R2L", "R2H"}},
}

// splits dice si la H va como la de la Eaton 18: pares de marchas que divide el splitter, y rango LO o HI.
func (m *model) splits() bool {
	return !m.automatic && (m.brand == "RAIDEN" || m.brand == "EATON" && slices.Contains([]string{"9", "11", "15"}, m.number))
}

// pairs son las casillas de una Raiden o una Eaton 9, 11 o 15 con el splitter en L o en H, repartidas como en Gearbox.kt.
// La que sobra de un número impar no tiene par: es la misma en L y en H.
func (m *model) pairs(high bool) (slots [][]string) {
	n, raiden, half := len(m.forward), m.brand == "RAIDEN", 0
	if high {
		half = 1
	}
	low := n
	if p := (n + 1) / 2; !raiden { // HI son las ALTAS de la Eaton
		low = n - m.groups[len(m.groups)-1].count
	} else if p > 3 {
		low = (p + 1) / 2 * 2
	}
	var lo, hi []string
	first := 0
	if !raiden && low%2 == 1 {
		lo, first = append(lo, m.forward[0]), 1
	}
	for i := first; i < low; i += 2 {
		lo = append(lo, m.forward[min(i+half, low-1)])
	}
	for i := low; i < n; i += 2 {
		hi = append(hi, m.forward[min(i+half, n-1)])
	}
	back := slices.Clone(m.reverse)
	slices.Reverse(back)
	switch {
	case hi == nil:
		back = []string{m.reverse[min(half, len(m.reverse)-1)]}
	case len(back) == 3: // LO da las dos lentas según el splitter y HI la rápida
		back = []string{back[0], m.reverse[half]}
	}
	slots = [][]string{back}
	gap := 0
	if !raiden {
		gap = len(lo) - len(hi)
	}
	for i, l := range lo {
		switch k := i - gap; {
		case hi == nil:
			slots = append(slots, []string{l})
		case k >= 0 && k < len(hi):
			slots = append(slots, []string{hi[k], l})
		default:
			slots = append(slots, []string{"", l})
		}
	}
	return
}

// grid son las casillas de la H de varios rangos, primero la de arriba y luego la de abajo de
// cada columna. En cada una van sus marchas de arriba abajo, del rango alto al bajo; ""
// donde un rango no tiene marcha.
func (m *model) grid(high bool) (slots [][]string) {
	if m.splits() {
		return m.pairs(high)
	}
	if len(m.groups) == 1 && len(m.reverse) == 2 { // sin rango, cada reversa tiene su casilla
		slots = [][]string{{m.reverse[1]}, {m.reverse[0]}}
	} else {
		all := slices.Clone(m.reverse)
		slices.Reverse(all)
		slots = [][]string{all}
	}
	most := 0
	for _, g := range m.groups {
		most = max(most, g.count)
	}
	for i := range most {
		var names []string
		at := 0
		for n, g := range m.groups {
			name, k := "", i
			if m.brand == "EATON" && n > 0 { // en la Eaton 8LL la 5 comparte casilla con la 1
				k -= most - g.count
			}
			if k >= 0 && k < g.count {
				name = m.forward[at+k]
			}
			names = append([]string{name}, names...)
			at += g.count
		}
		slots = append(slots, names)
	}
	return
}

func isH(box uint8) bool { return box >= eaton10 && box <= eaton18 }

// modelOf da el modelo que mandó el teléfono, o nil si no lo dijo (versiones 1 y 2).
func modelOf(box, n uint8) *model {
	if l := models[box]; n >= 1 && int(n) <= len(l) {
		return &l[n-1]
	}
	return nil
}

// validGear dice si esa marcha existe en la caja, el modelo y el modo.
func validGear(box, n uint8, seq bool, g string) bool {
	if g == "N" {
		return true
	}
	if m := modelOf(box, n); m != nil && box != automatic { // la automática no dice la suya
		return slices.Contains(m.forward, g) || slices.Contains(m.reverse, g)
	}
	switch {
	case box == automatic && seq:
		return g == "M"
	case box == automatic:
		return g == "R" || g == "D"
	case seq:
		return slices.Contains(hSteps[box][0], g) || slices.Contains(hSteps[box][1], g)
	}
	return slices.Contains(hGears[box], g)
}

// hGears son las marchas que puede mostrar cada caja en H en modo palanca.
var hGears = map[uint8][]string{
	eaton10: slices.Concat(hSteps[eaton10][0], hSteps[eaton10][1]),
	eaton13: slices.Concat(hSteps[eaton13][0], hSteps[eaton13][1]),
	eaton18: slices.Concat([]string{"R·L", "R·H", "LO·L", "LO·H"}, hSteps[eaton18][0][2:], hSteps[eaton18][1]), // R·L y R·H, de las apps hasta la 1.5
}

// place da la casilla de la H (1 a 6) y si es la mitad de rango alto; 0 si no está en ninguna.
func place(box uint8, g string) (slot int, high bool) {
	switch {
	case g == "" || g == "N" || g == "–":
		return 0, false
	case g[0] == 'R':
		return 1, strings.HasPrefix(g, "R2") || g == "RH"
	case g[0] == 'L':
		return 2, false
	}
	n := strings.TrimRight(g, "LH")
	for i, c := range cells[box] {
		if c[0] == n || c[1] == n {
			return i + 2, c[0] == n
		}
	}
	return 0, false
}
