//go:build !windows

package main

import "errors"

func openVJoy() (Pad, error) { return nil, errors.New("vJoy solo existe en Windows; usa -prueba") }

func onSessionEnd(func()) {}
