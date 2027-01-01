package main

import (
	"regexp"
	"strconv"
	"strings"
)

// group es una columna de la placa o un rango de la H: su título y cuántas marchas lleva.
type group struct {
	title string
	count int
}

// model es un modelo de caja. Las reversas van de la más lenta a la más rápida.
type model struct {
	brand, number    string
	forward, reverse []string
	groups           []group
	automatic        bool
}

func (m *model) id() string { return m.brand + " " + m.number }

// lever dice si en modo palanca se maneja con una H de varios rangos.
func (m *model) lever() bool {
	return !m.automatic && (m.brand == "RAIDEN" || m.brand == "EATON" || m.brand == "FULLER")
}

// short es el nombre que cabe en el botón de la cabina.
func (m *model) short() string {
	if !m.automatic {
		return m.number
	}
	name, _, _ := strings.Cut(m.number, " (")
	for _, w := range strings.Fields(name) {
		if strings.ContainsAny(w, "0123456789") {
			name = w
		}
	}
	return name
}

// heading es el segundo renglón de la placa en H.
func (m *model) heading() string {
	if _, err := strconv.Atoi(m.number); err == nil {
		return m.number + " VELOCIDADES"
	}
	return m.number
}

// models son los modelos de cada caja que los tiene; el paquete lleva su lugar en la lista, desde 1.
var models = func() map[uint8][]model {
	out := map[uint8][]model{}
	parts := strings.Split(table, "\n# ")[1:]
	for i, box := range []uint8{sequential, automatic, other} {
		for _, line := range strings.Split(strings.TrimSpace(parts[i]), "\n")[1:] {
			f := strings.Split(line, "|")
			m := model{brand: f[0], number: f[1], reverse: gearList(f[3]), automatic: box == automatic}
			var sizes []int
			for _, row := range strings.Split(f[2], "/") {
				g := gearList(row)
				m.forward = append(m.forward, g...)
				sizes = append(sizes, len(g))
			}
			for i, t := range titles(sizes) {
				m.groups = append(m.groups, group{t, sizes[i]})
			}
			out[box] = append(out[box], m)
		}
	}
	return out
}()

var gearRange = regexp.MustCompile(`^([A-Z]*)(\d+)-(\d+)$`)

// gearList lee "C 1-3" como C, 1, 2 y 3.
func gearList(s string) (out []string) {
	for _, w := range strings.Fields(s) {
		r := gearRange.FindStringSubmatch(w)
		if r == nil {
			out = append(out, w)
			continue
		}
		from, _ := strconv.Atoi(r[2])
		to, _ := strconv.Atoi(r[3])
		for n := from; n <= to; n++ {
			out = append(out, r[1]+strconv.Itoa(n))
		}
	}
	return
}

func titles(sizes []int) []string {
	switch {
	case len(sizes) == 1:
		return []string{"MARCHAS"}
	case len(sizes) == 2:
		return []string{"BAJAS", "ALTAS"}
	case sizes[0] < sizes[1]:
		return []string{"LENTAS", "BAJAS", "ALTAS"}
	}
	return []string{"BAJAS", "MEDIAS", "ALTAS"}
}

