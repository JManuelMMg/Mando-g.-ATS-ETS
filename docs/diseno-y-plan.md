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

## Ejes vJoy
El volante usa todo el recorrido (1 a 32768, centro 16385). Los pedales salen del centro: suelto 16384, a fondo 32768. Un eje en el extremo bajo es, para el juego, una palanca empujada hacia arriba, y movía los menús. El paquete no cambia: la conversión la hace la PC (`axisValues`).

## Botones vJoy
1 R, 2 LO, 3 1/5, 4 2/6, 5 3/7, 6 4/8 (sostenidos), 7 rango HI, 8 splitter H (sostenidos), 9 claxon, 10 corneta (sostenidos), 11+ pulsos de 120 ms: 11 dir. izq, 12 dir. der, 13 freno parqueo, 14 freno remolque, 15 motor, 16 luces, 17 altas, 18 emergencia, 19 limpiador, 20 enganche, 21 cámara, 22 mapa, 23 activar, 24 retarder −, 25 retarder +, 26 freno motor +, 27 freno motor −, 28 crucero, 29 crucero −, 30 crucero +.

El rango se envía engranado o no según la regla de la placa: preseleccionado, entra al pasar por neutral.

## Las seis cajas (versión 1.1)
`Gearbox.kt` tiene la lista de cajas y modelos. Las tres H usan el mismo `Shifter`, con sus casillas; las secuenciales usan `Sequence` y la automática solo recuerda R, N o D. Los botones 1 a 6 conservan sitio y orden: R y las otras cinco casillas.

- **Botones nuevos:** 31 subir y 32 bajar. Las cajas sin H reutilizan 1 reversa, 2 neutral y 3 drive. vJoy necesita los 32.
- **Cambios en fila:** van de a uno con `Pulses` (120 ms pisado, 100 ms suelto), para que el juego no reciba subir y bajar a la vez. Mantener N vacía la fila y manda neutral. Si la app se pausa a mitad de un pulso, ese pulso no se repite al volver.
- **Eaton 13:** fuera de 5 a 8 no se manda el botón 8, y al entrar en rango bajo el splitter vuelve a L.
- **Cambio de caja:** solo en neutral y sin gas. Reinicia la palanca, el rango y el splitter, suelta lo sostenido y borra los pulsos pendientes.

**Protocolo, versión 2 (25 bytes):** los 20 de la versión 1 con el número de versión en 2, tipo de caja u8 (1 secuencial, 2 automática, 3 Eaton 10, 4 Eaton 13, 5 Eaton 18, 6 otras) y marcha en 4 bytes Latin-1 rellenos con ceros. La PC rechaza otro tamaño, otro tipo o una marcha con algo que no sea A-Z, 0-9 o `·`. La versión 1 sigue valiendo y cuenta como Eaton 18.

## Placas y modo secuencial (versión 1.2)
- **Placas:** `Model.groups` reparte las marchas en columnas y `CabinView.kt` las dibuja. `pc/cajas.go` repite la lista de modelos **en el mismo orden**, porque el paquete lleva el número de lugar; `pc/placas.go` repite el dibujo.
- **Raiden (versión 1.3):** cada grupo va en una fila, la palanca a la derecha, las reversas y N abajo, y el interruptor de modo dentro de la placa. Es el dibujo que pidió el usuario, con las casillas, la línea y el pomo de la Eaton 18.
- **Raiden 21 (versión 1.4):** en PALANCA es una H de R y siete posiciones por tres rangos, como la calcomanía de la Eaton 18 que mandó el usuario. El juego sigue en *Secuencial*: la app manda los botones 31 y 32 que falten para llegar a la marcha, y pasa por neutral (2) si así son menos o si entra o sale de reversa. El protocolo no cambia; el rango elegido no viaja, así que en neutral la ventana de la PC no marca rango.
- **Todas las Raiden en H (versión 1.5):** mismo control, con las marchas repartidas en rangos: 6, 6, 5+5, 6+6, 7+6, 5+5+5, 6+6+6, 7+7+7 y 8+7+7. Reemplaza la placa en filas de la 1.3. El reparto sale de `groups` en `Gearbox.kt` y `cajas.go`. La palanca solo entra en la columna que está bajo el dedo, para que un toque lejos no meta la marcha de enfrente.
- **Modo:** `Cab` guarda qué cajas van en SECUENCIAL (preferencia `modos`, por ejemplo `1,5`). En ese modo las H usan `Sequence` con `Box.steps` y `packet()` no incluye nunca los botones de `Shifter`. Cambiar de modo sigue la regla de cambiar de caja.
- **Automática en secuencial:** muestra M. La app no sabe la marcha y no la inventa.

