package main

import (
	"fmt"
	"runtime"
	"syscall"
	"unsafe"
)

const (
	wmEndSession = 0x16
	windowName   = "Cabina18"
)

type wndClass struct {
	size, style                        uint32
	proc                               uintptr
	clsExtra, wndExtra                 int32
	instance, icon, cursor, background uintptr
	menu, name                         *uint16
	iconSm                             uintptr
}

type winMsg struct {
	hwnd           uintptr
	message        uint32
	wParam, lParam uintptr
	time           uint32
	x, y           int32
}

// onSessionEnd llama a f cuando Windows cierra la sesión o se apaga, y retiene a
// Windows hasta que f vuelve. Hace falta una ventana oculta porque la consola no
// recibe esos avisos si el proceso carga user32.dll, y la DLL de vJoy puede hacerlo.
func onSessionEnd(f func()) {
	u := syscall.NewLazyDLL("user32.dll")
	defProc := u.NewProc("DefWindowProcW")
	proc := syscall.NewCallback(func(hwnd, msg, w, l uintptr) uintptr {
		if uint32(msg) == wmEndSession {
			if w != 0 { // 0: el cierre se canceló
				f()
			}
			return 0
		}
		r, _, _ := defProc.Call(hwnd, msg, w, l)
		return r
	})
	ready := make(chan error)
	go func() {
		runtime.LockOSThread() // los mensajes llegan al hilo que creó la ventana
		name, _ := syscall.UTF16PtrFromString(windowName)
		c := wndClass{proc: proc, name: name}
		c.size = uint32(unsafe.Sizeof(c))
		if r, _, err := u.NewProc("RegisterClassExW").Call(uintptr(unsafe.Pointer(&c))); r == 0 {
			ready <- err
			return
		}
		n := uintptr(unsafe.Pointer(name))
		if r, _, err := u.NewProc("CreateWindowExW").Call(0, n, n, 0, 0, 0, 0, 0, 0, 0, 0, 0); r == 0 {
			ready <- err
			return
		}
		ready <- nil
		get, dispatch := u.NewProc("GetMessageW"), u.NewProc("DispatchMessageW")
		var m winMsg
		for {
			if r, _, _ := get.Call(uintptr(unsafe.Pointer(&m)), 0, 0, 0); int32(r) <= 0 {
				return
			}
			dispatch.Call(uintptr(unsafe.Pointer(&m)))
		}
	}()
	if err := <-ready; err != nil {
		fmt.Println("Aviso: no podré soltar los controles si Windows se apaga:", err)
	}
}
