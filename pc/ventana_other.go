//go:build !windows

package main

// Sin Windows no hay ventana: se usa solo para pruebas, desde la consola.
func show(_ *Panel, _ func(), done <-chan struct{}) { <-done }
