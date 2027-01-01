# Mando G. para ATS y ETS

Convierte un teléfono Android en la cabina de un camión para **American Truck Simulator**: volante, seis tipos de caja de velocidades, pedales deslizantes y tablero. La app se llama **Cabina 18** y se conecta a la PC por Wi-Fi.

![Cabina con volante, palanca y pedales](docs/capturas/cabina.jpg)

![Página principal del tablero](docs/capturas/pagina-1-principal.jpg)

![Ventana del programa de la PC](docs/capturas/pc.png)

![Lista de teléfonos y conexión por Wi-Fi o Bluetooth](docs/capturas/pc-conexiones.png)

## Qué hace
- **Volante** que se gira con el dedo, y vuelve solo al centro. Eliges cuánto gira y qué tan rápido vuelve. Ver [Volante](#volante).
- **Seis cajas de velocidades:** cada una con su placa y con modo PALANCA o SECUENCIAL. Ver [Las seis cajas](#las-seis-cajas).
- **Embrague, freno y gas** deslizantes, con varios dedos a la vez.
- **Tablero en seis páginas:** motor, luces, limpiaparabrisas por niveles, estrobos, frenos, ejes, cabina, cámaras, radio y más. Ver [Tablero](#tablero).
- **Retardador por niveles,** en la placa de la caja y en el tablero. Ver [Retardador](#retardador).
- **Ventana en la PC:** se ve igual que el teléfono y muestra en vivo lo que mueves. Es solo para ver; todo se maneja desde el teléfono.
- **Lee el juego:** con el complemento de ATS, el teléfono muestra lo que está encendido de verdad. Ver [Lo encendido en el juego](#lo-encendido-en-el-juego).
- **Conexiones:** el encabezado dice qué teléfono maneja y por dónde. En *Conexiones* ves los teléfonos con la app abierta, eliges uno, lo desconectas o buscas de nuevo.
- **Seguro:** si se corta la conexión medio segundo, suelta los pedales y centra el volante. También lo hace al cerrar el programa de la PC.

## Estado
Versión 1.11. La 1.5 ya funciona dentro de **ATS 1.62** con vJoy y teclado. Lo nuevo desde entonces (botones 33 a 122, ajustes del volante, lectura del juego, páginas del tablero, deslizadores, perilla de luces, retardador por niveles y placas nuevas) solo tiene pruebas automáticas: falta usarlo con un teléfono, vJoy y el juego. En Euro Truck Simulator 2 no se ha probado.

## Cómo funciona
```
Teléfono (app) --Wi-Fi, UDP 28460--> Cabina18-PC.exe --> vJoy --> juego
Teléfono (app) <--- lo que está encendido --- Cabina18-PC.exe <-- Cabina18-ATS.dll <-- juego
```

| Carpeta | Contenido |
|---|---|
| `descargas/` | App (`.apk`), programa para la PC (`.exe`) y complemento de ATS (`.dll`) |
| `android/` | Código de la app, en Kotlin |
| `pc/` | Código del programa de la PC, en Go |
| `juego/` | Código del complemento de ATS, en C++ |
| `docs/` | Diseño, capturas, licencias y modelos 3D |

## Las seis cajas

Toca el botón de la esquina, abajo a la izquierda del volante. Muestra la caja en uso y abre las seis opciones. La elección queda guardada; de fábrica viene la Eaton 18. Para cambiar hay que estar en neutral y sin gas: si no, la app lo avisa.

![Elegir la caja](docs/capturas/selector.jpg)

| Caja | Cómo se maneja | Ejemplos |
|---|---|---|
| **1. Secuencial** | Palanca en H con splitter y rango | Raiden de 5, 6, 10, 12, 13, 15, 18, 21, 22 y 18 + RET |
| **2. Automática** | Selector R, N, D y botones + y −. Puedes elegir el modelo para ver sus marchas | 34 modelos: Allison, Caterpillar, Eaton UltraShift y Endurant, PACCAR, Detroit, Mack, Volvo, Scania y Raiden |
| **3. Eaton Fuller 10** | Palanca en H con rango | FRO-15210C, FRO-16210C |
| **4. Eaton Fuller 13** | H con rango; el splitter solo sirve de 5 a 8 | RTLO-16913A, RTLO-18913A, RTLO-20913A |
| **5. Eaton Fuller 18** | H con rango y splitter | RTLO-18918B, RTLO-20918B, RTLO-22918B |
| **6. Otras** | Eaton y Fuller: palanca en H. Maxitorque y Mack: placa con todas las marchas y palanca de subir y bajar | Eaton 8LL, 9, 11 y 15; Fuller RT 18; Maxitorque 5, 6, 10 y 12; Mack T-306, T-309, T-310, T-313 y T-318 |

### Raiden 21

| PALANCA | SECUENCIAL |
|---|---|
| ![Raiden 21 en palanca](docs/capturas/caja-1-raiden-21-palanca.jpg) | ![Raiden 21 en secuencial](docs/capturas/caja-1-raiden-21-secuencial.jpg) |

### Palanca en H de las Raiden y las Eaton de Otras

En PALANCA, todas las Raiden y las Eaton 8LL, 9, 11 y 15 y Fuller RT 18 se manejan con una **H como la de la Eaton 18**.

**Todas llevan splitter y rango.** Cada posición tiene un par de marchas por rango: con el splitter en **L** da la baja del par y en **H** la alta (L1 y L2, L3 y L4…). La placa escribe la que da ahora. El splitter cambia al momento, también con la marcha puesta; el rango entra al pasar por neutral. En el juego no hay que asignar nada más: la app manda los cambios de subir y bajar que hagan falta.

![Las demás Raiden en palanca](docs/capturas/raiden-h.jpg)

| Raiden | Rango LO | Rango HI | Reversa |
|---|---|---|---|
| 5 | L1 a L6 | sin rango | R |
| 6 | L1 a L6 | sin rango | RL con el splitter en L, RH en H |
| 10 | L1 a L6 | L7 a L10 | R |
| 12 | L1 a L6 | L7 a L12 | RL en LO, RH en HI |
| 13 | L1 a L8 | L9 a L13 | R |
| 15 | L1 a L8 | L9 a L15 | R |
| 18 | L1 a L10 | L11 a L18 | R |
| 21 | L1 a L12 | L13 a L21 | RL en LO, RH en HI |
| 22 | L1 a L12 | L13 a L22 | R |
| 18 + RET (20 marchas) | L1 a L10 | L11 a L20 | R |

La L13, la L15 y la L21, cuando son la última, no tienen par: dan lo mismo en H y en L.

![Las Eaton de Otras en palanca](docs/capturas/eaton-h.jpg)

Con splitter, cada par va como *L / H*:

| Caja | Rango LO | Rango HI | Reversa |
|---|---|---|---|
| Eaton 8LL | LL / L · 1 / 2 · 3 / 4 | 5 / 6 · 7 / 8 | R1 / R2 en LO, R3 en HI |
| Eaton 9 | L sola · 1 / 2 · 3 / 4 | 5 / 6 · 7 / 8 | RL en LO, RH en HI |
| Eaton 11 | LL1 sola · L / LL2 · 1 / 2 · 3 / 4 | 5 / 6 · 7 / 8 | R1 / R2 en LO, R3 en HI |
| Eaton 15 | DR1 / DR2 · DR3 / 1 · DR4 / 2 · DR5 / 3 · 4 / 5 | 6 / 7 · 8 / 9 · 10 sola | RDR / RL en LO, RH en HI |
| Fuller RT 18 | L1 / L2 · y así hasta L9 / L10 | L11 / L12 · y así hasta L17 / L18 | R1 en LO, R2 en HI |

Las marchas *solas* dan lo mismo en L y en H.

La reversa que entra depende del rango: en LO, la más lenta.

Este reparto es de la app, para manejarlas cómodo; el juego solo recibe subir, bajar y neutral.

- **Rango:** toca su tecla arriba a la derecha de la placa.
- **Como en la 18, el rango se prepara antes:** con una marcha puesta dice *ESPERA* y entra al pasar por neutral. En la 21, de L12 a L13: pon HI y L, y lleva la palanca a la primera posición.
- **Neutral:** suelta la palanca en el centro. Dejar el dedo quieto ahí empareja la caja.
- **Franja gris vacía:** ese rango no tiene marcha ahí (L11 y L12 en la Raiden 21 solo existen en LO). Si llevas la palanca, queda en N.
- **Saltar marchas:** el juego cambia de una en una, así que la app manda sola los cambios que falten, uno cada 0,22 segundos. De una marcha a la siguiente es un solo cambio. En ATS la transmisión va en *Secuencial*, igual que en los dos modos.

### Las demás

| PALANCA | SECUENCIAL |
|---|---|
| ![Automática](docs/capturas/caja-2-automatica-palanca.jpg) | ![Automática en secuencial](docs/capturas/caja-2-automatica-secuencial.jpg) |
| ![Eaton 10](docs/capturas/caja-3-eaton-10-palanca.jpg) | ![Eaton 10 en secuencial](docs/capturas/caja-3-eaton-10-secuencial.jpg) |
| ![Eaton 13](docs/capturas/caja-4-eaton-13-palanca.jpg) | ![Eaton 13 en secuencial](docs/capturas/caja-4-eaton-13-secuencial.jpg) |
| ![Eaton 18](docs/capturas/caja-5-eaton-18-palanca.jpg) | ![Eaton 18 en secuencial](docs/capturas/caja-5-eaton-18-secuencial.jpg) |
| ![Mack T-318](docs/capturas/caja-6-mack-t-318-palanca.jpg) | ![Maxitorque 12](docs/capturas/caja-6-maxitorque-12-palanca.jpg) |

La última fila son dos de la caja **6. Otras**, las dos en PALANCA.

### Automáticas con su propia placa

Al elegir AUTOMÁTICA sale la lista de modelos. Cada placa enseña sus marchas y sus reversas. Solo se ilumina R, N, D o M: el juego no le dice a la app qué número lleva puesto. La reversa se ilumina únicamente si la caja tiene una sola. Con **SIN MODELO** queda el selector grande de antes.

![Lista de automáticas](docs/capturas/selector-automaticas.jpg)

![Placas de automáticas](docs/capturas/automaticas.jpg)

Las reversas pueden cambiar con la versión de la caja: el UltraShift 10 VCS trae 3; el mDRIVE HD 13 trae 3 en la TMD13AFO y 4 en la TMD13AFD.

### Modo PALANCA o SECUENCIAL

El botón **MODO**, abajo a la derecha del volante, cambia la forma de manejar la caja. En las Raiden y las Eaton de Otras está dentro de la placa: **PALANCA | SECUENCIAL**. Cada caja recuerda el suyo; de fábrica todas vienen en PALANCA. Para cambiarlo hay que estar en neutral y sin gas.

| Caja | PALANCA | SECUENCIAL | Al cambiar de modo, en ATS |
|---|---|---|---|
| 1. Secuencial y 6. Otras | Palanca en H; en Maxitorque y Mack, placa con todas las marchas y palanca | Número y palanca más grandes | **Nada:** siempre va en *Secuencial* |
| 2. Automática | Selector R, N, D y botones + y − | Subir, bajar y N; muestra **M** | Pon *Secuencial*. Al volver, *Automática* |
| 3, 4 y 5. Eaton 10, 13 y 18 | Palanca en H | Subir, bajar y N, con la placa en chico | Pon *Secuencial*. Al volver, *Palanca en H* con la distribución de esa caja |

En SECUENCIAL el teléfono solo manda subir (31), bajar (32) y neutral (2). Si cambias el modo en el teléfono y no en el juego, los cambios no entrarán bien.

Orden de las marchas en SECUENCIAL:
- **Eaton 10:** 1 a 10. Reversa: RL, RH.
- **Eaton 13:** L, 1, 2, 3, 4, 5L, 5H, 6L, 6H, 7L, 7H, 8L, 8H. Reversa: RL, RH.
- **Eaton 18:** LL, LH, 1L, 1H y así hasta 8L, 8H. Reversa: R1L, R1H, R2L, R2H.

### Lo que conviene saber

**Al subir y bajar, la marcha es un cálculo de la app.** El juego no le dice en cuál va el camión, así que puede desfasarse, por ejemplo si cambias con el teclado, se corta la señal o abres la app con una marcha puesta. Para emparejarlas, **mantén pulsado N** (en las Raiden y las Eaton de Otras, el centro de la H) hasta que salga *Caja emparejada en N*: manda neutral al juego y deja la app en N.

- **Subir y bajar:** cada empujón es un cambio; la palanca vuelve sola al centro. Bajar desde N entra en reversa. Los cambios rápidos se mandan en fila, uno cada 0,22 segundos, para que ninguno se pierda.
- **Raiden "5 VEL.":** trae 6 marchas aunque diga 5, y la app usa 6.
- **Automática:** muestra R, N o D, y M en secuencial, porque la marcha la sabe solo el juego.
- **Selectores de splitter y rango:** van arriba de la placa, cada uno en su recuadro. Toca **H** o **L**, y **HI** o **LO** para ir directo. Tocar el dibujo de la perilla también cambia. El splitter sale en la Eaton 13, la 18, las Raiden, las Eaton de Otras y la Fuller; la Eaton 10 solo lleva rango.
- **Las H:** si cambias el rango con una marcha puesta, entra al pasar por neutral. En la de 13, al pasar a rango bajo el splitter vuelve a L.

La ventana de la PC dibuja la misma placa y la misma página del tablero, con el modelo, el modo, la marcha y los niveles del teléfono.

![Las cajas en la ventana de la PC](docs/capturas/pc-cajas.png)

## Retardador

Si la caja lleva retardador, su placa muestra un deslizador pequeño, el nivel y los botones + y −.

- **Desliza o toca un número:** el nivel se manda al soltar el dedo. **+ y −** mueven un nivel.
- El mismo nivel aparece en el tablero, en *FRENOS Y EJES*.
- Los niveles 0 a 5 usan los botones 45 a 50. En las Allison de 6 o 10 niveles, del 6 en adelante la app manda el 5 y luego pulsos del botón 25.
- Al cambiar de caja vuelve a 0.
- **Si depende de la versión, la app lo pregunta** al elegir la caja (*¿Tu caja lleva retardador?*) y lo recuerda para esa caja. Para cambiarlo, vuelve a elegirla.
- El nivel es lo último que tocaste en la app; el juego no lo avisa. Si no coincide, toca 0.

![Pregunta de la versión](docs/capturas/retardador-version.jpg)

| Caja | Niveles |
|---|---|
| Raiden 18 + RET | 5 |
| Raiden 21 | 5 de fábrica; sin retardador si la tuya no es + RET |
| Raiden 6, 12 y 13 | Se pregunta: no o 5 |
| Eaton Fuller 10; Eaton 8LL, 9, 11 y 15; UltraShift y Endurant; Scania GA867 | Se pregunta: no o 3 |
| Eaton Fuller 13 y 18 | Se pregunta: no, 3 (versiones R) o 4 (Super 13R y Super 18R) |
| Fuller RT 18, Caterpillar CX31 | 3 |
| Allison 4000 / 4500 y 4700 RDS | Se pregunta: 3 o 6 |
| Allison 8 y 12 | 10 |
| Allison 15 y 16, Volvo I-Shift 12 (2 rev.) | 2 |
| Volvo I-Shift 12 y 14 | Se pregunta: no o 4 |
| Scania Opticruise 12 y 14 | Se pregunta: no o 5 |
| Raiden DynamicPerform 12 y 16 | Se pregunta: no o 3 |
| Las demás | No llevan: la placa no muestra deslizador |

En ATS, asigna también los botones 24 (retardador −) y 25 (retardador +).

## Volante

Los ajustes están en el tablero, en la pestaña *JUEGO*:

- **GIRO DEL VOLANTE:** 360°, 540°, 720° o 900° de tope a tope. De fábrica, 540° (270° por lado), también al actualizar. Con cualquiera, el tope manda el 100 % del eje y el dibujo gira lo mismo que tu dedo. Con menos giro, el camión responde con menos movimiento.
- **REGRESO AL CENTRO:** NORMAL (700° por segundo) o RÁPIDO (1200°). De fábrica, NORMAL.
- Los dos quedan guardados. Solo se cambian con el volante suelto y centrado; si no, la app lo avisa.
- Si se pierde la señal, la PC centra el volante de inmediato, sin importar el ajuste.

![Ajustes del volante](docs/capturas/pagina-6-juego.jpg)

## Tablero

Las pestañas de abajo cambian de página; también puedes deslizar el dedo. Cada función está en una sola pestaña. El retardador está además en la placa de la caja, para usarlo mientras manejas.

| | |
|---|---|
| ![Principal](docs/capturas/pagina-1-principal.jpg) | ![Luces y clima](docs/capturas/pagina-2-luces-y-clima.jpg) |
| ![Frenos y ejes](docs/capturas/pagina-3-frenos-y-ejes.jpg) | ![Cabina](docs/capturas/pagina-4-cabina.jpg) |
| ![Cámaras y radio](docs/capturas/pagina-5-camaras-y-radio.jpg) | ![Juego](docs/capturas/pagina-6-juego.jpg) |

- **Interruptores deslizantes,** de metal con botón negro: limpiaparabrisas, retardador y freno de motor. Arriba dicen el estado: APAGADO, NIVEL 1, NIVEL 2… Desliza o toca un número; se manda al soltar el dedo. Sobre ellos, mover el dedo no cambia de página.
- **Perilla de luces,** en *LUCES Y CLIMA*: gira entre OFF, POSICIÓN, BAJAS y ALTAS. Gírala o toca un estado: usa los botones 42, 43, 44 y 17; asígnalos en ATS. Tocar el centro pasa a la siguiente luz con el botón 16, como la tecla de luces del juego, sin llegar a ALTAS.
- **Limpiaparabrisas:** apagado y cuatro niveles. Algunos camiones pueden tener menos niveles.
- **Luces de los botones:** con el complemento de ATS, muchas muestran lo que está encendido en el juego. Ver [Lo encendido en el juego](#lo-encendido-en-el-juego). Las demás son lo último que se tocó en la app.
- **Botones apagados:** si vJoy tiene menos de 128 botones, los que no alcanzan se ven apagados.

## Lo encendido en el juego

Con el complemento `Cabina18-ATS.dll` ([cómo se instala](#4-complemento-de-ats)), el juego le dice al teléfono qué está encendido. Si lo prendes con el teclado, se prende en la app; si lo prendes en la app y el juego no hace caso, la luz de la app se apaga sola en un segundo. Casi siempre eso quiere decir que el botón no está asignado en ATS.

| Se lee del juego | No lo dice el juego: se ve lo último que tocaste |
|---|---|
| Motor y sistema eléctrico | Aire del remolque |
| Freno de parqueo | Luz interior |
| Luces de posición, bajas y altas | Ventanas y cortinas |
| Direccionales y emergencia | Radio y cámaras |
| Estrobos | Asistente de carril |
| Crucero puesto o no | Nivel del freno de motor (la luz SÍ / NO sí es la del juego) |
| Nivel del retardador | Nivel del limpiaparabrisas: solo se sabe si anda; si lo prendes fuera de la app dice ENCENDIDO |
| Bloqueo de diferencial y ejes elevables | Marcha |
| Remolque enganchado (luz de ENGANCHE) | |

La ventana de la PC dice *JUEGO: Leyendo su estado* cuando funciona. En el teléfono, toca la marcha para verlo. Sin el complemento todo se maneja igual que antes.

# Instalación

> **¿Ya tenías una versión anterior?** Actualiza **juntos** el APK y el `.exe`, agrega el [complemento de ATS](#4-complemento-de-ats) y pon **128 botones** en vJoy. La app 1.10 no funciona con un programa de la 1.9 o anterior. El programa nuevo sí acepta las apps anteriores. El APK lleva la misma firma, así que se instala encima sin desinstalar. Los botones 1 a 32 no cambian: lo que ya asignaste en ATS sigue valiendo.

## 1. En la PC (una sola vez)
1. Instala **vJoy**, el mando virtual gratuito: <https://github.com/BrunnerInnovation/vJoy/releases>. Usa la 2.2.2.0 (firmada para Windows 10/11). Reinicia la PC.
2. Abre **Configure vJoy** desde el menú Inicio. En el dispositivo 1:
   - marca los ejes **X, Y, Z y Rx**;
   - pon **128** en *Number of Buttons* (con 32 a 127 también abre, pero avisa cuántos faltan y la app apaga los controles que no alcanzan);
   - en *POVs*, pon **0** (el programa no usa cruceta);
   - pulsa **Apply**.
3. Descarga y abre [`Cabina18-PC.exe`](descargas/Cabina18-PC.exe). Windows puede avisar que no conoce el programa, porque no está firmado: *Más información > Ejecutar de todas formas*.
4. Cuando el firewall pregunte, permite **redes privadas**.

## 2. En el teléfono
1. Descarga [`Cabina18.apk`](descargas/Cabina18.apk) en el teléfono y ábrelo. Android te pedirá permitir la instalación desde esa app.
2. Conecta el teléfono a la **misma red Wi-Fi** que la PC y abre **Cabina 18**.
3. El punto junto a la marcha se pone **verde** al conectar. Si sigue rojo, toca la marcha y escribe la IP que muestra el programa de la PC.

### Conectar por Bluetooth, sin Wi-Fi
La app y el programa hablan por red, así que se usa la red que el teléfono comparte por Bluetooth. **Falta probarlo con equipos reales.**
1. En el programa de la PC: *Conexiones > Emparejar Bluetooth*. Empareja el teléfono en la pantalla de Windows que se abre.
2. En el teléfono, activa *Compartir Internet por Bluetooth* (suele estar en *Zona Wi-Fi / Compartir conexión*).
3. En Windows: *Configuración > Bluetooth y dispositivos > Dispositivos*, abre el teléfono y, en *Red de área personal (PAN)*, pulsa *Unirse*.
4. Abre **Cabina 18**. Si tenías una IP escrita, bórrala para que busque sola.

Mientras esté unida, la PC puede gastar los datos móviles del teléfono. Si no conecta, permite `Cabina18-PC.exe` también en **redes públicas** del firewall: Windows puede tratar así la red Bluetooth. Por Wi-Fi la respuesta suele ser más rápida.

## 3. En ATS
Abre primero el programa de la PC y luego el juego. Los nombres exactos del menú pueden variar en la 1.62.

1. En *Opciones > Controles*, elige **vJoy Device** como mando.
2. Asigna los ejes moviendo cada control en el teléfono: dirección = X, acelerador = Y, freno = Z, embrague = Rx. Pon el modo de los tres pedales en **centrado**, sin *invertir*: sueltos van en el centro del eje (16384) y a fondo en el extremo (32768).
3. Elige el tipo de transmisión y asigna los botones según la caja y el modo del teléfono:

| Caja en el teléfono | Transmisión en ATS | Qué asignar |
|---|---|---|
| 1. Secuencial, 6. Otras y **cualquiera en modo SECUENCIAL** | **Secuencial** | Subir marcha = 31, bajar marcha = 32, neutral = 2 |
| 2. Automática | **Automática** | Reversa = 1, neutral = 2, drive = 3. Cambio manual: subir = 31, bajar = 32 |
| 3. Eaton Fuller 10 | **Palanca en H**, distribución Eaton Fuller **10** | Posiciones con 1 a 6, rango = 7 |
| 4. Eaton Fuller 13 | **Palanca en H**, distribución Eaton Fuller **13** | Posiciones con 1 a 6, rango = 7, splitter = 8 |
| 5. Eaton Fuller 18 | **Palanca en H**, distribución Eaton Fuller **18** | Posiciones con 1 a 6, rango = 7, splitter = 8 |

4. En las H, deja **sin usar la posición 1** del juego. La posición 2 es R (botón 1) y las posiciones 3 a 7 son los botones 2 a 6, en orden. El rango y el splitter suelen llamarse *Shifter toggle 1* y *2*.
5. Para asignar, pulsa o mueve el control en el teléfono cuando el juego lo pida. Pon la palanca en neutral antes de tocar el rango.
6. Entra en *Teclas y botones* y asigna los del tablero pulsándolos en el teléfono. No hace falta asignarlos todos: empieza por los que uses.
7. La caja del teléfono debe ser la que lleva el camión; si no, las marchas no coincidirán.

> **Ojo, falta comprobarlo en el juego:** R, N y D usan los botones 1, 2 y 3, los mismos de las tres primeras casillas de la H. Si asignas los dos usos a la vez, podrían estorbarse. Si pasa, borra las posiciones de la palanca en H mientras uses una caja sin H, o al revés.

| Botón | Cajas en H (3, 4 y 5) en PALANCA | Cajas 1 y 6, y todas en SECUENCIAL | Caja 2 en PALANCA |
|---|---|---|---|
| 1 | R | – | Reversa |
| 2 | LO (18), L (13), 1 / 6 (10) | Neutral | Neutral |
| 3 | 1 / 5 (13 y 18), 2 / 7 (10) | – | Drive |
| 4 | 2 / 6 (13 y 18), 3 / 8 (10) | – | – |
| 5 | 3 / 7 (13 y 18), 4 / 9 (10) | – | – |
| 6 | 4 / 8 (13 y 18), 5 / 10 (10) | – | – |
| 7 | Rango HI | – | – |
| 8 | Splitter H (13 y 18) | – | – |
| 31 | – | Subir marcha | Subir marcha |
| 32 | – | Bajar marcha | Bajar marcha |

Estos son iguales en todas las cajas. **(M)** es *mantener*: el botón sigue pulsado mientras el dedo está encima. Los demás mandan un pulso.

| Botón | En el teléfono | Función en ATS |
|---|---|---|
| 9 | CLAXON | Claxon (M) |
| 10 | CORNETA | Corneta de aire (M) |
| 11 | Flecha izquierda | Direccional izquierda |
| 12 | Flecha derecha | Direccional derecha |
| 13 | FRENO DE PARQUEO | Freno de parqueo |
| 14 | AIRE DEL REMOLQUE | Suministro de aire del remolque |
| 15 | MOTOR | Encender y apagar el motor |
| 16 | Centro de la perilla de luces | Cambiar luces |
| 17 | ALTAS, en la perilla de luces | Luces altas |
| 18 | EMERGENCIA | Intermitentes |
| 19 | SIGUIENTE NIVEL, en LUCES Y CLIMA | Limpiaparabrisas: siguiente nivel |
| 20 | ENGANCHE | Enganchar remolque (M) |
| 21 | CÁMARA | Cambiar cámara (M) |
| 22 | MAPA | Mapa (M) |
| 23 | ACTIVAR | Activar (M) |
| 24 | RETARDADOR − | Retardador: bajar un nivel |
| 25 | RETARDADOR + | Retardador: subir un nivel |
| 26 | FRENO DE MOTOR 1 a 3 | Freno de motor: subir |
| 27 | FRENO DE MOTOR OFF a 2 | Freno de motor: bajar |
| 28 | CRUCERO | Control de crucero |
| 29 | CRUCERO − | Crucero: bajar velocidad |
| 30 | CRUCERO + | Crucero: subir velocidad |

En una caja sin retardador, 24 y 25 se mantienen mientras los pisas.

**Limpiaparabrisas y luces**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 33 | Limpiaparabrisas apagado | `wipers0` | LUCES Y CLIMA |
| 34 | Limpiaparabrisas nivel 1 | `wipers1` | LUCES Y CLIMA |
| 35 | Limpiaparabrisas nivel 2 | `wipers2` | LUCES Y CLIMA |
| 36 | Limpiaparabrisas nivel 3 | `wipers3` | LUCES Y CLIMA |
| 37 | Limpiaparabrisas nivel 4 | `wipers4` | LUCES Y CLIMA |
| 38 | Limpiaparabrisas: bajar un nivel | `wipersback` | LUCES Y CLIMA |
| 39 | Estrobos | `beacon` | LUCES Y CLIMA |
| 40 | Luz interior | `cabinlight` | LUCES Y CLIMA |
| 41 | Cambio de luces (M) | `lighthorn` | LUCES Y CLIMA |
| 42 | Luces apagadas | `lightoff` | LUCES Y CLIMA (perilla) |
| 43 | Luces de posición | `lightpark` | LUCES Y CLIMA (perilla) |
| 44 | Luces bajas | `lighton` | LUCES Y CLIMA (perilla) |

**Retardador y frenos**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 45 | Retardador nivel 0 | `retarder0` | FRENOS Y EJES y placa |
| 46 | Retardador nivel 1 | `retarder1` | FRENOS Y EJES y placa |
| 47 | Retardador nivel 2 | `retarder2` | FRENOS Y EJES y placa |
| 48 | Retardador nivel 3 | `retarder3` | FRENOS Y EJES y placa |
| 49 | Retardador nivel 4 | `retarder4` | FRENOS Y EJES y placa |
| 50 | Retardador nivel 5 | `retarder5` | FRENOS Y EJES y placa |
| 51 | Freno de motor (M) | `motorbrake` | FRENOS Y EJES |
| 52 | Freno de motor sí / no | `engbraketog` | FRENOS Y EJES |
| 53 | Freno del remolque (M) | `trailerbrake` | FRENOS Y EJES |
| 54 | Bloqueo de diferencial | `diflock` | FRENOS Y EJES |

**Ejes y suspensión**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 55 | Eje elevable del camión | `liftaxle` | FRENOS Y EJES |
| 56 | Eje elevable del remolque | `liftaxlet` | FRENOS Y EJES |
| 57 | Suspensión remolque subir (M) | `trlrsuspup` | FRENOS Y EJES |
| 58 | Suspensión remolque bajar (M) | `trlrsuspdwn` | FRENOS Y EJES |
| 59 | Suspensión delantera subir (M) | `frontsuspup` | FRENOS Y EJES |
| 60 | Suspensión delantera bajar (M) | `frontsuspdwn` | FRENOS Y EJES |
| 61 | Suspensión trasera subir (M) | `rearsuspup` | FRENOS Y EJES |
| 62 | Suspensión trasera bajar (M) | `rearsuspdwn` | FRENOS Y EJES |
| 63 | Suspensión normal | `suspreset` | FRENOS Y EJES |

**Cabina**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 64 | Ventana izquierda abrir (M) | `lwinopen` | CABINA |
| 65 | Ventana izquierda cerrar (M) | `lwinclose` | CABINA |
| 66 | Ventana derecha abrir (M) | `rwinopen` | CABINA |
| 67 | Ventana derecha cerrar (M) | `rwinclose` | CABINA |
| 68 | Cortina izquierda subir (M) | `winlshadeup` | CABINA |
| 69 | Cortina izquierda bajar (M) | `winlshadedwn` | CABINA |
| 70 | Cortina derecha subir (M) | `winrshadeup` | CABINA |
| 71 | Cortina derecha bajar (M) | `winrshadedwn` | CABINA |
| 72 | Asistente de carril | `laneassist` | CABINA |
| 73 | Retomar crucero | `cruiectrlres` | PRINCIPAL |
| 74 | Pantalla del tablero | `display` | CABINA |
| 75 | Pantalla multimedia | `infotainment` | CABINA |
| 76 | Zoom del mapa del tablero | `dashmapzoom` | CABINA |
| 77 | Reiniciar viaje | `tripreset` | CABINA |
| 78 | Ajustar asiento y espejos | `adjuster` | CABINA |

**Radio**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 79 | Radio | `radio` | CÁMARAS Y RADIO |
| 80 | Siguiente | `radionext` | CÁMARAS Y RADIO |
| 81 | Anterior | `radioprev` | CÁMARAS Y RADIO |
| 82 | Volumen + | `radioup` | CÁMARAS Y RADIO |
| 83 | Volumen − | `radiodown` | CÁMARAS Y RADIO |

**Cámaras**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 84 | Cámara 1 | `cam1` | CÁMARAS Y RADIO |
| 85 | Cámara 2 | `cam2` | CÁMARAS Y RADIO |
| 86 | Cámara 3 | `cam3` | CÁMARAS Y RADIO |
| 87 | Cámara 4 | `cam4` | CÁMARAS Y RADIO |
| 88 | Cámara 5 | `cam5` | CÁMARAS Y RADIO |
| 89 | Cámara 6 | `cam6` | CÁMARAS Y RADIO |
| 90 | Cámara 7 | `cam7` | CÁMARAS Y RADIO |
| 91 | Cámara 8 | `cam8` | CÁMARAS Y RADIO |
| 92 | Acercar vista (M) | `camzoom` | CÁMARAS Y RADIO |
| 93 | Espejos en pantalla | `showmirrors` | CÁMARAS Y RADIO |

**Juego**

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 94 | Menú | `menu` | JUEGO |
| 95 | GPS: cambiar dato | `advetamode` | JUEGO |
| 96 | GPS: zoom | `advzoomout` | JUEGO |
| 97 | GPS: opciones | `advoptions` | JUEGO |
| 98 | Servicios | `services` | JUEGO |
| 99 | Administrar garaje | `gar_man` | JUEGO |
| 100 | Estacionado rápido | `quickpark` | JUEGO |
| 101 | Mostrar u ocultar indicadores | `showhud` | JUEGO |
| 102 | Guardado rápido | `quicksave` | JUEGO |
| 103 | Pausa | `pause` | JUEGO |
| 104 | Captura de pantalla | `screenshot` | JUEGO |

**Nuevos en la 1.10**

Algunos solo sirven si el camión o el remolque trae esa función.

| Botón | Función | Nombre interno en ATS | Página |
|---|---|---|---|
| 105 | Freno de motor automático | `engbrakeauto` | FRENOS Y EJES |
| 106 | Retardador automático | `retarderauto` | FRENOS Y EJES |
| 107 | Mover ejes sí / no | `slideaxleman` | FRENOS Y EJES |
| 108 | Ejes adelante (M) | `slideaxlefwd` | FRENOS Y EJES |
| 109 | Ejes atrás (M) | `slideaxlebwd` | FRENOS Y EJES |
| 110 | Sistema eléctrico | `engineelect` | PRINCIPAL |
| 111 | Modo del crucero adaptativo | `accmode` | PRINCIPAL |
| 112 | Modo del asistente de carril | `laneassmode` | CABINA |
| 113 | Modo de potencia | `tranpwrmode` | PRINCIPAL |
| 114 | Cámaras de estacionar | `parking_cams` | CÁMARAS Y RADIO |
| 115 | Mirar a la izquierda (M) | `lookleft` | CÁMARAS Y RADIO |
| 116 | Mirar a la derecha (M) | `lookright` | CÁMARAS Y RADIO |
| 117 | Centrar cámara | `camreset` | CÁMARAS Y RADIO |
| 118 | Radio favorita | `radiofav` | CÁMARAS Y RADIO |
| 119 | Asistente de enganche | `acaquickr` | PRINCIPAL |
| 120 | Modo foto | `photo_mode` | JUEGO |
| 121 | Hablar en multijugador (M) | `mpptt` | PRINCIPAL |
| 122 | Chat rápido | `quick_chat` | JUEGO |

Del 123 al 128 están libres.

## 4. Complemento de ATS
Sirve para que el teléfono muestre lo que está encendido de verdad. No cambia nada del juego.
1. Cierra ATS y descarga [`Cabina18-ATS.dll`](descargas/Cabina18-ATS.dll).
2. En Steam, clic derecho en *American Truck Simulator > Administrar > Ver archivos locales*.
3. Entra en `bin` y luego en `win_x64`. Si no hay una carpeta `plugins`, créala.
4. Copia ahí `Cabina18-ATS.dll`. Queda así: `American Truck Simulator\bin\win_x64\plugins\Cabina18-ATS.dll`.
5. Abre el juego. Avisa que se usan funciones avanzadas del SDK: acepta.

Para quitarlo, borra ese archivo con el juego cerrado.

## Si algo falla
- **El antivirus marca `Cabina18-PC.exe`:** puede ser una falsa alarma, porque el programa no tiene firma digital de pago y es poco conocido. No apagues el antivirus. Comprueba que tu archivo es el original: en PowerShell, `Get-FileHash .\Cabina18-PC.exe` debe dar lo mismo que `descargas/SHA256.txt`. Si no coincide, bórralo. Si coincide, envíalo a [Microsoft](https://www.microsoft.com/wdsi/filesubmission) para que lo revise, o compílalo tú.
- **El punto sigue rojo después de actualizar:** casi siempre es que el `.exe` es el viejo. Ciérralo y abre el nuevo.
- **La marcha del teléfono no es la del camión, al subir y bajar:** mantén pulsado N.
- **Los cambios no entran después de tocar MODO:** pon en ATS la transmisión de ese modo. Ver [Modo PALANCA o SECUENCIAL](#modo-palanca-o-secuencial).
- **El camión no responde, el gas queda pegado o el mouse se mueve solo:** con el teléfono conectado, pulsa *Conexiones > Diagnóstico* y haz lo que pide el encabezado, sin tocar el mouse. Hazlo con el juego cerrado o en pausa. Al final el programa desconecta el teléfono unos segundos. En el informe, un pedal suelto se ve en 50 % y a fondo en 100 %. Se abre un informe (`Cabina18-diagnostico.txt`, en Documentos) que dice qué tramo falla.
- **El gas queda a la mitad en ATS aunque lo sueltes, o el menú se mueve solo hacia arriba:** en *Opciones > Controles*, pon el modo del eje de acelerador, freno y embrague en *centrado*, no *normal* ni *invertido*. Hasta la 1.5.1 del programa los pedales salían de abajo; ahora salen del centro, para que un pedal suelto no parezca una palanca empujada.
- **Los controles se sueltan solos:** la PC lo hace a propósito si pasa medio segundo sin señal. Acerca el teléfono al router o usa la red de 5 GHz.
- **El gas u otro control quedó pisado al cerrar el programa de la PC:** al cerrarlo con la X o al apagar Windows, suelta todo antes de salir. Si lo cierras a la fuerza (*Finalizar tarea* en el Administrador de tareas), no alcanza a hacerlo. Vuelve a abrir `Cabina18-PC.exe`: al arrancar suelta todo.
- **Desconecté el teléfono y no vuelve solo:** es a propósito. Pulsa *Conectar* junto al teléfono, o *Buscar de nuevo* para aceptar al primero que aparezca.
- **Un botón del tablero se ve apagado y no hace nada:** a vJoy le faltan botones. Pon 128 en *Configure vJoy* y abre de nuevo el programa de la PC.
- **Una luz del tablero no coincide con el camión:** el teléfono todavía no lee el juego, solo recuerda lo que tocaste. Usa la tecla del juego en el teclado una vez para emparejarlos.
- **Probar sin vJoy:** abre `Cabina18-PC.exe -prueba` desde una consola y verás en la ventana lo que llega.

## Para compilar
- App: `cd android && ./gradlew assembleRelease` (JDK 17+, SDK de Android 35).
- Para firmar la app con tu propia llave, pon `cabina18.keystore` en `android/`. Sin ella se usa la llave de pruebas de tu PC. **No la subas al repositorio.**
- PC: `cd pc && GOOS=windows GOARCH=amd64 go build -trimpath -buildvcs=false -ldflags="-H windowsgui" -o build/Cabina18-PC.exe .` Con Go 1.27.5 sale idéntico al de `descargas/`; compáralo con `descargas/SHA256.txt`.
- Nombre, versión e icono del `.exe`: cambia `pc/winres/` y ejecuta `go-winres make --arch amd64` en `pc/` ([go-winres](https://github.com/tc-hib/go-winres) 0.3.3).

Tipografías: Barlow Condensed y Liberation Sans, ambas con licencia SIL OFL (ver `docs/licencias`). Las imágenes y letras de `pc/recursos` son copias de las de la app. Las piezas 3D se generan con `docs/render-3d/render.py`.
