package main

import (
	"testing"
	"time"
)

func TestChoosePhone(t *testing.T) {
	f := &fake{}
	s := &Session{pad: f}
	now := time.Now()
	s.Packet("10.0.0.1:5000", pkt(1, 65535, 7), now)
	// Elegir otro suelta lo que tenía pisado el primero, y el primero ya no manda.
	if lost, err := s.Only("10.0.0.2"); !lost || err != nil || f.last() != neutral {
		t.Fatal("no soltó al cambiar de teléfono")
	}
	n := len(f.got)
	if ack, _ := s.Packet("10.0.0.1:5000", pkt(2, 65535, 7), now); ack || len(f.got) != n {
		t.Fatal("obedeció a un teléfono no elegido")
	}
	if ack, _ := s.Packet("10.0.0.2:6000", pkt(1, 9, 0), now); !ack || f.last().Gas != 9 {
		t.Fatal("no obedeció al elegido")
	}
	// Elegir el que ya maneja no lo interrumpe.
	if lost, _ := s.Only("10.0.0.2"); lost || f.last().Gas != 9 {
		t.Fatal("cortó al teléfono que ya manejaba")
	}
	if lost, _ := s.Only(nobody); !lost || f.last() != neutral {
		t.Fatal("no desconectó")
	}
	if ack, _ := s.Packet("10.0.0.2:6000", pkt(2, 9, 0), now); ack {
		t.Fatal("se volvió a conectar solo")
	}
	if _, err := s.Only(centered); err != nil || f.last().Gas != 32768 || f.last().Clutch != 32768 {
		t.Fatal("no centró los ejes")
	}
	if lost, err := s.Only(nobody); lost || err != nil || f.last() != neutral {
		t.Fatal("dejó los pedales a medias")
	}
	s.Only("") // automático: vale cualquiera
	if ack, _ := s.Packet("10.0.0.1:5000", pkt(3, 5, 0), now); !ack || f.last().Gas != 5 {
		t.Fatal("no volvió a automático")
	}
}

func TestPhoneList(t *testing.T) {
	p, now := &Panel{}, time.Now()
	p.see("10.0.0.2", now)
	p.see("10.0.0.1", now)
	p.see("10.0.0.2", now.Add(2*time.Second))
	v := p.View(now.Add(2 * time.Second))
	if v.Phones[0].IP != "10.0.0.1" || v.Phones[1].IP != "10.0.0.2" || v.Phones[2].IP != "" {
		t.Fatalf("%+v", v.Phones)
	}
	if v = p.View(now.Add(4 * time.Second)); v.Phones[0].IP != "10.0.0.2" || v.Phones[1].IP != "" {
		t.Fatalf("no olvidó al que se fue: %+v", v.Phones)
	}
	for _, ip := range []string{"1", "2", "3", "4", "5", "6"} { // más de los que caben
		p.see(ip, now.Add(4*time.Second))
	}
	p.View(now.Add(4 * time.Second))
}

func TestMedium(t *testing.T) {
	for name, want := range map[string]string{
		"Conexión de red Bluetooth": "Bluetooth", "Bluetooth Network Connection 2": "Bluetooth",
		"Wi-Fi": "Wi-Fi", "WLAN 2": "Wi-Fi", "Ethernet": "Red local", "": "Red local",
	} {
		if m := medium(name); m != want {
			t.Errorf("%q: %s", name, m)
		}
	}
}
