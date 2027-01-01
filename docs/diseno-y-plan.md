# Cabina 18 – diseño y plan

**Para qué:** manejar American Truck Simulator 1.62 desde un Android: volante con el dedo, caja de 18 velocidades como la placa Eaton Fuller, pedales deslizantes y tablero.

## Decisiones
- App Android nativa, volante con el dedo, diseño de las maquetas "Cabina" y "Tablero".
- Kotlin con una sola vista dibujada (sin librerías); programa de PC en Go (un .exe, sin instalar nada más que vJoy); Wi-Fi local por UDP.

## Enfoques considerados
1. Web en Chrome: más rápida, pero no es app. Descartada.
2. **App nativa + programa de PC: elegida.**
3. Mando Bluetooth: depende de cada teléfono.

## Protocolo (UDP 28460)
- Teléfono → PC, 16 bytes: `C18` + versión 1, seq u32, volante u16, gas u16, freno u16, embrague u16 … seguido de botones u32 (20 bytes en total, big-endian). 60 por segundo. Siempre viaja el estado completo, así perder un paquete no deja nada pegado.
- PC → teléfono: `C18OK` cada 250 ms al teléfono activo. Búsqueda: el teléfono difunde `C18?` y la PC responde `C18!`.
- Si la PC pasa 500 ms sin paquetes, suelta todos los controles y centra el volante. Solo obedece a un teléfono a la vez.

## Botones vJoy
1 R, 2 LO, 3 1/5, 4 2/6, 5 3/7, 6 4/8 (sostenidos), 7 rango HI, 8 splitter H (sostenidos), 9 claxon, 10 corneta (sostenidos), 11+ pulsos de 120 ms: 11 dir. izq, 12 dir. der, 13 freno parqueo, 14 freno remolque, 15 motor, 16 luces, 17 altas, 18 emergencia, 19 limpiador, 20 enganche, 21 cámara, 22 mapa, 23 activar, 24 retarder −, 25 retarder +, 26 freno motor +, 27 freno motor −, 28 crucero, 29 crucero −, 30 crucero +.

El rango se envía engranado o no según la regla de la placa: preseleccionado, entra al pasar por neutral.

## Ventana de la PC
Solo muestra lo que llega del teléfono; no manda nada de vuelta, así que no cambian la app ni el protocolo. Los botones 11 en adelante viajan como pulsos, por lo que se ve el toque y no si el interruptor quedó encendido.
Opciones vistas: navegador por dentro (gasta mucha memoria), biblioteca gráfica (dependencia grande) y **ventana propia de Windows con user32 y gdi32: elegida**, sin nada que instalar.

## Tareas
1. Lógica pura con pruebas: palanca, pedales, volante, paquete, pulsos.
2. Programa de PC con pruebas: decodificar, orden, corte a 500 ms, un solo teléfono, vJoy.
3. Vista y actividad; capturas con Robolectric comparadas con la maqueta.
4. Prueba de punta a punta teléfono simulado → programa.
5. APK firmado, .exe, guía de instalación.

## Casos a cuidar
Dedo que sale de la pantalla; cambiar de pantalla con el gas pisado; app en segundo plano; Wi-Fi que se corta; paquetes viejos o basura; reinicio de la app (seq vuelve a 0).
