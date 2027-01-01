#!/bin/sh
# Compila el complemento de ATS. Necesita MinGW (apt install mingw-w64).
set -e
cd "$(dirname "$0")"
x86_64-w64-mingw32-windres complemento.rc -O coff -o complemento.res
x86_64-w64-mingw32-g++ -O2 -Wall -Wextra -shared -static -s -fno-exceptions -fno-rtti -Wl,--no-insert-timestamp \
    -o ../descargas/Cabina18-ATS.dll complemento.cpp complemento.def complemento.res -lws2_32
rm complemento.res
