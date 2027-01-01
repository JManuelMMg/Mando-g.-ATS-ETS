package main

import (
	"bytes"
	"image/png"
	"os"
	"path/filepath"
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
	if want := (State{Seq: 258, Wheel: 32768, Gas: 65535, Clutch: 32768, Buttons: 1<<31 | 1, Box: sequential, Gear: "L21"}); err != nil || s != want {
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
		"corto": ok[:24], "largo": append(bytes.Clone(ok), 0), "versión 1 larga": v1, "versión 3": v3, "versión 2 corta": v2short,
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
	s, err := decode(pkt(1, 0, bits(3, 7, 8)))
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
	if v = p.View(now.Add(time.Second)); v.Box != sequential || v.Gear != "–" || v.Lit != 0 {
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
