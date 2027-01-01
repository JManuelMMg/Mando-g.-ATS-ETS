package main

import (
	"bytes"
	"fmt"
	"image/png"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"testing"
	"time"
)

func pkt2(seq uint32, buttons uint32, box byte, gear string) []byte {
	b := pkt(seq, 0, buttons)
	b[3] = 2
	b = append(b, box, 0, 0, 0, 0)
	for i, r := range []rune(gear) {
		b[21+i] = byte(r)
	}
	return b
}

// Los mismos bytes que comprueba GearboxTest.kt.
func TestVersion2Bytes(t *testing.T) {
	s, err := decode([]byte{67, 49, 56, 2, 0, 0, 1, 2, 128, 0, 255, 255, 0, 0, 128, 0, 128, 0, 0, 1, 1, 76, 50, 49, 0})
	if want := (State{Seq: 258, Wheel: 32768, Gas: 65535, Clutch: 32768, Buttons: bits(1, 32), Box: sequential, Gear: "L21"}); err != nil || s != want {
		t.Fatal(s, err)
	}
	if s, err = decode(pkt2(1, 0, 5, "LO·L")); err != nil || s.Gear != "LO·L" {
		t.Fatal(s, err)
	}
}

func TestVersion2RejectsGarbage(t *testing.T) {
	ok := pkt2(1, 0, 1, "L21")
	v1, v3 := bytes.Clone(ok), bytes.Clone(ok)
	v1[3], v3[3] = 1, 3
	v2short := pkt(1, 0, 0)
	v2short[3] = 2
	for name, b := range map[string][]byte{
		"corto": ok[:24], "largo": append(bytes.Clone(ok), 0), "versión 1 larga": v1, "versión 3 corta": v3, "versión 2 corta": v2short,
		"caja 0": pkt2(1, 0, 0, "N"), "caja 7": pkt2(1, 0, 7, "N"), "sin marcha": pkt2(1, 0, 1, ""),
		"minúscula": pkt2(1, 0, 1, "l1"), "control": pkt2(1, 0, 1, "L\n1"), "cero en medio": pkt2(1, 0, 1, "L\x001"),
	} {
		if s, err := decode(b); err == nil {
			t.Errorf("%s: aceptó %+v", name, s)
		}
	}
}

// Una app 1.0 sigue sirviendo y se ve como Eaton 18.
func TestVersion1IsEaton18(t *testing.T) {
	s, err := decode(pkt(1, 0, bits(3, 7, 8)[0]))
	if err != nil || s.Box != eaton18 || s.Gear != "5H" {
		t.Fatal(s, err)
	}
}

func TestPanelBoxes(t *testing.T) {
	p, now := &Panel{}, time.Now()
	if v := p.View(now); v.Box != eaton18 || v.Gear != "N" {
		t.Fatalf("al abrir: %+v", v)
	}
	p.set(State{Wheel: 32768, Buttons: bits(2, 31), Box: sequential, Gear: "L7"}, now)
	v := p.View(now)
	if v.Gear != "L7" || v.Slot != 0 || v.High || v.Lit != bits(2, 31) {
		t.Fatalf("%+v", v)
	}
	p.set(neutral, now)
	if v = p.View(now.Add(time.Second)); v.Box != sequential || v.Gear != "–" || v.Lit != (mask{}) {
		t.Fatalf("sin teléfono: %+v", v)
	}
}

// Dibuja las seis cajas y comprueba que no queden restos al cambiar de una a otra.
func TestSceneBoxes(t *testing.T) {
	s, now := newScene(.75), time.Now()
	look := func(st State) Look {
		p := &Panel{}
		p.setReady("vJoy listo")
		p.see("192.168.1.35", now)
		p.setPhone("192.168.1.35")
		st.Wheel, st.Gas = 32768, 40000
		p.set(st, now)
		l := Look{View: p.View(now)}
		l.Phones[0].Medium = "Wi-Fi"
		return l
	}
	all := []State{
		{Box: sequential, Gear: "L8", Buttons: bits(31)}, {Box: automatic, Gear: "D", Buttons: bits(32)},
		{Box: eaton10, Gear: "10", Buttons: bits(6, 7)}, {Box: eaton13, Gear: "5H", Buttons: bits(3, 7, 8)},
		{Box: eaton18, Gear: "LO·L", Buttons: bits(2)}, {Box: other, Gear: "DR3", Buttons: bits(32)},
		{Box: eaton13, Gear: "L", Buttons: bits(2)},
	}
	first := map[int][]byte{}
	for pass := range 2 {
		for i, st := range all {
			s.paint(look(st))
			if pass == 0 {
				first[i] = bytes.Clone(s.img.Pix)
			} else if !bytes.Equal(first[i], s.img.Pix) {
				t.Errorf("quedaron restos al dibujar %+v", st)
			}
			if dir := os.Getenv("CAPTURAS"); dir != "" && pass == 0 {
				f, err := os.Create(filepath.Join(dir, "pc-caja-"+string(rune('1'+i))+".png"))
				if err != nil {
					t.Fatal(err)
				}
				png.Encode(f, s.img)
				f.Close()
			}
		}
	}
}

