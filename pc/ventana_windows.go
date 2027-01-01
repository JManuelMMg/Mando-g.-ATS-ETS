package main

import (
	"runtime"
	"runtime/debug"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

// La ventana usa solo lo que trae Windows; el dibujo lo hace escena.go.

const (
	wmDestroy    = 0x02
	wmPaint      = 0x0F
	wmClose      = 0x10
	wmEraseBkgnd = 0x14
	wmEndSession = 0x16
	wmKeyDown    = 0x100
	wmTimer      = 0x113
	wmMouseMove  = 0x200
	wmClick      = 0x201
	wmDpiChanged = 0x2E0

	winStyle = 0x00CA0000 // título, menú y minimizar; tamaño fijo

	maxWait = 4 * time.Second // Windows mata el programa si tarda más de 5 s en cerrar
)

var (
	user32  = syscall.NewLazyDLL("user32.dll")
	gdi32   = syscall.NewLazyDLL("gdi32.dll")
	shell32 = syscall.NewLazyDLL("shell32.dll")

	beginPaint     = user32.NewProc("BeginPaint")
	endPaint       = user32.NewProc("EndPaint")
	invalidateRect = user32.NewProc("InvalidateRect")
	destroyWindow  = user32.NewProc("DestroyWindow")
	defWindowProc  = user32.NewProc("DefWindowProcW")
	isIconic       = user32.NewProc("IsIconic")
	loadCursor     = user32.NewProc("LoadCursorW")
	setCursor      = user32.NewProc("SetCursor")
	messageBox     = user32.NewProc("MessageBoxW")
	setDIBits      = gdi32.NewProc("SetDIBitsToDevice")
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

type rect struct{ left, top, right, bottom int32 }

type paintStruct struct {
	hdc             uintptr
	erase           int32
	rc              rect
	restore, update int32
	reserved        [32]byte
}

// bitmapInfo describe la imagen de Go: 32 bits, de arriba abajo, en orden rojo, verde, azul.
type bitmapInfo struct {
	size                   uint32
	width, height          int32
	planes, bits           uint16
	compression, imageSize uint32
	xppm, yppm             int32
	used, important        uint32
	red, green, blue       uint32
}

func init() { runtime.LockOSThread() } // la ventana vive en el hilo principal

func wide(s string) *uint16 {
	p, _ := syscall.UTF16PtrFromString(strings.ReplaceAll(s, "\x00", ""))
	return p
}

func myIPs() string { return strings.Join(localIPs(), "  ·  ") }

type window struct {
	panel *Panel
	end   func()
	done  <-chan struct{}
	dpi   int
	look  Look
	scene *scene
	ticks int
	hand  uintptr
	arrow uintptr
}

// show abre la ventana y vuelve cuando se cierra. Antes de cerrarla pide parar con
// end y espera a done, que llega con todos los controles ya sueltos.
func show(p *Panel, end func(), done <-chan struct{}) {
	// Sin esto, Windows agranda la ventana como una foto y se ve borrosa.
	if aware := user32.NewProc("SetProcessDpiAwarenessContext"); aware.Find() == nil {
		aware.Call(^uintptr(3)) // por monitor, versión 2
	}
	w := &window{panel: p, end: end, done: done, dpi: 96, look: Look{View: p.View(time.Now()), IPs: myIPs(), Open: true}}
	if err := w.open(); err != nil {
		w.stop()
		messageBox.Call(0, uintptr(unsafe.Pointer(wide("No pude abrir la ventana: "+err.Error()))), uintptr(unsafe.Pointer(wide("Cabina 18"))), 0x10)
		return
	}
	get, dispatch := user32.NewProc("GetMessageW"), user32.NewProc("DispatchMessageW")
	var m winMsg
	for {
		if r, _, _ := get.Call(uintptr(unsafe.Pointer(&m)), 0, 0, 0); int32(r) <= 0 {
			break
		}
		dispatch.Call(uintptr(unsafe.Pointer(&m)))
	}
	w.stop()
}

func (w *window) open() error {
	inst, _, _ := syscall.NewLazyDLL("kernel32.dll").NewProc("GetModuleHandleW").Call(0)
	w.arrow, _, _ = loadCursor.Call(0, 32512)
	w.hand, _, _ = loadCursor.Call(0, 32649)
	icon, _, _ := user32.NewProc("LoadIconW").Call(inst, uintptr(unsafe.Pointer(wide("APP")))) // de winres/
	name := wide("Cabina18")
	c := wndClass{proc: syscall.NewCallback(w.handle), instance: inst, icon: icon, name: name}
	c.size = uint32(unsafe.Sizeof(c))
	if r, _, err := user32.NewProc("RegisterClassExW").Call(uintptr(unsafe.Pointer(&c))); r == 0 {
		return err
	}
	const useDefault = 0x80000000
	h, _, err := user32.NewProc("CreateWindowExW").Call(0, uintptr(unsafe.Pointer(name)), uintptr(unsafe.Pointer(wide("Cabina 18"))),
		winStyle, useDefault, useDefault, 700, 700, 0, 0, inst, 0)
	if h == 0 {
		return err
	}
	if f := user32.NewProc("GetDpiForWindow"); f.Find() == nil {
		if d, _, _ := f.Call(h); d != 0 {
			w.dpi = int(d)
		}
	}
	w.resize(h, true)
	user32.NewProc("SetTimer").Call(h, 1, 33, 0)
	user32.NewProc("ShowWindow").Call(h, 5)
	return nil
}

// stop detiene el programa y espera a que los controles queden sueltos.
func (w *window) stop() {
	w.end()
	select {
	case <-w.done:
	case <-time.After(maxWait):
	}
}

func (w *window) handle(h, msg, wp, lp uintptr) uintptr {
	switch uint32(msg) {
	case wmClose:
		w.stop()
		destroyWindow.Call(h)
	case wmEndSession: // cierre de sesión o apagado; con 0, se canceló
		if wp != 0 {
			w.stop()
		}
	case wmDestroy:
		user32.NewProc("PostQuitMessage").Call(0)
	case wmTimer:
		select {
		case <-w.done:
			if w.panel.View(time.Now()).Err == "" { // se detuvo sin error
				destroyWindow.Call(h)
				return 0
			}
		default:
		}
		if min, _, _ := isIconic.Call(h); min == 0 { // minimizada no gasta nada
			w.update(h)
		}
	case wmDpiChanged:
		w.dpi = int(wp & 0xFFFF)
		w.resize(h, false)
	case wmMouseMove:
		c := w.arrow
		if w.scene.hit(int(int16(lp)), int(int16(lp>>16))) != "" {
			c = w.hand
		}
		setCursor.Call(c)
	case wmClick:
		w.act(h, w.scene.hit(int(int16(lp)), int(int16(lp>>16))))
	case wmKeyDown:
		if wp == 0x1B { // Esc cierra la lista, no el programa
			w.look.Open = false
			w.update(h)
		}
	case wmEraseBkgnd:
		return 1 // se pinta todo de una vez, sin parpadeo
	case wmPaint:
		w.paint(h)
	default:
		r, _, _ := defWindowProc.Call(h, msg, wp, lp)
		return r
	}
	return 0
}

// act hace lo que pide el sitio donde se hizo clic.
func (w *window) act(h uintptr, do string) {
	order := func(ip string) {
		select {
		case w.panel.orders <- ip:
			w.look.Only = ip
		default: // el programa no está leyendo; se puede volver a pulsar
		}
	}
	switch {
	case do == "toggle":
		w.look.Open = !w.look.Open
	case do == "search":
		w.panel.forgetPhones()
		order("")
	case do == "drop":
		order(nobody)
	case strings.HasPrefix(do, "pick:"):
		order(strings.TrimPrefix(do, "pick:"))
	case do == "diagnose":
		if w.look.Note == "" {
			w.look.Open = false
			w.panel.setNote("Empezando…")
			go diagnose(w.panel, w.look.Only)
		}
	case do == "wifi":
		openFile("ms-settings:network-wifi")
	case do == "bluetooth":
		openFile("ms-settings:bluetooth")
	}
	w.update(h)
}

// openFile abre un archivo o una pantalla de Configuración de Windows.
func openFile(page string) {
	shell32.NewProc("ShellExecuteW").Call(0, uintptr(unsafe.Pointer(wide("open"))), uintptr(unsafe.Pointer(wide(page))), 0, 0, 1)
}

// update pinta de nuevo lo que haya cambiado.
func (w *window) update(h uintptr) {
	v := w.panel.View(time.Now())
	if v.Phone != "" && w.look.Phone == "" {
		w.look.Open = false // ya conectó: se ve la cabina
	}
	if w.ticks++; v.Phone == "" && w.ticks%90 == 0 { // la red puede cambiar mientras espera
		w.look.IPs = myIPs()
	}
	w.look.View = v
	if d := w.scene.paint(w.look); !d.Empty() {
		r := rect{int32(d.Min.X), int32(d.Min.Y), int32(d.Max.X), int32(d.Max.Y)}
		invalidateRect.Call(h, uintptr(unsafe.Pointer(&r)), 0)
	}
}

// resize ajusta la ventana a la pantalla; al abrir, además la centra.
func (w *window) resize(h uintptr, place bool) {
	var work rect
	user32.NewProc("SystemParametersInfoW").Call(0x30, 0, uintptr(unsafe.Pointer(&work)), 0)
	height := int(work.bottom-work.top) - 40*w.dpi/96 // menos la barra de título
	if height < 300 {
		height = 700
	}
	w.scene = newScene(fit(w.dpi, height))
	w.scene.paint(w.look)
	debug.FreeOSMemory() // las imágenes originales ya no hacen falta
	size := w.scene.img.Rect
	r := rect{0, 0, int32(size.Dx()), int32(size.Dy())}
	if f := user32.NewProc("AdjustWindowRectExForDpi"); f.Find() == nil {
		f.Call(uintptr(unsafe.Pointer(&r)), winStyle, 0, 0, uintptr(w.dpi))
	} else {
		user32.NewProc("AdjustWindowRectEx").Call(uintptr(unsafe.Pointer(&r)), winStyle, 0, 0)
	}
	cx, cy := r.right-r.left, r.bottom-r.top
	x, y, flags := int32(0), int32(0), uintptr(0x16) // sin mover ni activar
	if place {
		x, y, flags = work.left+max(0, (work.right-work.left-cx)/2), work.top+max(0, (work.bottom-work.top-cy)/2), 0x14
	}
	user32.NewProc("SetWindowPos").Call(h, 0, uintptr(x), uintptr(y), uintptr(cx), uintptr(cy), flags)
	invalidateRect.Call(h, 0, 0)
}

func (w *window) paint(h uintptr) {
	var ps paintStruct
	dc, _, _ := beginPaint.Call(h, uintptr(unsafe.Pointer(&ps)))
	defer endPaint.Call(h, uintptr(unsafe.Pointer(&ps)))
	m := w.scene.img
	top, bottom := max(int(ps.rc.top), 0), min(int(ps.rc.bottom), m.Rect.Dy())
	if top >= bottom {
		return
	}
	width, rows := m.Rect.Dx(), bottom-top
	info := bitmapInfo{size: 40, width: int32(width), height: int32(-rows), planes: 1, bits: 32, compression: 3,
		red: 0xFF, green: 0xFF00, blue: 0xFF0000}
	setDIBits.Call(dc, 0, uintptr(top), uintptr(width), uintptr(rows), 0, 0, 0, uintptr(rows),
		uintptr(unsafe.Pointer(&m.Pix[m.PixOffset(0, top)])), uintptr(unsafe.Pointer(&info)), 0)
}
