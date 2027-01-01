"""Genera los iconos del tablero para la app (vector) y la PC (PNG).

uso: python3 iconos.py carpeta-de-mdi/svg     (npm pack @mdi/svg)
Los de MDI son de Pictogrammers, licencia Apache 2.0 (docs/licencias). Los demás son propios.
Necesita Node con Playwright para dibujar los PNG.
"""
import json, pathlib, re, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ANDROID, PC = ROOT / "android/app/src/main/res/drawable", ROOT / "pc/recursos"

MDI = {  # nombre aquí: nombre en MDI
    "estrobo": "alarm-light-outline", "interior": "dome-light", "destello": "flash-outline",
    "luzoff": "lightbulb-off-outline", "posicion": "car-parking-lights",
    "retardo": "car-brake-retarder", "motor": "engine-outline", "remolque": "car-brake-hold", "normal": "restore",
    "ventana_abrir": "window-open-variant", "ventana_cerrar": "window-closed-variant",
    "cortina_subir": "blinds-open", "cortina_bajar": "blinds",
    "carril": "road-variant", "crucero": "car-cruise-control", "pantalla": "gauge", "multimedia": "tablet-dashboard",
    "mapa_zoom": "map-search-outline", "viaje": "counter", "asiento": "car-seat",
    "radio": "radio", "siguiente": "skip-next", "anterior": "skip-previous", "vol_mas": "volume-plus", "vol_menos": "volume-minus",
    **{f"cam{n}": f"numeric-{n}-circle-outline" for n in range(1, 9)},
    "acercar": "magnify-plus-outline", "espejos": "mirror-rectangle",
    "menu": "menu", "gps": "navigation-variant-outline", "gps_zoom": "magnify-minus-outline", "gps_opciones": "tune-variant",
    "servicios": "wrench-outline", "garaje": "garage-variant", "parking": "parking", "indicadores": "eye-outline",
    "guardar": "content-save-outline", "pausa": "pause", "captura": "monitor-screenshot",
}
WHEEL = "M{x} 18.5a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0-3.4 0"
UP, DOWN = "M19.5 19V5M16.5 8l3-3 3 3", "M19.5 5v14M16.5 16l3 3 3-3"
TRAILER = "M1.5 6h12.5v9H1.5z" + WHEEL.format(x=3) + WHEEL.format(x=8)
FRONT = "M3 15V6.5h5l4.5 4.5v4z" + WHEEL.format(x=6)
REAR = "M1.5 11.5h12.5v3.5H1.5z" + WHEEL.format(x=3) + WHEEL.format(x=8)
OWN = {  # trazos de 1.8, como los primeros iconos de la app
    "diferencial": "M4 6v12M20 6v12M4 12h5M15 12h5M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "eje_camion": "M8 16a4 4 0 1 0 8 0a4 4 0 1 0-8 0M12 9.5V2.5M9 5.5l3-3 3 3M3 22h18",
    "eje_remolque": "M3 3h18v5H3zM8 18a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0M19.5 20v-8M17 14.5l2.5-2.5 2.5 2.5",
    "remolque_subir": TRAILER + UP, "remolque_bajar": TRAILER + DOWN,
    "delantera_subir": FRONT + UP, "delantera_bajar": FRONT + DOWN,
    "trasera_subir": REAR + UP, "trasera_bajar": REAR + DOWN,
}

def main(mdi):
    jobs = []
    for name, d, own in [(n, None, False) for n in MDI] + [(n, d, True) for n, d in OWN.items()]:
        if not own:
            d = re.search(r' d="([^"]+)"', (pathlib.Path(mdi) / f"{MDI[name]}.svg").read_text())[1]
        paint = 'android:strokeColor="#FFFFFF" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round"' if own else 'android:fillColor="#FFFFFF"'
        (ANDROID / f"ic_{name}.xml").write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="36dp" android:height="36dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:pathData="{d}" {paint} />
</vector>
''')
        style = 'fill="none" stroke="#fff" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"' if own else 'fill="#fff"'
        jobs.append([str(PC / f"ic_{name}.png"), f'<svg xmlns="http://www.w3.org/2000/svg" width="144" height="144" viewBox="0 0 24 24"><path d="{d}" {style}/></svg>'])
    js = """const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:144,height:144}});
for(const [f,s] of JSON.parse(require('fs').readFileSync(0))){await p.setContent('<body style="margin:0">'+s);await p.screenshot({path:f,omitBackground:true})}await b.close()})()"""
    subprocess.run(["node", "-e", js], input=json.dumps(jobs).encode(), check=True)

main(sys.argv[1])
