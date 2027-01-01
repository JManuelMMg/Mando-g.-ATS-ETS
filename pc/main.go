// Cabina 18 para PC: recibe el teléfono por Wi-Fi y mueve un mando vJoy.
package main

import (
	"context"
	"errors"
	"flag"
	"fmt"
	"net"
	"os"
	"os/signal"
	"syscall"
	"time"
)

func main() {
	test := flag.Bool("prueba", false, "muestra lo que llega sin usar vJoy")
	count := flag.Int("botones", maxButtons, "con -prueba, cuántos botones tiene el mando")
	flag.Parse()
	fmt.Println("CABINA 18 - programa para la PC")
	ctx, end := context.WithCancel(context.Background())
	// Para la consola de pruebas: Ctrl+C también suelta los controles.
	ctx, _ = signal.NotifyContext(ctx, os.Interrupt, syscall.SIGTERM)
	panel, done := &Panel{orders: make(chan string, 8)}, make(chan struct{})
	var err error
	go func() {
		defer close(done)
		if err = run(ctx, *test, *count, panel); err != nil {
			fmt.Println("ERROR:", err)
			panel.fail(err)
		}
	}()
	show(panel, end, done)
	select {
	case <-done:
		if err == nil {
			return
		}
	default:
	}
	os.Exit(1)
}

func run(ctx context.Context, test bool, count int, panel *Panel) error {
	var pad Pad = &printPad{buttons: min(max(count, 32), maxButtons)}
	if !test {
		p, err := openVJoy()
		if err != nil {
			return err
		}
		pad = p
		fmt.Println("vJoy listo.")
		panel.setReady("vJoy listo")
	} else {
		panel.setReady("Prueba, sin vJoy")
	}
	panel.setButtons(pad.Buttons())
	if n := maxButtons - pad.Buttons(); n > 0 {
		fmt.Printf("AVISO: a vJoy le faltan %d botones. Pon 128 en Configure vJoy.\n", n)
	}
	pad = panelPad{pad, panel}
	conn, err := net.ListenUDP("udp4", &net.UDPAddr{Port: port})
	if err != nil {
		err = fmt.Errorf("no pude abrir el puerto %d (¿ya está abierto el programa?): %w", port, err)
		return errors.Join(err, release(pad))
	}
	defer conn.Close()
	// Si el puerto está ocupado, todo sigue igual pero sin saber del juego.
	if c, err := net.ListenUDP("udp4", &net.UDPAddr{IP: net.IPv4(127, 0, 0, 1), Port: gamePort}); err == nil {
		defer c.Close()
		go panel.game.listen(c)
	} else {
		fmt.Println("AVISO: no podré leer el estado del juego:", err)
	}
	fmt.Println("Esperando el teléfono. Si no conecta solo, escribe en la app una de estas IP:")
	for _, ip := range localIPs() {
		fmt.Println("   ", ip)
	}
	return serve(ctx, conn, &Session{pad: pad, orders: panel.orders, see: panel.see, game: &panel.game}, func(ip string) {
		panel.setPhone(ip)
		if ip != "" {
			fmt.Println("Teléfono conectado: " + ip)
		} else {
			fmt.Println("Teléfono desconectado. Controles sueltos.")
		}
	})
}

// serve atiende al teléfono hasta que se cancela ctx o algo falla. Es lo único
// que usa el mando, y al salir lo suelta: ningún paquete puede pisarlo después.
// Avisa con phone la IP del teléfono que se conecta, o "" cuando se pierde.
func serve(ctx context.Context, conn *net.UDPConn, s *Session, phone func(ip string)) (err error) {
	defer func() { err = errors.Join(err, release(s.pad)) }()
	buf := make([]byte, 128)
	for ctx.Err() == nil {
		select {
		case ip := <-s.orders:
			if lost, err := s.Only(ip); err != nil {
				return err
			} else if lost {
				phone("")
			}
		default:
		}
		conn.SetReadDeadline(time.Now().Add(100 * time.Millisecond))
		n, from, err := conn.ReadFromUDP(buf)
		now := time.Now()
		var ne net.Error
		switch {
		case errors.Is(err, net.ErrClosed):
			return err
		case err != nil && !(errors.As(err, &ne) && ne.Timeout()):
			// En Windows llega un error si el teléfono cerró su puerto; no es grave.
			time.Sleep(5 * time.Millisecond)
		case err == nil && string(buf[:n]) == "C18?":
			s.seen(from.IP.String(), now)
			conn.WriteToUDP([]byte("C18!"), from)
		case err == nil:
			fresh := s.phone == ""
			ack, err := s.Packet(from.String(), buf[:n], now)
			if err != nil {
				return err
			}
			if s.phone == from.String() {
				s.seen(from.IP.String(), now)
			}
			if fresh && s.phone != "" {
				phone(from.IP.String())
			}
			// Lo que cambió en el juego se dice en seguida, sin esperar la siguiente confirmación.
			news := s.game.tail(now)
			if ack || news != s.told && s.phone == from.String() {
				s.told = news
				out := reply(buf[:n], s.pad)
				if n >= packetSize4 {
					out = append(out, news...)
				}
				conn.WriteToUDP(out, from)
			}
		}
		lost, err := s.Tick(now)
		if err != nil {
			return err
		}
		if lost {
			phone("")
		}
	}
	return nil
}

func localIPs() (out []string) {
	addrs, _ := net.InterfaceAddrs()
	for _, a := range addrs {
		if n, ok := a.(*net.IPNet); ok && n.IP.To4() != nil && !n.IP.IsLoopback() && !n.IP.IsLinkLocalUnicast() {
			out = append(out, n.IP.String())
		}
	}
	return
}

type printPad struct {
	last    State
	buttons int
}

func (p *printPad) Apply(s State) error {
	s = State{Wheel: s.Wheel, Gas: s.Gas, Brake: s.Brake, Clutch: s.Clutch, Box: s.Box, Gear: s.Gear, Buttons: s.Buttons} // lo que no mueve nada no cuenta
	if s != p.last {
		fmt.Printf("volante %5d  gas %5d  freno %5d  embrague %5d  caja %d marcha %-4s  botones %s\n", s.Wheel, s.Gas, s.Brake, s.Clutch, s.Box, s.Gear, s.Buttons)
	}
	p.last = s
	return nil
}

func (p *printPad) Buttons() int   { return p.buttons }
func (p *printPad) Release() error { return nil }
