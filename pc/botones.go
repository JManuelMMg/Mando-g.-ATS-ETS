package main

import "fmt"

// maxButtons son los botones que admite vJoy y los que lleva el paquete.
const maxButtons = 128

// mask son botones del 1 al 128, cada uno en un bit.
type mask [maxButtons / 32]uint32

func (m mask) has(b int) bool { return b >= 1 && b <= maxButtons && m[(b-1)/32]>>((b-1)%32)&1 == 1 }
func (m *mask) set(b int)     { m[(b-1)/32] |= 1 << ((b - 1) % 32) }
func (m mask) or(o mask) mask {
	for i := range m {
		m[i] |= o[i]
	}
	return m
}

// without quita los botones de o.
func (m mask) without(o mask) mask {
	for i := range m {
		m[i] &^= o[i]
	}
	return m
}

// only deja solo los botones de o.
func (m mask) only(o mask) mask { return m.without(m.without(o)) }

func bits(b ...int) (m mask) {
	for _, n := range b {
		m.set(n)
	}
	return
}

// String da los números de los botones pisados, o "-" si no hay.
func (m mask) String() (s string) {
	for b := 1; b <= maxButtons; b++ {
		if m.has(b) {
			s += fmt.Sprint(" ", b)
		}
	}
	if s == "" {
		return "-"
	}
	return s[1:]
}
