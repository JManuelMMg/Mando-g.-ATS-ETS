package main

import (
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"syscall"
)

const device = 1

// Ejes HID: X, Y, Z y RX.
var axes = []struct {
	id   uintptr
	name string
}{{0x30, "X"}, {0x31, "Y"}, {0x32, "Z"}, {0x33, "Rx"}}

type vjoy struct {
	idle                                 [][4]uintptr // lo que no se usa, en reposo: función, valor, dispositivo y control
	setAxis, setBtn, acquire, relinquish *syscall.LazyProc
	last                                 State
	first                                bool
	buttons                              int // de 32 a 128
}

func openVJoy() (Pad, error) {
	dll := find()
	if dll == "" {
		return nil, errors.New("no encuentro vJoy. Instálalo y reinicia la PC (ver la guía)")
	}
	d := syscall.NewLazyDLL(dll)
	if err := d.Load(); err != nil {
		return nil, fmt.Errorf("no pude cargar vJoy: %w", err)
	}
	// BOOL y LONG son de 32 bits: la mitad alta del registro no está definida.
	call := func(n string, a ...uintptr) (int32, error) {
		p := d.NewProc(n)
		if err := p.Find(); err != nil {
			return 0, fmt.Errorf("esta versión de vJoy no sirve: %w", err)
		}
		r, _, _ := p.Call(a...)
		return int32(r), nil
	}
	if on, err := call("vJoyEnabled"); err != nil {
		return nil, err
	} else if on == 0 {
		return nil, errors.New("vJoy está instalado pero apagado. Abre \"Configure vJoy\" y marca \"Enable vJoy\"")
	}
	const fix = "Abre \"Configure vJoy\", dispositivo 1: marca los ejes X, Y, Z y Rx, pon 128 botones y pulsa Apply"
	n, err := call("GetVJDButtonNumber", device)
	if err != nil {
		return nil, err
	} else if n < 32 {
		return nil, fmt.Errorf("vJoy tiene %d botones y hacen falta al menos 32. %s", n, fix)
	}
	for _, a := range axes {
		if ok, err := call("GetVJDAxisExist", device, a.id); err != nil {
			return nil, err
		} else if ok <= 0 {
			return nil, fmt.Errorf("a vJoy le falta el eje %s. %s", a.name, fix)
		}
	}
	if ok, err := call("AcquireVJD", device); err != nil {
		return nil, err
	} else if ok == 0 {
		return nil, errors.New("otro programa está usando el dispositivo 1 de vJoy. Ciérralo y vuelve a abrir este")
	}
	v := &vjoy{setAxis: d.NewProc("SetAxis"), setBtn: d.NewProc("SetBtn"), acquire: d.NewProc("AcquireVJD"), relinquish: d.NewProc("RelinquishVJD"), first: true, buttons: min(int(n), maxButtons)}
	for _, p := range []*syscall.LazyProc{v.setAxis, v.setBtn} {
		if err := p.Find(); err != nil {
			return nil, err
		}
	}
	v.findIdle(d)
	return v, v.Apply(neutral)
}

func find() string {
	for _, root := range []string{os.Getenv("ProgramW6432"), os.Getenv("ProgramFiles")} {
		if root == "" {
			continue
		}
		p := filepath.Join(root, "vJoy", "x64", "vJoyInterface.dll")
		if _, err := os.Stat(p); err == nil {
			return p
		}
	}
	return ""
}

func (v *vjoy) Apply(s State) error {
	now, old := axisValues(s), axisValues(v.last)
	ok := true
	set := func(p *syscall.LazyProc, a, b, c uintptr) {
		r, _, _ := p.Call(a, b, c)
		ok = ok && int32(r) != 0
	}
	if v.first {
		for _, c := range v.idle {
			syscall.SyscallN(c[0], c[1], c[2], c[3])
		}
	}
	for i, a := range axes {
		if v.first || now[i] != old[i] {
			set(v.setAxis, now[i], device, a.id)
		}
	}
	for b := 1; b <= v.buttons; b++ { // los que vJoy no tiene se saltan
		if on := s.Buttons.has(b); v.first || on != v.last.Buttons.has(b) {
			n := uintptr(0)
			if on {
				n = 1
			}
			set(v.setBtn, n, device, uintptr(b))
		}
	}
	v.last, v.first = s, false
	if !ok {
		// Pasa si Windows suspende la PC: se toma de nuevo y se reenvía todo.
		v.acquire.Call(device)
		v.first = true
	}
	return nil
}

// findIdle prepara el reposo de lo que este programa no usa. vJoy manda el mando entero
// en cada cambio; si no se fijan, la cruceta puede quedar en 0, que es "arriba", y los
// ejes libres en un extremo. El juego lo toma como una palanca siempre empujada.
func (v *vjoy) findIdle(d *syscall.LazyDLL) {
	count := func(name string, a ...uintptr) int32 {
		p := d.NewProc(name)
		if p.Find() != nil {
			return 0
		}
		r, _, _ := p.Call(a...)
		return int32(r)
	}
	for _, id := range []uintptr{0x34, 0x35, 0x36, 0x37} { // Ry, Rz y los dos deslizadores
		if count("GetVJDAxisExist", device, id) > 0 {
			v.idle = append(v.idle, [4]uintptr{v.setAxis.Addr(), 16385, device, id})
		}
	}
	for _, p := range povs(d) {
		if p.set.Find() == nil {
			v.idle = append(v.idle, [4]uintptr{p.set.Addr(), 0xFFFFFFFF, device, p.n}) // -1: suelta
		}
	}
}

type pov struct {
	set *syscall.LazyProc
	n   uintptr
}

// povs da las crucetas que tiene vJoy, continuas o de 4 direcciones; ninguna si no las usa.
func povs(d *syscall.LazyDLL) (out []pov) {
	for _, k := range [][2]string{{"GetVJDContPovNumber", "SetContPov"}, {"GetVJDDiscPovNumber", "SetDiscPov"}} {
		if p := d.NewProc(k[0]); p.Find() == nil {
			r, _, _ := p.Call(device)
			for n := int32(1); n <= min(int32(r), 4); n++ {
				out = append(out, pov{d.NewProc(k[1]), uintptr(n)})
			}
		}
	}
	return
}

func (v *vjoy) Buttons() int { return v.buttons }

// Release libera el dispositivo, si la DLL sabe hacerlo.
func (v *vjoy) Release() error {
	if v.first { // el último envío falló y se volvió a tomar el mando: otro intento
		v.Apply(v.last)
	}
	failed := v.first
	if v.relinquish.Find() == nil {
		v.relinquish.Call(device)
	}
	if failed {
		return errors.New("vJoy no respondió al soltar los controles. Vuelve a abrir el programa para soltarlos")
	}
	return nil
}