func pkt3(seq, buttons uint32, box, model, mode byte, gear string) []byte {
	b := pkt2(seq, buttons, box, gear)
	b[3] = 3
	return append(append(bytes.Clone(b[:21]), model, mode), b[21:]...)
}

// Los mismos bytes que comprueba GearboxTest.kt.
func TestVersion3Bytes(t *testing.T) {
	s, err := decode([]byte{67, 49, 56, 3, 0, 0, 1, 2, 128, 0, 255, 255, 0, 0, 128, 0, 64, 0, 0, 0, 1, 8, 1, 76, 50, 49, 0})
	if want := (State{Seq: 258, Wheel: 32768, Gas: 65535, Clutch: 32768, Buttons: bits(31), Box: sequential, Model: 8, Sequential: true, Gear: "L21"}); err != nil || s != want {
		t.Fatal(s, err)
	}
}

func TestVersion3Fields(t *testing.T) {
	for name, b := range map[string][]byte{
		"corto": pkt3(1, 0, 1, 8, 0, "N")[:26], "largo": append(pkt3(1, 0, 1, 8, 0, "N"), 0),
		"caja 0": pkt3(1, 0, 0, 0, 0, "N"), "caja 7": pkt3(1, 0, 7, 0, 0, "N"),
		"sin modelo": pkt3(1, 0, 1, 0, 0, "N"), "modelo 11 de Raiden": pkt3(1, 0, 1, 11, 0, "N"), "modelo 15 de otras": pkt3(1, 0, 6, 15, 0, "N"), "modelo 35 de automática": pkt3(1, 0, 2, 35, 0, "N"),
		"número en la automática": pkt3(1, 0, 2, 1, 0, "4"),
		"modelo en una H":         pkt3(1, 0, 5, 1, 0, "N"), "modo 2": pkt3(1, 0, 1, 8, 2, "N"),
		"sin marcha": pkt3(1, 0, 1, 8, 0, ""), "L22 en la de 21": pkt3(1, 0, 1, 8, 0, "L22"), "M en palanca": pkt3(1, 0, 2, 0, 0, "M"),
		"D en secuencial": pkt3(1, 0, 2, 0, 1, "D"), "marcha 11 en la de 10": pkt3(1, 0, 3, 0, 0, "11"), "LO·L en secuencial": pkt3(1, 0, 5, 0, 1, "LO·L"),
	} {
		if s, err := decode(b); err == nil {
			t.Errorf("%s: aceptó %+v", name, s)
		}
	}
	good := func(box, model, mode byte, gears ...string) {
		for _, g := range append(gears, "N") {
			if s, err := decode(pkt3(1, 0, box, model, mode, g)); err != nil || s.Gear != g {
				t.Errorf("caja %d modelo %d modo %d: rechazó %s", box, model, mode, g)
			}
		}
	}
	for box, l := range models {
		for i, m := range l {
			n := 0
			for _, g := range m.groups {
				n += g.count
			}
			if n != len(m.forward) {
				t.Error("los grupos no cubren", m.id())
			}
			if box == automatic {
				good(box, byte(i+1), 0, "R", "D")
				good(box, byte(i+1), 1, "M")
				continue
			}
			good(box, byte(i+1), 0, append(m.forward, m.reverse...)...)
			good(box, byte(i+1), 1, append(m.forward, m.reverse...)...)
		}
	}
	for box, s := range hSteps {
		good(box, 0, 1, append(s[0], s[1]...)...)
	}
	for box, g := range hGears {
		good(box, 0, 0, g...)
	}
	good(automatic, 0, 0, "R", "D")
	good(automatic, 0, 1, "M")
}