**Protocolo, versión 3 (27 bytes):** los 20 de la versión 1 con el número de versión en 3, tipo de caja u8, modelo u8 (lugar en la lista desde 1; 0 en las cajas sin modelos), modo u8 (0 palanca, 1 secuencial) y marcha en 4 bytes. La PC rechaza el paquete si un campo no vale o si esa marcha no existe en esa caja, modelo y modo. Acepta también las versiones 1 y 2.

**Protocolo, versión 4 (59 bytes):** `C18` y 4; seq u32; los cuatro ejes u16; 128 botones en cuatro u32 (el primero, 1 a 32); 128 luces encendidas en pantalla en otros cuatro; y un byte para cada uno: caja, modelo, modo, nivel del retardador, su máximo, página del tablero (0 a 5) y nivel del freno de motor; al final, la marcha en 4 bytes. Las luces, los niveles y la página son para la ventana: el mando no los usa. La PC confirma con `C18OK` y un byte más, los botones que tiene vJoy (32 a 128); a las versiones 1 a 3 les contesta `C18OK` a secas, como antes.

## Retardador y placas por modelo (versión 1.6)
- **Una sola tabla:** `TABLE` en `Gearbox.kt` y `table` en `pc/modelos.go` son el mismo texto (lo comprueba `TestModelsMatchApp`): marca, nombre, marchas por grupo, reversas, niveles de retardador y nota. Los modelos nuevos van siempre al final de su lista, porque el orden viaja en el paquete.
- **Automática:** el modelo es opcional (0 = sin modelo). Sus marchas solo se enseñan; la marcha que viaja es R, N, D o M.
- **Nivel del retardador:** `Cab.setRetarder` manda 45 a 50 para 0 a 5, y desde el 5 los pulsos del 25 que falten; para bajar hasta el 6 o más, pulsos del 24. Van en su propia fila, de uno en uno, aparte de la de los cambios. Al cambiar de caja manda el 45. Si vJoy no tiene el 45, baja con el 24.
- **Versión:** si la tabla da varios niveles, el selector pregunta y lo guarda por caja (preferencia `retardadores`). El primer número de la lista es el de fábrica.
- **Dibujo:** con retardador, la placa entera se achica a 0,836 desde su esquina y el − y el + van a su derecha; el deslizador, debajo.

## Selectores de splitter y rango (versión 1.8)
`CabinView.selector` en la app y `chooser` en la PC dibujan el recuadro, la flecha y las teclas. Cada tecla va directo a su posición; el dibujo alterna o sube y baja un rango. Los botones 7 y 8 no cambian.

## Splitter en las Raiden (versión 1.9)
Lo pidió el usuario y reemplaza el reparto de las versiones 1.4 y 1.5. `Model.splits`, `at(slot, rango, high)` y `labels` en la app y `pairs` en `pc/cajas.go` reparten las marchas en pares: la mitad en LO y el resto en HI; con tres pares no hay rango. El juego sigue en *Secuencial*, con 31, 32 y 2. El rango y el splitter viajan solo como luces 7 y 8, para que la PC los enseñe: no aprietan esos botones.

## Lo encendido en el juego y splitter en todas las H (versión 1.11)
- **Splitter:** la Eaton 8LL y la Fuller RT 18 usan el mismo reparto; ya no hay H de tres rangos.
- **Complemento:** `juego/complemento.cpp`, con el SDK de telemetría de SCS (`juego/sdk`, licencia MIT). Se compila con `juego/compilar.sh`. Manda por UDP a 127.0.0.1:28461, al cambiar algo o cada 250 ms: `C18J`, 1, lo que se sabe u32, lo encendido u32 y nivel del retardador u8. El número de cada bit es el lugar en su tabla y en `Game.kt`.
- **PC:** agrega `J` y esos 9 bytes al final de la confirmación (`C18OK` y botones), y contesta en seguida si algo cambió. Las apps 1.6 a 1.10 ignoran lo que sobra. A los 3 segundos sin noticias deja de mandarlo.
- **App:** `Cab.follow` copia el estado sin mandar botones. Un control recién tocado espera 900 ms después de su último toque, para no saltar mientras el juego contesta. El paquete del teléfono no cambia.

