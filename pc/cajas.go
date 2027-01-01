package main

import (
	"fmt"
	"slices"
	"strings"
)

// group es una columna de la placa: su título y cuántas marchas lleva.
type group struct {
	title string
	count int
}

// model es una caja que sube y baja marcha por marcha.
type model struct {
	brand, number    string
	forward, reverse []string
	groups           []group
}

func (m *model) id() string { return m.brand + " " + m.number }

// models son los modelos de las cajas 1 y 6, en el mismo orden que Gearbox.kt: el
// paquete lleva su lugar en la lista, desde 1.
var models = map[uint8][]model{sequential: raidens(), other: others()}

// hSteps son las marchas en modo secuencial de las cajas en H: adelante y reversa.
var hSteps = map[uint8][2][]string{
	eaton10: {strings.Fields("1 2 3 4 5 6 7 8 9 10"), {"RL", "RH"}},
	eaton13: {strings.Fields("L 1 2 3 4 5L 5H 6L 6H 7L 7H 8L 8H"), {"RL", "RH"}},
	eaton18: {strings.Fields("LL LH 1L 1H 2L 2H 3L 3H 4L 4H 5L 5H 6L 6H 7L 7H 8L 8H"), {"R1L", "R1H", "R2L", "R2H"}},
}

func raidens() (out []model) {
	for _, g := range []struct {
		name, reverses int
		ranges         []int // marchas de cada rango de la H
	}{{5, 1, []int{6}}, {6, 2, []int{6}}, {10, 1, []int{5, 5}}, {12, 2, []int{6, 6}}, {13, 1, []int{7, 6}},
		{15, 1, []int{5, 5, 5}}, {18, 1, []int{6, 6, 6}}, {21, 2, []int{7, 7, 7}}, {22, 1, []int{8, 7, 7}}} {
		m := model{brand: "RAIDEN", number: fmt.Sprint(g.name), reverse: []string{"R"}}
		if g.reverses == 2 {
			m.reverse = []string{"RL", "RH"}
		}
		titles := [][]string{{"MARCHAS"}, {"BAJAS", "ALTAS"}, {"BAJAS", "MEDIAS", "ALTAS"}}[len(g.ranges)-1]
		for i, n := range g.ranges {
			m.groups = append(m.groups, group{titles[i], n})
			for range n {
				m.forward = append(m.forward, fmt.Sprintf("L%d", len(m.forward)+1))
			}
		}
		out = append(out, m)
	}
	return
}

// grid son las casillas de la H de una Raiden, primero la de arriba y luego la de abajo de
// cada columna. En cada una van sus marchas de arriba abajo, del rango alto al bajo; ""
// donde un rango no tiene marcha.
func (m *model) grid() (slots [][]string) {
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
		for _, g := range m.groups {
			name := ""
			if i < g.count {
				name = m.forward[at+i]
			}
			names = append([]string{name}, names...)
			at += g.count
		}
		slots = append(slots, names)
	}
	return
}

func others() []model {
	eaton := func(number, forward, reverse string, g ...group) model {
		return model{"EATON", number, strings.Fields(forward), strings.Fields(reverse), g}
	}
	out := []model{
		eaton("9", "L 1 2 3 4 5 6 7 8", "RL RH", group{"BAJAS", 5}, group{"ALTAS", 4}),
		eaton("11", "LL1 L LL2 1 2 3 4 5 6 7 8", "R1 R2 R3", group{"LENTAS", 3}, group{"BAJAS", 4}, group{"ALTAS", 4}),
		eaton("15", "DR1 DR2 DR3 1 DR4 2 DR5 3 4 5 6 7 8 9 10", "RDR RL RH", group{"BAJAS", 5}, group{"MEDIAS", 5}, group{"ALTAS", 5}),
	}
	for _, n := range []int{5, 6, 10, 12} {
		m := model{brand: "MAXITORQUE", number: fmt.Sprint(n), reverse: strings.Fields("R1 R2 R3 R4 R5"), groups: []group{{"BAJAS", n / 2}, {"ALTAS", n / 2}}}
		if n == 5 {
			m.reverse, m.groups = []string{"R"}, []group{{"MARCHAS", 5}}
		}
		for i := range n {
			m.forward = append(m.forward, fmt.Sprint(i+1))
		}
		out = append(out, m)
	}
	return out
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
	if m := modelOf(box, n); m != nil {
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
	eaton18: append([]string{"R·L", "R·H", "LO·L", "LO·H"}, hSteps[eaton18][0][2:]...),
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