// Dibuja todos los modelos en los dos modos y comprueba que no queden restos.
func TestScenePlates(t *testing.T) {
	s, now, first := newScene(.75), time.Now(), map[string][]byte{}
	shot := func(st State) {
		st.Full = true
		p := &Panel{}
		p.setReady("vJoy listo")
		p.setPhone("192.168.1.35")
		st.Wheel = 32768
		p.set(st, now)
		s.paint(Look{View: p.View(now)})
		name := fmt.Sprintf("placa-%d-%d-%v-%d", st.Box, st.Model, st.Sequential, st.MaxRet)
		if st.Seq == 1 {
			name += "-L1"
		}
		if old, ok := first[name]; ok && !bytes.Equal(old, s.img.Pix) {
			t.Error("quedaron restos en", name)
		} else if !ok {
			for n, old := range first {
				if bytes.Equal(old, s.img.Pix) {
					t.Error(name, "se ve igual que", n)
				}
			}
		}
		first[name] = bytes.Clone(s.img.Pix)
		if dir := os.Getenv("CAPTURAS"); dir != "" {
			f, err := os.Create(filepath.Join(dir, name+".png"))
			if err != nil {
				t.Fatal(err)
			}
			defer f.Close()
			png.Encode(f, s.img)
		}
	}
	for range 2 {
		for i := range models[sequential] { // misma marcha: cambia solo el modelo o el modo
			shot(State{Box: sequential, Model: uint8(i + 1), Gear: "L1", Seq: 1})
			shot(State{Box: sequential, Model: uint8(i + 1), Gear: "L1", Seq: 1, Sequential: true})
		}
		for _, seq := range []bool{false, true} {
			for _, box := range []uint8{sequential, other} {
				for i, m := range models[box] {
					shot(State{Box: box, Model: uint8(i + 1), Sequential: seq, Gear: m.forward[len(m.forward)*3/7-1]})
				}
			}
			for i := range models[automatic] { // cada nivel de retardador que puede traer
				for _, n := range levels(automatic, i) {
					shot(State{Box: automatic, Model: uint8(i + 1), Sequential: seq, Gear: map[bool]string{true: "M", false: "D"}[seq], MaxRet: n, Retarder: n / 2})
				}
			}
			for _, box := range []uint8{sequential, other} {
				for i, m := range models[box] {
					if l := levels(box, i); l[len(l)-1]+l[0] > 0 {
						shot(State{Box: box, Model: uint8(i + 1), Sequential: seq, Gear: m.reverse[0], MaxRet: max(l[0], l[len(l)-1]), Retarder: 2})
					}
				}
			}
			shot(State{Box: automatic, Sequential: seq, Gear: map[bool]string{true: "M", false: "D"}[seq], Buttons: bits(32)})
		}
		for box, g := range map[uint8]string{eaton10: "9", eaton13: "7H", eaton18: "R2L"} {
			shot(State{Box: box, Sequential: true, Gear: g, Buttons: bits(31)})
			shot(State{Box: box, Sequential: true, Gear: g, Buttons: bits(31), MaxRet: 3, Retarder: 1})
			shot(State{Box: box, Gear: g, Buttons: bits(3, 7, 8), MaxRet: 3, Retarder: 3})
		}
	}
}

// levels son los niveles de retardador que puede traer un modelo, según la tabla.
func levels(box uint8, i int) (out []uint8) {
	part := strings.Split(table, "\n# ")[map[uint8]int{sequential: 1, automatic: 2, other: 3}[box]]
	for _, n := range strings.Split(strings.Split(strings.Split(part, "\n")[i+1], "|")[4], ",") {
		v, _ := strconv.Atoi(n)
		out = append(out, uint8(v))
	}
	return
}

// La tabla de modelos es la misma de la app: su orden viaja en el paquete.
func TestModelsMatchApp(t *testing.T) {
	src, err := os.ReadFile("../android/app/src/main/java/com/cabina18/Gearbox.kt")
	if err != nil {
		t.Skip("sin el código de la app")
	}
	if app := strings.Split(string(src), `"""`)[1]; app != table {
		t.Error("la tabla de modelos no es igual a la de la app")
	}
	if a, b, c := len(models[sequential]), len(models[automatic]), len(models[other]); a != 10 || b != 34 || c != 14 {
		t.Error(a, b, c)
	}
}

