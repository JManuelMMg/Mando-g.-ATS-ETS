// Cabina 18 para PC: recibe el teléfono por Wi-Fi y mueve un mando vJoy.
package main

import (
	"bufio"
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
	flag.Parse()
	fmt.Println("CABINA 18 - programa para la PC")
	fmt.Println()
	// Ctrl+C llega como Interrupt; la X de la ventana, como SIGTERM. Con la X,
	// Windows espera unos segundos a que el proceso termine y luego lo mata.
	base, end := context.WithCancel(context.Background())
	ctx, unhook := signal.NotifyContext(base, os.Interrupt, syscall.SIGTERM)
	done := make(chan struct{})
	onSessionEnd(func() { end(); <-done })
	err := run(ctx, *test)
	close(done)
	unhook() // desde aquí Ctrl+C y la X cierran sin más
	if err != nil {
		fmt.Println("\nERROR:", err)
		fmt.Println("\nPresiona Enter para cerrar.")
		bufio.NewReader(os.Stdin).ReadString('\n')
		os.Exit(1)
	}
}

func run(ctx context.Context, test bool) error {
	var pad Pad = &printPad{}
	if !test {
		p, err := openVJoy()
		if err != nil {
			return err
		}
		pad = p
		fmt.Println("vJoy listo.")
	}
	conn, err := net.ListenUDP("udp4", &net.UDPAddr{Port: port})
	if err != nil {
		err = fmt.Errorf("no pude abrir el puerto %d (¿ya está abierto el programa?): %w", port, err)
		return errors.Join(err, release(pad))
	}
	defer conn.Close()
	fmt.Println("Esperando el teléfono. Si no conecta solo, escribe en la app una de estas IP:")
	for _, ip := range localIPs() {
		fmt.Println("   ", ip)
	}
	fmt.Println("\nDeja esta ventana abierta mientras juegas.")
	return serve(ctx, conn, &Session{pad: pad}, func(s string) { fmt.Println(s) })
}

// serve atiende al teléfono hasta que se cancela ctx o algo falla. Es lo único
// que usa el mando, y al salir lo suelta: ningún paquete puede pisarlo después.
func serve(ctx context.Context, conn *net.UDPConn, s *Session, log func(string)) (err error) {
	defer func() { err = errors.Join(err, release(s.pad)) }()
	buf := make([]byte, 64)
	for ctx.Err() == nil {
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
			conn.WriteToUDP([]byte("C18!"), from)
		case err == nil:
			fresh := s.phone == ""
			ack, err := s.Packet(from.String(), buf[:n], now)
			if err != nil {
				return err
			}
			if fresh && s.phone != "" {
				log("Teléfono conectado: " + from.IP.String())
			}
			if ack {
				conn.WriteToUDP([]byte("C18OK"), from)
			}
		}
		lost, err := s.Tick(now)
		if err != nil {
			return err
		}
		if lost {
			log("Teléfono desconectado. Controles sueltos.")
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

type printPad struct{ last State }

func (p *printPad) Apply(s State) error {
	s.Seq = 0
	if s != p.last {
		fmt.Printf("volante %5d  gas %5d  freno %5d  embrague %5d  botones %032b\n", s.Wheel, s.Gas, s.Brake, s.Clutch, s.Buttons)
	}
	p.last = s
	return nil
}

func (p *printPad) Release() error { return nil }
