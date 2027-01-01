package main

import (
	"bytes"
	"fmt"
	"os"
	"regexp"
	"testing"
	"time"
)

// La ventana enseña los mismos botones que la app, en el mismo orden y con el mismo nombre.
func TestPagesMatchApp(t *testing.T) {
	src, err := os.ReadFile("../android/app/src/main/java/com/cabina18/Pages.kt")
	if err != nil {
		t.Skip("sin el código de la app")
	}
	app := regexp.MustCompile(`Control\((\d+), "([^"]+)", R\.drawable\.ic_(\w+), (\w+)\)`).FindAllSubmatch(src, -1)
	i := 0
	for _, p := range pages {
		for _, row := range p.rows {
			for _, k := range row {
				got := fmt.Sprintf("%d %q %s %s", k.button, k.label, k.icon, [3]string{"TAP", "SWITCH", "HOLD"}[k.kind])
				if want := fmt.Sprintf(`%s "%s" %s %s`, app[i][1], app[i][2], app[i][3], app[i][4]); got != want {
					t.Errorf("%s, en la app %s", got, want)
				}
				i++
			}
		}
	}
	if i != len(app) {
		t.Errorf("%d botones, en la app %d", i, len(app))
	}
}

// Dibuja cada página, con todo encendido y con pocos botones, sin dejar restos.
func TestScenePages(t *testing.T) {
	s, first := newScene(.75), map[string][]byte{}
	for range 2 {
		for n := range pages {
			for _, buttons := range []int{128, 32} {
				p := &Panel{}
				p.setReady("vJoy listo")
				p.setPhone("192.168.1.35")
				p.setButtons(buttons)
				on := bits(13, 15, 36, 43, 39, 85, 79, 52, 101)
				p.set(State{Wheel: 32768, Buttons: bits(53, 64), Box: eaton18, Gear: "N", Full: true, On: on, Page: uint8(n), EngineBrake: 2, MaxRet: uint8(n * 2), Retarder: uint8(n), Turn: turns[n%4], Fast: n%2 == 1}, time.Now())
				s.paint(Look{View: p.View(time.Now())})
				name := fmt.Sprintf("pagina-%d-%d", n, buttons)
				if old, ok := first[name]; ok && !bytes.Equal(old, s.img.Pix) {
					t.Error("quedaron restos en", name)
				}
				first[name] = bytes.Clone(s.img.Pix)
				capture(t, s, name)
			}
		}
	}
}