// table es la misma de Gearbox.kt (lo comprueba TestModelsMatchApp):
// marca|nombre|marchas, con "/" entre grupos|reversas|niveles de retardador|nota.
const table = `
# SECUENCIAL
RAIDEN|5|L1-6|R|0|
RAIDEN|6|L1-6|RL RH|0,5|La versión + RET lleva retardador.
RAIDEN|10|L1-5 / L6-10|R|0|
RAIDEN|12|L1-6 / L7-12|RL RH|0,5|La versión + RET lleva retardador.
RAIDEN|13|L1-7 / L8-13|R|0,5|La versión + RET lleva retardador.
RAIDEN|15|L1-5 / L6-10 / L11-15|R|0|
RAIDEN|18|L1-6 / L7-12 / L13-18|R|0|
RAIDEN|21|L1-7 / L8-14 / L15-21|RL RH|5,0|La versión + RET lleva retardador.
RAIDEN|22|L1-8 / L9-15 / L16-22|R|0|
RAIDEN|18 + RET|L1-7 / L8-14 / L15-20|R|5|
# AUTOMÁTICA
ALLISON|HT 740|1-4|R|0|
ALLISON|HT 750|1-5|R|0|
ALLISON|4000 / 4500|1-6|R|3,6|4500 R y 4500 RDS R: 3 niveles. Otras 4500 RDS y HS: 6.
ALLISON|4700 RDS|1-7|R1-2|3,6|4700 RDS R: 3 niveles. La otra versión: 6.
ALLISON|8|F1-6 / F7-8|R1-3|10|
ALLISON|TC10|1-6 / 7-10|R1-2|0|
ALLISON|12|F1-6 / F7-12|R1-2|10|
ALLISON|15|L1-6 / L7-12 / L13-15|R1-2|2|
ALLISON|16|L1-8 / L9-16|R1-2|2|
CATERPILLAR|CX31|1-6|R|3|
EATON|ULTRASHIFT 10|1-6 / 7-10|R1-2|0,3|La versión R lleva retardador.
EATON|ENDURANT 11|1-6 / 7-11|R1-2|0,3|La versión R lleva retardador.
EATON|ENDURANT 12|1-6 / 7-12|R1-2|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT VMS 11|1-6 / 7-11|R1-3|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT MHP 13|1-6 / 7-12 / 13|R1-3|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT LSE 16|1-8 / 9-16|R1-2|0,3|La versión R lleva retardador.
EATON|ULTRASHIFT 18|1-6 / 7-12 / 13-18|R1-4|0,3|La versión R lleva retardador.
EATON|ENDURANT XD 18|1-6 / 7-12 / 13-18|R1-3|0,3|La versión R lleva retardador.
EATON|ENDURANT XD PRO 18|1-6 / 7-12 / 13-18|R1-6|0,3|La versión R lleva retardador.
PACCAR|TX-12|1-6 / 7-12|R1-2|0|
DETROIT|DT12|1-6 / 7-12|R1-4|0|
MACK|mDRIVE 12|1-6 / 7-12|R1-2|0|
MACK|mDRIVE HD 13|1-6 / 7-12 / 13|R1-4|0|
MACK|mDRIVE HD 14|C1-2 1-5 / 6-12|RC R1-3|0|
VOLVO|I-SHIFT 12|1-6 / 7-12|R1-4|0,4|La versión R lleva retardador.
VOLVO|I-SHIFT 13|C 1-5 / 6-11 / 12|R1-4|0|
VOLVO|I-SHIFT 14|C1-2 1-5 / 6-12|R1-4|0,4|La versión R lleva retardador.
VOLVO|I-SHIFT 12 (2 REV.)|1-6 / 7-12|R1-2|2|
SCANIA|GA867|1-6|R|0,3|La versión R lleva retardador.
SCANIA|OPTICRUISE 12|1-6 / 7-12|R1-2|0,5|La versión R lleva retardador.
SCANIA|OPTICRUISE 14|1-7 / 8-14|R1-2|0,5|La versión R lleva retardador.
RAIDEN|DYNAMICPERFORM 12|1L 1H 2L 2H 3L 3H / 4L 4H 5L 5H 6L 6H|RLL RL RH RHH|0,3|2611 y 3021: con retardador. 2610 y 3020: sin él.
RAIDEN|DYNAMICPERFORM 16|1L 1H 2L 2H 3L 3H 4L 4H / 5L 5H 6L 6H 7L 7H 8L 8H|RLL RL RH RHH|0,3|3041: con retardador. 3040: sin él.
RAIDEN|FO-VXP 18|L 1L 1H 2L 2H 3L / 3H 4L 4H 5L 5H 6L / 6H 7L 7H 8L 9L 9H|RLL RL RH RHH|0|
# OTRAS
EATON|9|L 1-4 / 5-8|RL RH|0,3|La versión R lleva retardador.
EATON|11|LL1 L LL2 / 1-4 / 5-8|R1-3|0,3|La versión R lleva retardador.
EATON|15|DR1 DR2 DR3 1 DR4 / 2 DR5 3 4 5 / 6-10|RDR RL RH|0,3|La versión R lleva retardador.
MAXITORQUE|5|1-5|R|0|
MAXITORQUE|6|1-3 / 4-6|R1-5|0|
MAXITORQUE|10|1-5 / 6-10|R1-5|0|
MAXITORQUE|12|1-6 / 7-12|R1-5|0|
EATON|8LL|LL L / 1-4 / 5-8|R1-3|0,3|La versión R lleva retardador.
FULLER|RT 18|L1-6 / L7-12 / L13-18|R1-2|3|
MACK|T-306|1-3 / 4-6|R|0|
MACK|T-309|L 1-4 / 5-8|RL RH|0|
MACK|T-310|1-5 / 6-10|RL RH|0|
MACK|T-313|L 1-4 / 5L 5H 6L 6H / 7L 7H 8L 8H|RL RH|0|
MACK|T-318|LL LH 1L 1H 2L 2H / 3L 3H 4L 4H 5L 5H / 6L 6H 7L 7H 8L 8H|RLL RLH RHH|0|
`
