# Mando G. para ATS y ETS

Convierte un teléfono Android en la cabina de un camión para **American Truck Simulator**: volante, seis tipos de caja de velocidades, pedales deslizantes y tablero. La app se llama **Cabina 18** y se conecta a la PC por Wi-Fi.

![Cabina con volante, palanca y pedales](docs/capturas/cabina.jpg)

![Tablero con válvulas de aire e interruptores](docs/capturas/tablero.jpg)

![Ventana del programa de la PC](docs/capturas/pc.png)

![Lista de teléfonos y conexión por Wi-Fi o Bluetooth](docs/capturas/pc-conexiones.png)

## Qué hace
- **Volante** que se gira con el dedo, hasta 450° por lado, y vuelve solo al centro.
- **Seis cajas de velocidades:** cada una con su placa y con modo PALANCA o SECUENCIAL. Ver [Las seis cajas](#las-seis-cajas).
- **Embrague, freno y gas** deslizantes, con varios dedos a la vez.
- **Tablero:** motor, frenos de aire, luces, freno de motor, crucero, retarder y más.
- **Ventana en la PC:** se ve igual que el teléfono y muestra en vivo lo que mueves. Es solo para ver; todo se maneja desde el teléfono.
- **Conexiones:** el encabezado dice qué teléfono maneja y por dónde. En *Conexiones* ves los teléfonos con la app abierta, eliges uno, lo desconectas o buscas de nuevo.
- **Seguro:** si se corta la conexión medio segundo, suelta los pedales y centra el volante. También lo hace al cerrar el programa de la PC.

## Estado
Versión 1.5. La conexión del teléfono a la PC y a vJoy ya se probó con equipos reales en la 1.0. Las cajas, las placas y el modo secuencial solo tienen pruebas automáticas: falta usarlas con un teléfono, vJoy y **dentro de ATS 1.62**. En Euro Truck Simulator 2 no se ha probado.

## Cómo funciona
```
Teléfono (app) --Wi-Fi, UDP 28460--> Cabina18-PC.exe --> vJoy --> juego
```

| Carpeta | Contenido |
|---|---|
| `descargas/` | App (`.apk`) y programa para la PC (`.exe`) |
| `android/` | Código de la app, en Kotlin |
| `pc/` | Código del programa de la PC, en Go |
| `docs/` | Diseño, capturas, licencias y modelos 3D |

## Las seis cajas

Toca el botón de la esquina, abajo a la izquierda del volante. Muestra la caja en uso y abre las seis opciones. La elección queda guardada; de fábrica viene la Eaton 18. Para cambiar hay que estar en neutral y sin gas: si no, la app lo avisa.

![Elegir la caja](docs/capturas/selector.jpg)

| Caja | Cómo se maneja | Ejemplos |
|---|---|---|
| **1. Secuencial** | Palanca en H, con uno, dos o tres rangos según el modelo | Raiden de 5, 6, 10, 12, 13, 15, 18, 21 y 22 |
| **2. Automática** | Selector R, N, D y botones + y − | Allison, DT12, I-Shift, mDRIVE, PACCAR TX-12, UltraShift, Opticruise |
| **3. Eaton Fuller 10** | Palanca en H con rango | FRO-15210C, FRO-16210C |
| **4. Eaton Fuller 13** | H con rango; el splitter solo sirve de 5 a 8 | RTLO-16913A, RTLO-18913A, RTLO-20913A |
| **5. Eaton Fuller 18** | H con rango y splitter | RTLO-18918B, RTLO-20918B, RTLO-22918B |
| **6. Otras** | Placa con todas las marchas, palanca de subir y bajar, N y marcha en grande | Eaton 9, 11 y 15; Maxitorque 5, 6, 10 y 12 |

### Raiden 21

| PALANCA | SECUENCIAL |
|---|---|
| ![Raiden 21 en palanca](docs/capturas/caja-1-raiden-21-palanca.jpg) | ![Raiden 21 en secuencial](docs/capturas/caja-1-raiden-21-secuencial.jpg) |

### Palanca en H de las Raiden

En PALANCA, todas las Raiden se manejan con una **H como la de la Eaton 18**. Cada casilla lleva una marcha por rango: la de abajo (franja negra) es BAJAS y la de arriba (blanca) ALTAS; si hay tres rangos, la gris es MEDIAS.

![Las demás Raiden en palanca](docs/capturas/raiden-h.jpg)

| Raiden | Marchas por rango | Reversa |
|---|---|---|
| 5 | 6, sin rango | R |
| 6 | 6, sin rango | RL y RH, cada una en su casilla |
| 10 | 5 + 5 | R |
| 12 | 6 + 6 | RL en BAJAS, RH en ALTAS |
| 13 | 7 + 6 | R |
| 15 | 5 + 5 + 5 | R |
| 18 | 6 + 6 + 6 | R |
| 21 | 7 + 7 + 7 | RL en BAJAS, RH en MEDIAS o ALTAS |
| 22 | 8 + 7 + 7 | R |

Este reparto es de la app, para manejarlas cómodo; el juego solo recibe subir, bajar y neutral.

- **Rango:** toca arriba a la derecha; la mitad de arriba sube y la de abajo baja.
- **Como en la 18, el rango se prepara antes:** con una marcha puesta dice *ESPERA* y entra al pasar por neutral. En la 21, de L7 a L8: sube a MEDIAS y lleva la palanca a la primera posición.
- **Neutral:** suelta la palanca en el centro. Dejar el dedo quieto ahí empareja la caja.
- **Franja gris vacía:** ese rango no tiene marcha ahí (L7 en la 13 y L8 en la 22 solo existen en BAJAS). Si llevas la palanca, queda en N.
- **Saltar marchas:** el juego cambia de una en una, así que la app manda sola los cambios que falten, uno cada 0,22 segundos. De una marcha a la siguiente es un solo cambio. En ATS la transmisión va en *Secuencial*, igual que en los dos modos.

### Las demás

| PALANCA | SECUENCIAL |
|---|---|
| ![Automática](docs/capturas/caja-2-automatica-palanca.jpg) | ![Automática en secuencial](docs/capturas/caja-2-automatica-secuencial.jpg) |
| ![Eaton 10](docs/capturas/caja-3-eaton-10-palanca.jpg) | ![Eaton 10 en secuencial](docs/capturas/caja-3-eaton-10-secuencial.jpg) |
| ![Eaton 13](docs/capturas/caja-4-eaton-13-palanca.jpg) | ![Eaton 13 en secuencial](docs/capturas/caja-4-eaton-13-secuencial.jpg) |
| ![Eaton 18](docs/capturas/caja-5-eaton-18-palanca.jpg) | ![Eaton 18 en secuencial](docs/capturas/caja-5-eaton-18-secuencial.jpg) |
| ![Eaton 15](docs/capturas/caja-6-eaton-15-palanca.jpg) | ![Maxitorque 12](docs/capturas/caja-6-maxitorque-12-palanca.jpg) |

La última fila son dos de la caja **6. Otras**, las dos en PALANCA.

### Modo PALANCA o SECUENCIAL

El botón **MODO**, abajo a la derecha del volante, cambia la forma de manejar la caja. En las Raiden está dentro de la placa: **PALANCA | SECUENCIAL**. Cada caja recuerda el suyo; de fábrica todas vienen en PALANCA. Para cambiarlo hay que estar en neutral y sin gas.

| Caja | PALANCA | SECUENCIAL | Al cambiar de modo, en ATS |
|---|---|---|---|
| 1. Secuencial y 6. Otras | Raiden: palanca en H. Otras: placa con todas las marchas y palanca | Número y palanca más grandes | **Nada:** siempre va en *Secuencial* |
| 2. Automática | Selector R, N, D y botones + y − | Subir, bajar y N; muestra **M** | Pon *Secuencial*. Al volver, *Automática* |
| 3, 4 y 5. Eaton 10, 13 y 18 | Palanca en H | Subir, bajar y N, con la placa en chico | Pon *Secuencial*. Al volver, *Palanca en H* con la distribución de esa caja |

En SECUENCIAL el teléfono solo manda subir (31), bajar (32) y neutral (2). Si cambias el modo en el teléfono y no en el juego, los cambios no entrarán bien.

Orden de las marchas en SECUENCIAL:
- **Eaton 10:** 1 a 10. Reversa: RL, RH.
- **Eaton 13:** L, 1, 2, 3, 4, 5L, 5H, 6L, 6H, 7L, 7H, 8L, 8H. Reversa: RL, RH.
- **Eaton 18:** LL, LH, 1L, 1H y así hasta 8L, 8H. Reversa: R1L, R1H, R2L, R2H.

### Lo que conviene saber

**Al subir y bajar, la marcha es un cálculo de la app.** El juego no le dice en cuál va el camión, así que puede desfasarse, por ejemplo si cambias con el teclado, se corta la señal o abres la app con una marcha puesta. Para emparejarlas, **mantén pulsado N** (en las Raiden, el centro de la H) hasta que salga *Caja emparejada en N*: manda neutral al juego y deja la app en N.

- **Subir y bajar:** cada empujón es un cambio; la palanca vuelve sola al centro. Bajar desde N entra en reversa. Los cambios rápidos se mandan en fila, uno cada 0,22 segundos, para que ninguno se pierda.
- **Raiden "5 VEL.":** trae 6 marchas aunque diga 5, y la app usa 6.
- **Automática:** muestra R, N o D, y M en secuencial, porque la marcha la sabe solo el juego.
- **Las H:** si cambias el rango con una marcha puesta, entra al pasar por neutral. En la de 13, al pasar a rango bajo el splitter vuelve a L.

La ventana de la PC dibuja la misma placa, con el modelo, el modo y la marcha del teléfono.

![Las cajas en la ventana de la PC](docs/capturas/pc-cajas.png)

# Instalación

> **¿Ya tenías una versión anterior?** Actualiza **juntos** el APK y el `.exe`. Con el programa de la 1.1 o la 1.0, la app 1.5 no funciona; con el de la 1.2, la 1.3 o la 1.4 sí, pero dibuja la placa anterior. El programa nuevo sí acepta la app 1.0, como Eaton 18, y la 1.1, sin el modelo. El APK lleva la misma firma, así que se instala encima sin desinstalar.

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
6. Entra en *Teclas y botones* y asigna los del tablero pulsándolos en el teléfono.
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

Estos son iguales en todas las cajas:

| Botón | Control | Botón | Control |
|---|---|---|---|
| 9 | Claxon | 19 | Limpiador |
| 10 | Corneta | 20 | Enganche |
| 11 / 12 | Direccional izq. / der. | 21 | Cámara |
| 13 | Freno de parqueo | 22 | Mapa |
| 14 | Aire del remolque | 23 | Activar |
| 15 | Motor | 24 / 25 | Retarder − / + |
| 16 | Luces | 26 / 27 | Freno de motor + / − |
| 17 | Altas | 28 | Crucero |
| 18 | Emergencia | 29 / 30 | Crucero − / + |

## Si algo falla
- **El antivirus marca `Cabina18-PC.exe`:** puede ser una falsa alarma, porque el programa no tiene firma digital de pago y es poco conocido. No apagues el antivirus. Comprueba que tu archivo es el original: en PowerShell, `Get-FileHash .\Cabina18-PC.exe` debe dar lo mismo que `descargas/SHA256.txt`. Si no coincide, bórralo. Si coincide, envíalo a [Microsoft](https://www.microsoft.com/wdsi/filesubmission) para que lo revise, o compílalo tú.
- **El punto sigue rojo después de actualizar:** casi siempre es que el `.exe` es el viejo. Ciérralo y abre el nuevo.
- **La marcha del teléfono no es la del camión, al subir y bajar:** mantén pulsado N.
- **Los cambios no entran después de tocar MODO:** pon en ATS la transmisión de ese modo. Ver [Modo PALANCA o SECUENCIAL](#modo-palanca-o-secuencial).
- **El camión no responde, el gas queda pegado o el mouse se mueve solo:** con el teléfono conectado, pulsa *Conexiones > Diagnóstico* y haz lo que pide el encabezado, sin tocar el mouse. Hazlo con el juego cerrado o en pausa. Al final el programa desconecta el teléfono unos segundos. En el informe, un pedal suelto se ve en 50 % y a fondo en 100 %. Se abre un informe (`Cabina18-diagnostico.txt`, en Documentos) que dice qué tramo falla.
- **El gas queda a la mitad en ATS aunque lo sueltes, o el menú se mueve solo hacia arriba:** en *Opciones > Controles*, pon el modo del eje de acelerador, freno y embrague en *centrado*, no *normal* ni *invertido*. Hasta la 1.5.1 del programa los pedales salían de abajo; ahora salen del centro, para que un pedal suelto no parezca una palanca empujada.
- **Los controles se sueltan solos:** la PC lo hace a propósito si pasa medio segundo sin señal. Acerca el teléfono al router o usa la red de 5 GHz.
- **El gas u otro control quedó pisado al cerrar el programa de la PC:** al cerrarlo con la X o al apagar Windows, suelta todo antes de salir. Si lo cierras a la fuerza (*Finalizar tarea* en el Administrador de tareas), no alcanza a hacerlo. Vuelve a abrir `Cabina18-PC.exe`: al arrancar suelta todo.
- **En la ventana de la PC un interruptor no se queda encendido:** es normal. El teléfono solo avisa del toque, así que el botón se ilumina un momento al pulsarlo; no indica si quedó encendido o apagado.
- **Desconecté el teléfono y no vuelve solo:** es a propósito. Pulsa *Conectar* junto al teléfono, o *Buscar de nuevo* para aceptar al primero que aparezca.
- **Una luz del tablero no coincide con el camión:** el teléfono todavía no lee el juego, solo recuerda lo que tocaste. Usa la tecla del juego en el teclado una vez para emparejarlos.
- **Probar sin vJoy:** abre `Cabina18-PC.exe -prueba` desde una consola y verás en la ventana lo que llega.

## Para compilar
- App: `cd android && ./gradlew assembleRelease` (JDK 17+, SDK de Android 35).
- Para firmar la app con tu propia llave, pon `cabina18.keystore` en `android/`. Sin ella se usa la llave de pruebas de tu PC. **No la subas al repositorio.**
- PC: `cd pc && GOOS=windows GOARCH=amd64 go build -trimpath -buildvcs=false -ldflags="-H windowsgui" -o build/Cabina18-PC.exe .` Con Go 1.27.5 sale idéntico al de `descargas/`; compáralo con `descargas/SHA256.txt`.
- Nombre, versión e icono del `.exe`: cambia `pc/winres/` y ejecuta `go-winres make --arch amd64` en `pc/` ([go-winres](https://github.com/tc-hib/go-winres) 0.3.3).

Tipografías: Barlow Condensed y Liberation Sans, ambas con licencia SIL OFL (ver `docs/licencias`). Las imágenes y letras de `pc/recursos` son copias de las de la app. Las piezas 3D se generan con `docs/render-3d/render.py`.
