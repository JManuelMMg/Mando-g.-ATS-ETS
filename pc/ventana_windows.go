package main

import (
	"fmt"
	"runtime"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

// La ventana usa solo lo que trae Windows (user32 y gdi32), para gastar poca memoria.

const (
	wmDestroy    = 0x02
	wmPaint      = 0x0F
	wmClose      = 0x10
	wmEndSession = 0x16
	wmEraseBkgnd = 0x14
	wmTimer      = 0x113
	wmDpiChanged = 0x2E0

	winStyle   = 0x00CA0000 // título, menú y minimizar; tamaño fijo
	winW, winH = 720, 404   // medidas a 96 ppp

	dtCenter    = 0x1
	dtRight     = 0x2
	dtMiddle    = 0x24 // centrado vertical, una línea
	dtWordBreak = 0x10

	maxWait = 4 * time.Second // Windows mata el programa si tarda más de 5 s en cerrar
)

// Colores de la app, en el orden que usa Windows (azul, verde, rojo).
const (
	colBack  = 0x080D1A
	colPanel = 0x15181E
	colKey   = 0x2C2E33
	colInk   = 0x0C0B0B
	colCream = 0xE4EFF6
	colDim   = 0xAFABA9
	colAmber = 0x40B6FF
	colGreen = 0x97FF5D
	colRed   = 0x3D4AFF
)

var (
	user32 = syscall.NewLazyDLL("user32.dll")
	gdi32  = syscall.NewLazyDLL("gdi32.dll")

	beginPaint     = user32.NewProc("BeginPaint")
	endPaint       = user32.NewProc("EndPaint")
	fillRect       = user32.NewProc("FillRect")
	drawText       = user32.NewProc("DrawTextW")
	invalidateRect = user32.NewProc("InvalidateRect")
	destroyWindow  = user32.NewProc("DestroyWindow")
	defWindowProc  = user32.NewProc("DefWindowProcW")
	setWindowPos   = user32.NewProc("SetWindowPos")
	adjustRect     = user32.NewProc("AdjustWindowRectEx")
	messageBox     = user32.NewProc("MessageBoxW")

	createDC     = gdi32.NewProc("CreateCompatibleDC")
	createBitmap = gdi32.NewProc("CreateCompatibleBitmap")
	createBrush  = gdi32.NewProc("CreateSolidBrush")
	createFont   = gdi32.NewProc("CreateFontW")
	selectObject = gdi32.NewProc("SelectObject")
	deleteObject = gdi32.NewProc("DeleteObject")
	deleteDC     = gdi32.NewProc("DeleteDC")
	bitBlt       = gdi32.NewProc("BitBlt")
	setTextColor = gdi32.NewProc("SetTextColor")
	setBkMode    = gdi32.NewProc("SetBkMode")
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
	last  View
	ips   string
	ticks int
	fonts map[int]uintptr
}

// show abre la ventana y vuelve cuando se cierra. Antes de cerrarla pide parar con
// end y espera a done, que llega con todos los controles ya sueltos.
func show(p *Panel, end func(), done <-chan struct{}) {
	// Sin esto, Windows agranda la ventana como una foto y se ve borrosa.
	if aware := user32.NewProc("SetProcessDpiAwarenessContext"); aware.Find() == nil {
		aware.Call(^uintptr(3)) // por monitor, versión 2
	}
	w := &window{panel: p, end: end, done: done, dpi: 96, last: p.View(time.Now()), ips: myIPs(), fonts: map[int]uintptr{}}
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
	cursor, _, _ := user32.NewProc("LoadCursorW").Call(0, 32512)
	icon, _, _ := user32.NewProc("LoadIconW").Call(0, 32512)
	name := wide("Cabina18")
	c := wndClass{proc: syscall.NewCallback(w.handle), instance: inst, cursor: cursor, icon: icon, name: name}
	c.size = uint32(unsafe.Sizeof(c))
	if r, _, err := user32.NewProc("RegisterClassExW").Call(uintptr(unsafe.Pointer(&c))); r == 0 {
		return err
	}
	const useDefault = 0x80000000
	h, _, err := user32.NewProc("CreateWindowExW").Call(0, uintptr(unsafe.Pointer(name)), uintptr(unsafe.Pointer(wide("Cabina 18"))),
		winStyle, useDefault, useDefault, winW, winH, 0, 0, inst, 0)
	if h == 0 {
		return err
	}
	if f := user32.NewProc("GetDpiForWindow"); f.Find() == nil {
		if d, _, _ := f.Call(h); d != 0 {
			w.dpi = int(d)
		}
	}
	w.resize(h)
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
		v, ips := w.panel.View(time.Now()), w.ips
		if w.ticks++; v.Phone == "" && w.ticks%90 == 0 { // la red puede cambiar mientras espera
			ips = myIPs()
		}
		if v != w.last || ips != w.ips {
			w.last, w.ips = v, ips
			invalidateRect.Call(h, 0, 0)
		}
	case wmDpiChanged:
		w.dpi = int(wp & 0xFFFF)
		w.resize(h)
		invalidateRect.Call(h, 0, 0)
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

func (w *window) px(v int) int32 { return int32(v * w.dpi / 96) }

func (w *window) resize(h uintptr) {
	for k, f := range w.fonts {
		deleteObject.Call(f)
		delete(w.fonts, k)
	}
	r := rect{0, 0, w.px(winW), w.px(winH)}
	if f := user32.NewProc("AdjustWindowRectExForDpi"); f.Find() == nil {
		f.Call(uintptr(unsafe.Pointer(&r)), winStyle, 0, 0, uintptr(w.dpi))
	} else {
		adjustRect.Call(uintptr(unsafe.Pointer(&r)), winStyle, 0, 0)
	}
	setWindowPos.Call(h, 0, 0, 0, uintptr(r.right-r.left), uintptr(r.bottom-r.top), 0x16) // sin mover ni activar
}

func (w *window) font(size int) uintptr {
	f := w.fonts[size]
	if f == 0 {
		f, _, _ = createFont.Call(uintptr(-w.px(size)), 0, 0, 0, 600, 0, 0, 0, 1, 0, 0, 5, 0, uintptr(unsafe.Pointer(wide("Segoe UI"))))
		w.fonts[size] = f
	}
	return f
}

func (w *window) paint(h uintptr) {
	var ps paintStruct
	screen, _, _ := beginPaint.Call(h, uintptr(unsafe.Pointer(&ps)))
	defer endPaint.Call(h, uintptr(unsafe.Pointer(&ps)))
	width, height := uintptr(w.px(winW)), uintptr(w.px(winH))
	dc, _, _ := createDC.Call(screen)
	bmp, _, _ := createBitmap.Call(screen, width, height)
	oldBmp, _, _ := selectObject.Call(dc, bmp)
	oldFont, _, _ := selectObject.Call(dc, w.font(13))
	setBkMode.Call(dc, 1)
	w.draw(dc)
	bitBlt.Call(screen, 0, 0, width, height, dc, 0, 0, 0x00CC0020)
	selectObject.Call(dc, oldFont)
	selectObject.Call(dc, oldBmp)
	deleteObject.Call(bmp)
	deleteDC.Call(dc)
}

// labels son los botones 9 a 30, en el orden de la tabla del README.
var labels = [22]string{
	"Claxon", "Corneta", "◄ Izquierda", "Derecha ►", "Parqueo", "Remolque", "Motor", "Luces",
	"Altas", "Emergencia", "Limpiador", "Enganche", "Cámara", "Mapa", "Activar", "Retarder −",
	"Retarder +", "F. motor +", "F. motor −", "Crucero", "Crucero −", "Crucero +",
}

func (w *window) draw(dc uintptr) {
	v := w.last
	box := func(x, y, cx, cy int, color uintptr) {
		r := rect{w.px(x), w.px(y), w.px(x + cx), w.px(y + cy)}
		b, _, _ := createBrush.Call(color)
		fillRect.Call(dc, uintptr(unsafe.Pointer(&r)), b)
		deleteObject.Call(b)
	}
	text := func(s string, x, y, cx, cy, size int, color, flags uintptr) {
		r := rect{w.px(x), w.px(y), w.px(x + cx), w.px(y + cy)}
		selectObject.Call(dc, w.font(size))
		setTextColor.Call(dc, color)
		drawText.Call(dc, uintptr(unsafe.Pointer(wide(s))), ^uintptr(0), uintptr(unsafe.Pointer(&r)), flags|0x800) // 0x800: & normal
	}
	key := func(s string, x, y, cx, cy, size int, on bool) {
		bg, fg := uintptr(colKey), uintptr(colCream)
		if on {
			bg, fg = colAmber, colInk
		}
		box(x, y, cx, cy, bg)
		text(s, x, y, cx, cy, size, fg, dtCenter|dtMiddle)
	}
	box(0, 0, winW, winH, colBack)

	// Estado
	box(0, 0, winW, 66, colPanel)
	dot := func(ok bool) uintptr {
		if ok {
			return colGreen
		}
		return colRed
	}
	phone, vj := "Esperando el teléfono…", "Abriendo vJoy…"
	if v.Phone != "" {
		phone = "Teléfono conectado: " + v.Phone
	}
	switch {
	case v.Ready:
		vj = v.VJoy
	case v.Err != "":
		phone, vj = "Detenido", "Detenido"
	}
	text("●", 16, 8, 18, 26, 16, dot(v.Phone != ""), dtMiddle)
	text(phone, 36, 8, 420, 26, 16, colCream, dtMiddle)
	text("●", 560, 8, 18, 26, 16, dot(v.Ready), dtMiddle)
	text(vj, 580, 8, 130, 26, 16, colCream, dtMiddle)
	hint := "Si no conecta solo, escribe en la app: " + w.ips
	switch {
	case v.Phone != "":
		hint = "Aquí ves lo que mueves en el teléfono."
	case v.Err != "":
		hint = ""
	case w.ips == "":
		hint = "La PC no tiene red. Conéctala a la misma red que el teléfono."
	}
	text(hint, 16, 36, winW-32, 22, 13, colDim, dtMiddle)

	if v.Err != "" {
		text("No se puede continuar", 32, 96, winW-64, 34, 22, colAmber, dtMiddle)
		text(v.Err+"\n\nCuando lo arregles, cierra esta ventana y vuelve a abrir el programa.", 32, 142, winW-64, 220, 16, colCream, dtWordBreak)
		return
	}

	// Ejes
	axis := func(name, value string, y, from, size int) {
		text(name, 16, y, 80, 22, 14, colCream, dtMiddle)
		box(96, y+4, 180, 14, colInk)
		box(96+from, y+4, size, 14, colAmber)
		text(value, 280, y, 54, 22, 14, colAmber, dtRight|dtMiddle)
	}
	axis("Volante", fmt.Sprintf("%d°", v.Wheel), 80, 90+v.Wheel*84/450-6, 12)
	axis("Gas", fmt.Sprintf("%d%%", v.Gas), 108, 0, v.Gas*180/100)
	axis("Freno", fmt.Sprintf("%d%%", v.Brake), 136, 0, v.Brake*180/100)
	axis("Embrague", fmt.Sprintf("%d%%", v.Clutch), 164, 0, v.Clutch*180/100)

	// Palanca: R y LO a la izquierda, y las marchas bajas y altas de cada casilla
	box(16, 202, 318, 168, colPanel)
	text("MARCHA", 26, 210, 92, 20, 12, colDim, dtCenter|dtMiddle)
	text(v.Gear, 22, 238, 100, 60, 38, colAmber, dtCenter|dtMiddle)
	for i, s := range []string{"R", "LO", "1 / 5", "2 / 6", "3 / 7", "4 / 8"} {
		key(s, 130+i/2*67, 212+i%2*78, 60, 70, 16, v.Slot == i+1)
	}

	// Botones
	for i, s := range labels {
		key(s, 350+i%4*89, 80+i/4*49, 84, 43, 12, v.Lit>>(i+8)&1 == 1)
	}
	text("Deja esta ventana abierta mientras juegas. Al cerrarla se sueltan todos los controles.", 16, 374, winW-32, 24, 12, colDim, dtMiddle)
}
