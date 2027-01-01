# Mando G. para ATS y ETS

Convierte un teléfono Android en la cabina de un camión para **American Truck Simulator**: volante, caja de 18 velocidades, pedales deslizantes y tablero. La app se llama **Cabina 18** y se conecta a la PC por Wi-Fi.

![Cabina con volante, palanca y pedales](docs/capturas/cabina.jpg)

![Tablero con válvulas de aire e interruptores](docs/capturas/tablero.jpg)

![Ventana del programa de la PC](docs/capturas/pc.png)

![Lista de teléfonos y conexión por Wi-Fi o Bluetooth](docs/capturas/pc-conexiones.png)

## Qué hace
- **Volante** que se gira con el dedo, hasta 450° por lado, y vuelve solo al centro.
- **Caja de 18 velocidades** en H con rango y splitter. Si cambias el rango con una marcha puesta, espera a que pases por neutral.
- **Embrague, freno y gas** deslizantes, con varios dedos a la vez.
- **Tablero:** motor, frenos de aire, luces, freno de motor, crucero, retarder y más.
- **Ventana en la PC:** se ve igual que el teléfono y muestra en vivo lo que mueves. Es solo para ver; todo se maneja desde el teléfono.
- **Conexiones:** el encabezado dice qué teléfono maneja y por dónde. En *Conexiones* ves los teléfonos con la app abierta, eliges uno, lo desconectas o buscas de nuevo.
- **Seguro:** si se corta la conexión medio segundo, suelta los pedales y centra el volante. También lo hace al cerrar el programa de la PC.

## Estado
Primera versión. Las pruebas automáticas pasan, pero falta probarla en un teléfono real, con vJoy real y dentro de ATS 1.62. En Euro Truck Simulator 2 no se ha probado.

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

# Instalación

## 1. En la PC (una sola vez)
1. Instala **vJoy**, el mando virtual gratuito: <https://github.com/BrunnerInnovation/vJoy/releases>. Usa la 2.2.2.0 (firmada para Windows 10/11). Reinicia la PC.
2. Abre **Configure vJoy** desde el menú Inicio. En el dispositivo 1:
   - marca los ejes **X, Y, Z y Rx**;
   - pon **32** en *Number of Buttons*;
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
2. Asigna los ejes moviendo cada control en el teléfono: dirección = X, acelerador = Y, freno = Z, embrague = Rx. Si un pedal funciona al revés, marca *invertir*.
3. Tipo de transmisión: **H-shifter** (palanca en H). Distribución: **Eaton Fuller 18**.
4. Asigna las **6 posiciones** de la palanca. El juego muestra qué posición pide: lleva la palanca del teléfono a la misma casilla.
5. *Shifter toggle 1* y *2* son el rango y el splitter. Pon la palanca en neutral antes de tocar el rango.
6. Entra en *Teclas y botones* y asigna los del tablero pulsándolos en el teléfono.
7. El camión debe tener una caja **Eaton Fuller de 18** velocidades; si no, las marchas no coincidirán.

| Botón | Control | Botón | Control |
|---|---|---|---|
| 1 | R | 16 | Luces |
| 2 | LO | 17 | Altas |
| 3 | 1 / 5 | 18 | Emergencia |
| 4 | 2 / 6 | 19 | Limpiador |
| 5 | 3 / 7 | 20 | Enganche |
| 6 | 4 / 8 | 21 | Cámara |
| 7 | Rango HI | 22 | Mapa |
| 8 | Splitter H | 23 | Activar |
| 9 | Claxon | 24 / 25 | Retarder − / + |
| 10 | Corneta | 26 / 27 | Freno de motor + / − |
| 11 / 12 | Direccional izq. / der. | 28 | Crucero |
| 13 | Freno de parqueo | 29 / 30 | Crucero − / + |
| 14 | Aire del remolque | | |
| 15 | Motor | | |

## Si algo falla
- **El camión no responde, el gas queda pegado o el mouse se mueve solo:** con el teléfono conectado, pulsa *Conexiones > Diagnóstico* y haz lo que pide el encabezado, sin tocar el mouse. Hazlo con el juego cerrado o en pausa: al final el programa deja los pedales a la mitad unos segundos. Se abre un informe (`Cabina18-diagnostico.txt`, en Documentos) que dice qué tramo falla.
- **El gas queda a fondo en ATS aunque lo sueltes:** en *Opciones > Controles*, pon el modo del eje de acelerador, freno y embrague en *normal*, no *invertido* ni *centrado*.
- **Los controles se sueltan solos:** la PC lo hace a propósito si pasa medio segundo sin señal. Acerca el teléfono al router o usa la red de 5 GHz.
- **El gas u otro control quedó pisado al cerrar el programa de la PC:** al cerrarlo con la X o al apagar Windows, suelta todo antes de salir. Si lo cierras a la fuerza (*Finalizar tarea* en el Administrador de tareas), no alcanza a hacerlo. Vuelve a abrir `Cabina18-PC.exe`: al arrancar suelta todo.
- **En la ventana de la PC un interruptor no se queda encendido:** es normal. El teléfono solo avisa del toque, así que el botón se ilumina un momento al pulsarlo; no indica si quedó encendido o apagado.
- **Desconecté el teléfono y no vuelve solo:** es a propósito. Pulsa *Conectar* junto al teléfono, o *Buscar de nuevo* para aceptar al primero que aparezca.
- **Una luz del tablero no coincide con el camión:** el teléfono todavía no lee el juego, solo recuerda lo que tocaste. Usa la tecla del juego en el teclado una vez para emparejarlos.
- **Probar sin vJoy:** abre `Cabina18-PC.exe -prueba` desde una consola y verás en la ventana lo que llega.

## Para compilar
- App: `cd android && ./gradlew assembleRelease` (JDK 17+, SDK de Android 35).
- Para firmar la app con tu propia llave, pon `cabina18.keystore` en `android/`. Sin ella se usa la llave de pruebas de tu PC. **No la subas al repositorio.**
- PC: `cd pc && GOOS=windows GOARCH=amd64 go build -ldflags="-s -w -H windowsgui" -o build/Cabina18-PC.exe .`

Tipografías: Barlow Condensed y Liberation Sans, ambas con licencia SIL OFL (ver `docs/licencias`). Las imágenes y letras de `pc/recursos` son copias de las de la app. Las piezas 3D se generan con `docs/render-3d/render.py`.
