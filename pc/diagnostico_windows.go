package main

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

var (
	winmm        = syscall.NewLazyDLL("winmm.dll")
	joyGetPosEx  = winmm.NewProc("joyGetPosEx")
	joyGetCaps   = winmm.NewProc("joyGetDevCapsW")
	getCursorPos = user32.NewProc("GetCursorPos")
	setCursorPos = user32.NewProc("SetCursorPos")
)

type joyInfo struct {
	size, flags            uint32
	x, y, z, r, u, v       uint32
	buttons, number        uint32
	pov, reserved1, unused uint32
}

func readJoy(id uintptr) (j joyInfo, ok bool) {
	j.size, j.flags = uint32(unsafe.Sizeof(j)), 0xFF
	e, _, _ := joyGetPosEx.Call(id, uintptr(unsafe.Pointer(&j)))
	return j, e == 0
}

// findVJoy busca entre los mandos que ve cualquier juego el de vJoy (1234:BEAD).
func findVJoy() (uintptr, bool) {
	for id := uintptr(0); id < 16; id++ {
		var caps [728]byte // JOYCAPSW; empieza con el fabricante y el producto
		if r, _, _ := joyGetCaps.Call(id, uintptr(unsafe.Pointer(&caps)), unsafe.Sizeof(caps)); r == 0 &&
			caps[0] == 0x34 && caps[1] == 0x12 && caps[2] == 0xAD && caps[3] == 0xBE {
			if _, ok := readJoy(id); ok {
				return id, true
			}
		}
	}
	return 0, false
}

// joysticks describe todos los mandos conectados: otro con la palanca floja también mueve cosas.
func joysticks() (out []string) {
	for id := uintptr(0); id < 16; id++ {
		var caps [728]byte
		if r, _, _ := joyGetCaps.Call(id, uintptr(unsafe.Pointer(&caps)), unsafe.Sizeof(caps)); r != 0 {
			continue
		}
		if j, ok := readJoy(id); ok {
			out = append(out, fmt.Sprintf("%d: %02X%02X:%02X%02X  x %d y %d z %d r %d u %d v %d botones %b", id, caps[1], caps[0], caps[3], caps[2], j.x, j.y, j.z, j.r, j.u, j.v, j.buttons))
		}
	}
	return
}

// diagnose hace el recorrido, guarda el informe y lo abre. Al terminar vuelve a
// aceptar al teléfono que estaba elegido.
func diagnose(p *Panel, only string) {
	defer p.setNote("")
	var f facts
	id, found := findVJoy()
	f.Found = found
	cx, _, _ := user32.NewProc("GetSystemMetrics").Call(0)
	cy, _, _ := user32.NewProc("GetSystemMetrics").Call(1)
	var all []reading
	for i, s := range steps {
		if i == len(steps)-1 {
			p.orders <- centered
		}
		for left := s.seconds; left > 1; left-- {
			p.setNote(fmt.Sprintf("%d de %d · %s · %d", i+1, len(steps), s.ask, left))
			time.Sleep(time.Second)
		}
		// Último segundo: se centra el mouse y se mira si se va solo.
		p.setNote(fmt.Sprintf("%d de %d · %s · 1", i+1, len(steps), s.ask))
		setCursorPos.Call(cx/2, cy/2)
		time.Sleep(time.Second)
		var at struct{ x, y int32 }
		getCursorPos.Call(uintptr(unsafe.Pointer(&at)))
		r := reading{Pov: 65535, Mouse: int(at.y) - int(cy/2)}
		r.Phone, r.Sent, r.Btn = p.sent()
		if found {
			if j, ok := readJoy(id); ok {
				for a, v := range []uint32{j.x, j.y, j.z, j.u} { // U es Rx
					r.Win[a] = int((v*100 + 32767) / 65535)
				}
				r.Pov = int(j.pov & 0xFFFF)
				r.WinBtn = j.buttons & (1<<30 - 1)
				f.Log = append(f.Log, fmt.Sprintf("paso %d, Windows: x %d y %d z %d r %d u %d v %d", i+1, j.x, j.y, j.z, j.r, j.u, j.v))
			}
		}
		all = append(all, r)
	}
	p.orders <- nobody // suelta los pedales antes de volver a aceptar al teléfono
	p.orders <- only
	p.setNote("Guardando el informe…")
	f.Joys = joysticks()
	f.Programs = running("steam.exe", "amtrucks.exe", "eurotrucks2.exe", "joytokey.exe", "antimicrox.exe", "rewasd.exe", "x360ce.exe", "ds4windows.exe", "xpadder.exe")
	f.readATS()
	save(report(all, f))
}

func running(names ...string) (out []string) {
	s, err := syscall.CreateToolhelp32Snapshot(syscall.TH32CS_SNAPPROCESS, 0)
	if err != nil {
		return
	}
	defer syscall.CloseHandle(s)
	seen := map[string]bool{}
	e := syscall.ProcessEntry32{}
	e.Size = uint32(unsafe.Sizeof(e))
	for err = syscall.Process32First(s, &e); err == nil; err = syscall.Process32Next(s, &e) {
		exe := strings.ToLower(syscall.UTF16ToString(e.ExeFile[:]))
		for _, n := range names {
			if exe == n && !seen[n] {
				seen[n] = true
				out = append(out, n)
			}
		}
	}
	return
}

// documents da la carpeta Documentos, aunque esté en OneDrive.
func documents() string {
	var buf [syscall.MAX_PATH]uint16
	shell32.NewProc("SHGetFolderPathW").Call(0, 5, 0, 0, uintptr(unsafe.Pointer(&buf)))
	return syscall.UTF16ToString(buf[:])
}

// readATS copia al informe solo lo que tiene que ver con mandos, sin el nombre del perfil.
func (f *facts) readATS() {
	dir := filepath.Join(documents(), "American Truck Simulator")
	var newest string
	var when time.Time
	for _, kind := range []string{"profiles", "steam_profiles"} {
		files, _ := filepath.Glob(filepath.Join(dir, kind, "*", "controls.sii"))
		for _, c := range files {
			if i, err := os.Stat(c); err == nil && i.ModTime().After(when) {
				newest, when = c, i.ModTime()
			}
		}
	}
	if b, err := os.ReadFile(newest); err == nil {
		f.Controls = grep(string(b), 120, "joy", "di8", "steer", "throttle", "aforward", "abackward", "brake", "clutch", "gearsel", "hshift", "constant c_r")
	}
	if b, err := os.ReadFile(filepath.Join(dir, "game.log.txt")); err == nil {
		f.Log = append(f.Log, grep(string(b), 60, "joy", "di8", "controller", "gamepad", "input]", "steam input")...)
	}
}

func save(text string) {
	path := filepath.Join(documents(), "Cabina18-diagnostico.txt")
	if os.WriteFile(path, []byte("\ufeff"+text), 0o644) != nil {
		path = filepath.Join(os.TempDir(), "Cabina18-diagnostico.txt")
		os.WriteFile(path, []byte("\ufeff"+text), 0o644)
	}
	openFile(path)
}
