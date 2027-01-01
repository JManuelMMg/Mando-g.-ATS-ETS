package main

import (
	"image/png"
	"os"
	"testing"
	"time"
)

func demo() Look {
	p, now := &Panel{}, time.Now()
	p.setReady("vJoy listo")
	p.see("192.168.1.35", now)
	p.see("192.168.44.1", now)
	p.setPhone("192.168.1.35")
	p.set(State{Wheel: 45000, Gas: 55000, Brake: 9000, Buttons: bits(3, 7, 8, 11, 16, 15)}, now)
	l := Look{View: p.View(now), IPs: "192.168.1.20"}
	l.Phones[0].Medium, l.Phones[1].Medium = "Wi-Fi", "Bluetooth"
	return l
}

// capture guarda la ventana si se pidió CAPTURAS=carpeta.
func capture(t *testing.T, s *scene, name string) {
	dir := os.Getenv("CAPTURAS")
	if dir == "" {
		return
	}
	f, err := os.Create(dir + "/" + name + ".png")
	if err != nil {
		t.Fatal(err)
	}
	defer f.Close()
	png.Encode(f, s.img)
}

// Con CAPTURAS=carpeta guarda cada vista para revisarla a ojo.
func TestScene(t *testing.T) {
	s := newScene(.75)
	save := func(name string, v Look) []byte {
		s.paint(v)
		capture(t, s, name)
		return append([]byte(nil), s.img.Pix...)
	}
	click := func(x, y float64) string { return s.hit(int(x*s.scale), int(y*s.scale)) }

	v := demo()
	v.Game = true
	a := save("activo", v)
	if click(800, 36) != "toggle" || click(380, 150) != "" {
		t.Fatal("clics con la lista cerrada")
	}
	v.Open = true
	save("lista", v)
	for _, c := range []struct {
		x, y float64
		do   string
	}{{380, 160, "drop"}, {380, 222, "pick:192.168.44.1"}, {140, headH + 346, "search"}, {350, headH + 346, "diagnose"}, {800, headH + 120, "wifi"}, {775, headH + 345, "bluetooth"}, {600, 300, ""}} {
		if d := click(c.x, c.y); d != c.do {
			t.Errorf("clic en %v,%v: %q, esperaba %q", c.x, c.y, d, c.do)
		}
	}
	n := demo()
	n.Note = "4 de 4 · " + steps[3].ask + " · 4"
	save("diagnostico", n)
	save("vacio", Look{View: (&Panel{}).View(time.Now()), Open: true})
	if r := s.paint(Look{View: (&Panel{}).View(time.Now()), Open: true}); !r.Empty() {
		t.Error("repintó sin cambios", r)
	}
	e := Look{View: (&Panel{}).View(time.Now()), Open: true}
	e.Err = "vJoy tiene 8 botones y hacen falta 32. Abre \"Configure vJoy\", dispositivo 1: marca los ejes X, Y, Z y Rx, pon 32 botones y pulsa Apply"
	save("error", e)
	v.Open = false
	if string(a) != string(save("activo", v)) {
		t.Fatal("quedaron restos de una vista anterior")
	}
}

func TestFit(t *testing.T) {
	if fit(96, 1040) != .75 || fit(144, 1000)*sceneH > 1000 {
		t.Fatal(fit(96, 1040), fit(144, 1000))
	}
}

// Lo normal al manejar: cambian el volante y los pedales.
func BenchmarkDriving(b *testing.B) {
	s, v := newScene(1), demo()
	for i := range b.N {
		v.Wheel, v.Gas = i%400, i%100
		s.paint(v)
	}
}