// Las H de las Eaton de Otras, casilla por casilla, iguales a PlatesTest.kt.
func TestEatonGrids(t *testing.T) {
	for i, want := range map[int]string{0: "RH/RL /L 5/1 7/3 | RH/RL /L 6/2 8/4", 1: "R3/R1 /LL1 /L 5/1 7/3 | R3/R2 /LL1 /LL2 6/2 8/4",
		2: "RH/RDR /DR1 /DR3 6/DR4 8/DR5 10/4 | RH/RL /DR2 /1 7/2 9/3 10/5", 7: "R3/R1 /LL 5/1 7/3 | R3/R2 /L 6/2 8/4", 8: "R2/R1 L11/L1 L13/L3 L15/L5 L17/L7 /L9 | R2/R1 L12/L2 L14/L4 L16/L6 L18/L8 /L10"} {
		var all []string
		for _, high := range []bool{false, true} {
			if high {
				all = append(all, "|")
			}
			for _, c := range models[other][i].grid(high) {
				all = append(all, strings.Join(c, "/"))
			}
		}
		if got := strings.Join(all, " "); got != want {
			t.Errorf("%s: %s", models[other][i].id(), got)
		}
	}
}

// Las Raiden van como la Eaton 18: pares de marchas que divide el splitter.
func TestRaidenGrids(t *testing.T) {
	join := func(slots [][]string) string {
		var all []string
		for _, c := range slots {
			all = append(all, strings.Join(c, "/"))
		}
		return strings.Join(all, " ")
	}
	for i, want := range map[int][2]string{
		1: {"RL L1 L3 L5", "RH L2 L4 L6"},
		6: {"R L11/L1 L13/L3 L15/L5 L17/L7 /L9", "R L12/L2 L14/L4 L16/L6 L18/L8 /L10"},
		7: {"RH/RL L13/L1 L15/L3 L17/L5 L19/L7 L21/L9 /L11", "RH/RL L14/L2 L16/L4 L18/L6 L20/L8 L21/L10 /L12"}} {
		m := models[sequential][i]
		if got := [2]string{join(m.grid(false)), join(m.grid(true))}; got != want {
			t.Errorf("%s: %q", m.id(), got)
		}
	}
}

// El nivel no puede pasar del máximo.
func TestRetarderLimits(t *testing.T) {
	for _, c := range []struct {
		level, max byte
		ok         bool
	}{{0, 0, true}, {5, 5, true}, {10, 10, true}, {1, 0, false}, {6, 5, false}, {3, 11, false}} {
		b := pkt4(1, mask{}, mask{})
		b[51], b[52] = c.level, c.max
		if _, err := decode(b); (err == nil) != c.ok {
			t.Errorf("%+v: %v", c, err)
		}
	}
}

func TestPlace(t *testing.T) {
	for _, c := range []struct {
		box  uint8
		gear string
		slot int
		high bool
	}{{eaton10, "10", 6, true}, {eaton10, "RH", 1, true}, {eaton13, "L", 2, false}, {eaton13, "4", 6, false}, {eaton13, "5L", 3, true},
		{eaton18, "LH", 2, false}, {eaton18, "1H", 3, false}, {eaton18, "8H", 6, true}, {eaton18, "R1H", 1, false}, {eaton18, "R2L", 1, true}, {eaton18, "N", 0, false}} {
		if n, h := place(c.box, c.gear); n != c.slot || h != c.high {
			t.Errorf("%+v: %d %v", c, n, h)
		}
	}
}

// Con PAQUETES=archivo lee lo que escribió la app (GearboxTest.kt): un paquete por marcha de cada caja y modo.
func TestEveryAppPacket(t *testing.T) {
	file := os.Getenv("PAQUETES")
	if file == "" {
		t.Skip("sin PAQUETES")
	}
	b, err := os.ReadFile(file)
	if err != nil || len(b) < 500*packetSize5 || len(b)%packetSize5 != 0 {
		t.Fatal(len(b), err)
	}
	for ; len(b) > 0; b = b[packetSize5:] {
		if s, err := decode(b[:packetSize5]); err != nil {
			t.Errorf("rechazó %v", b[:packetSize5])
		} else if s.Sequential && s.Buttons.without(bits(2, 31, 32)) != (mask{}) {
			t.Errorf("botón de la H en secuencial: %+v", s)
		}
	}
}