## Volante, pestañas sin repetir y Eaton con splitter (versión 1.10)
- **Eaton 9, 11 y 15:** van con `splits`, como las Raiden. HI son sus ALTAS; si LO tiene un número impar de marchas, la primera va sola. Con tres reversas, LO da las dos lentas según el splitter y HI la rápida.
- **Pestañas:** cada función vive en una sola (lo comprueba `ninguna funcion se repite entre pestañas`). El retardador sigue también en la placa.
- **Volante:** `Wheel(turn, fast)`. Preferencias `giro` y `regreso_rapido`; si faltan o están dañadas, 540° y NORMAL. `Cab.setWheel` solo cambia con el volante suelto y centrado.

**Protocolo, versión 5 (61 bytes):** los 59 de la versión 4 con el número de versión en 5, giro u8 en decenas de grados (36, 54, 72 o 90) y regreso u8 (0 NORMAL, 1 RÁPIDO). La PC rechaza otros valores. Con las versiones 1 a 4 dibuja 900°.

## Deslizadores y perilla de luces (versión 1.7)
- **Deslizadores:** `CabinView.slide` y `grabSlide` sirven para limpiaparabrisas, retardador y freno de motor, en la placa y en el tablero. El nivel sigue al dedo en pantalla y se manda una vez, al soltar; un gesto cancelado no manda nada. No pasan por el gesto de cambiar de página.
- **Perilla de luces:** `Cab.setBeam`. OFF, POSICIÓN y BAJAS son directos (42 a 44). ALTAS es un interruptor en el juego (17): va después de las bajas y se apaga antes de salir. Van de a uno con `InLine`, igual que el retardador.
- El protocolo no cambia.

**Prueba cruzada:** `GearboxTest.kt` escribe `android/app/build/paquetes.bin` con un paquete por marcha de cada caja y modo. `PAQUETES=ruta go test ./...` comprueba que la PC los acepte todos.

## Ventana de la PC
Solo muestra lo que llega del teléfono; no manda nada de vuelta, así que no cambian la app ni el protocolo. Los botones 11 en adelante viajan como pulsos, por lo que se ve el toque y no si el interruptor quedó encendido.
La ventana repite las dos pantallas de la app con las medidas de `CabinView.kt` (`pc/escena.go`) y un encabezado de conexiones. Dibuja Go y Windows solo muestra la imagen: así se ve igual que el teléfono y se puede probar sin Windows (`CAPTURAS=carpeta go test ./...` guarda las vistas). Repinta solo la parte que cambió.
Un navegador por dentro gastaría mucha más memoria; se descartó.

**Elegir teléfono:** la app pregunta `C18?` una vez por segundo mientras nadie le confirma; con eso la PC arma la lista. Solo el bucle de red usa el mando, así que la ventana le manda la elección por un canal.

**Bluetooth:** se usa la red PAN que comparte el teléfono. La app ya pregunta en todas sus redes, por lo que no hay que cambiarla. Un enlace Bluetooth directo (RFCOMM) pediría permisos, otra versión de la app y código nuevo en los dos lados.

## Tareas
1. Lógica pura con pruebas: palanca, pedales, volante, paquete, pulsos.
2. Programa de PC con pruebas: decodificar, orden, corte a 500 ms, un solo teléfono, vJoy.
3. Vista y actividad; capturas con Robolectric comparadas con la maqueta.
4. Prueba de punta a punta teléfono simulado → programa.
5. APK firmado, .exe, guía de instalación.

## Casos a cuidar
Dedo que sale de la pantalla; cambiar de pantalla con el gas pisado; app en segundo plano; Wi-Fi que se corta; paquetes viejos o basura; reinicio de la app (seq vuelve a 0).
