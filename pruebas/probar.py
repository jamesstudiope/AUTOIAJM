"""Recorre AUTOIAJM en un celular simulado. Lo ejecuta GitHub y deja fotos en pantallas/."""
import html
import os
import re
import subprocess
import sys
import threading
import time
from pathlib import Path

import gemini_de_mentira

AQUI = Path(__file__).parent
FOTOS = AQUI / "pantallas"
APK = AQUI.parent / "app/build/outputs/apk/debug/app-debug.apk"
APP = "com.autoiajm.app"


def adb(*partes, texto=True):
    return subprocess.run(["adb", *partes], capture_output=True, text=texto, timeout=90).stdout


def shell(orden):
    return adb("shell", orden)


def foto(nombre):
    (FOTOS / f"{nombre}.png").write_bytes(adb("exec-out", "screencap", "-p", texto=False))
    if os.environ.get("FOTOS_EN_REGISTRO"):  # TEMPORAL
        import base64, io
        from PIL import Image
        im = Image.open(FOTOS / f"{nombre}.png").convert("RGB")
        im.thumbnail((420, 950)); b = io.BytesIO(); im.save(b, "JPEG", quality=70)
        print("FOTO", nombre, base64.b64encode(b.getvalue()).decode(), flush=True)


def pantalla():
    """Cada cosa visible: (texto, descripción, id, clase, zona)."""
    shell("uiautomator dump /sdcard/v.xml")
    vistas = []
    for nodo in re.findall(r"<node [^>]*>", shell("cat /sdcard/v.xml")):
        datos = {k: html.unescape(v) for k, v in re.findall(r'([\w-]+)="([^"]*)"', nodo)}
        zona = [int(n) for n in re.findall(r"\d+", datos["bounds"])]
        vistas.append((datos["text"], datos["content-desc"], datos["resource-id"], datos["class"], zona))
    return vistas


def buscar(rotulo, exacto=True):
    for vista in reversed(pantalla()):  # Lo de encima (un diálogo) va al final.
        for valor in vista[:3]:
            if valor and (valor == rotulo if exacto else re.search(rotulo, valor, re.I)):
                return vista[4]
    return None


def delante():
    return next((l for l in shell("dumpsys window").splitlines() if "mCurrentFocus" in l), "")


def esperar(que, condicion, segundos=25):
    limite = time.time() + segundos
    while time.time() < limite:
        valor = condicion()
        if valor:
            print("bien:", que, flush=True)
            return valor
        time.sleep(0.5)
    foto("fallo")
    print("DELANTE", delante())
    print("SE VE", [v[:3] for v in pantalla() if any(v[:3])])
    print(shell("logcat -d -b crash -t 80"))
    sys.exit(f"FALLÓ: {que}")


def se_ve(texto, exacto=True, segundos=25):
    return esperar(f"se ve «{texto}»", lambda: buscar(texto, exacto), segundos)


def tocar(rotulo, exacto=True):
    x1, y1, x2, y2 = se_ve(rotulo, exacto)
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(1)


def escribir(texto, casilla=0):
    campos = [v[4] for v in pantalla() if v[3].endswith("EditText")]
    x1, y1, x2, y2 = campos[casilla]
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(1)
    shell(f"input text '{texto.replace(' ', '%s')}'")
    time.sleep(0.5)


def volver():
    """Regresa a AUTOIAJM desde otra app, sin perder dónde estaba."""
    shell(f"am start -n {APP}/.MainActivity")
    esperar("se vuelve a la app", lambda: APP in delante(), 10)
    time.sleep(1)


def enviar(texto):
    escribir(texto)
    tocar("Enviar")


def probar():
    print(adb("install", "-r", str(APK)))
    shell("settings put system font_scale 1.3")  # Mucha gente usa la letra grande.
    shell(f"am start -n {APP}/.MainActivity")
    se_ve("Falta tu clave de Gemini", segundos=40)
    foto("01-inicio")

    # Ajustes: una clave mala se explica y una buena funciona.
    tocar("Falta tu clave de Gemini")
    escribir("mala")
    shell("input keyevent BACK")
    tocar("Guardar y probar")
    se_ve("no aceptó tu clave", exacto=False)
    tocar("Ver clave")
    escribir("x")
    shell("input keyevent MOVE_END; for i in 1 2 3 4 5 6 7 8; do input keyevent DEL; done")
    shell(f"input text {gemini_de_mentira.CLAVE}")
    shell("input keyevent BACK")
    tocar("Guardar y probar")
    se_ve("¡Funciona! Ya puedes usar todo.")
    foto("02-ajustes")
    tocar("Volver")

    # Inicio: el chat responde ahí mismo.
    enviar("hola")
    foto("03-teclado")
    shell("input keyevent BACK")
    se_ve("Hola, soy la respuesta.")
    enviar("recuerda mi color")
    se_ve("Lo recordaré.")
    enviar("de que color")
    se_ve("Tu color es azul.")
    shell("input keyevent BACK")
    time.sleep(1)
    foto("04-chat")

    # Memoria: está lo que se pidió recordar; se agrega y se borra.
    tocar("Memoria")
    se_ve("Color favorito")
    tocar("Agregar recuerdo")
    escribir("Perro")
    escribir("Se llama Toby", casilla=1)
    foto("05-memoria-nueva")
    tocar("Guardar")
    se_ve("Se llama Toby")
    shell("input keyevent BACK") if buscar("Inicio") is None else None
    foto("06-memoria")
    tocar("Borrar recuerdo")
    tocar("Borrar")
    esperar("se borró uno", lambda: sum(v[1] == "Borrar recuerdo" for v in pantalla()) == 1)

    # Auto: hace cosas fuera de la app.
    tocar("Auto")
    foto("07-auto")
    tocar("Pon una alarma a las 7 de la mañana")
    tocar("Enviar")
    esperar("se abre el reloj", lambda: "deskclock" in delante())
    time.sleep(2)
    foto("08-reloj")
    se_ve(r"7:30", exacto=False)
    volver()
    enviar("abre los ajustes")
    esperar("se abren los ajustes", lambda: "com.android.settings" in delante())
    volver()
    enviar("la app inventada")
    se_ve("No encontré la app", exacto=False)
    shell("input keyevent BACK")
    time.sleep(1)
    foto("09-auto-hecho")

    # Visión: una foto de la cámara.
    tocar("Visión")
    foto("10-vision")
    tocar("Cámara")
    esperar("se abre la cámara", lambda: "camera" in delante().lower())
    for _ in range(4):  # Permisos y bienvenida de la cámara, si salen.
        time.sleep(2)
        aviso = buscar(r"^(while using the app|next|allow|got it|ok)$", exacto=False)
        if not aviso:
            break
        shell(f"input tap {(aviso[0] + aviso[2]) // 2} {(aviso[1] + aviso[3]) // 2}")
    foto("11-camara")
    tocar("shutter", exacto=False)
    time.sleep(3)
    tocar(r"done", exacto=False)
    se_ve("Imagen elegida")
    tocar("¿Qué es esto?")
    se_ve("Veo una imagen de prueba.", segundos=30)
    foto("12-vision-respuesta")
    tocar("Galería")
    esperar("se abre la galería", lambda: APP + "/" not in delante())
    shell("input keyevent BACK")

    # Voz: se abre, y la palabra clave lleva a ella.
    esperar("se vuelve a la app", lambda: APP in delante(), 10)
    tocar("Voz")
    foto("13-voz")
    tocar("Hablar")
    time.sleep(3)
    foto("14-escuchando")
    print("AL HABLAR", delante(), [v[0] for v in pantalla() if v[0]])
    volver()
    esperar("la app sigue viva", lambda: shell(f"pidof {APP}").strip())
    tocar("Inicio")
    shell("input keyevent HOME")
    shell(f"am start -n {APP}/.MainActivity --ez wake_word_triggered true")
    time.sleep(3)
    volver()
    se_ve("Activar diciendo «Oye James»")
    shell(f"pm grant {APP} android.permission.RECORD_AUDIO")
    shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    shell(f"appops set {APP} SYSTEM_ALERT_WINDOW allow")
    x1, y1, x2, y2 = se_ve("Activar diciendo «Oye James»")
    shell(f"input swipe 500 {y1} 500 {y1 - 500} 300")
    x1, y1, x2, y2 = se_ve("Activar diciendo «Oye James»")
    ancho = int(re.findall(r"(\d+)x", shell("wm size"))[-1])
    interruptores = [v[4] for v in pantalla() if v[4][0] > ancho * 0.6 and v[4][1] >= y1 - 120 and v[4][3] - v[4][1] < 200]
    print("INTERRUPTORES", interruptores, "de", (x1, y1, x2, y2))
    zona = interruptores[0] if interruptores else [int(ancho * 0.85), y1, int(ancho * 0.9), y2 + 60]
    shell(f"input tap {(zona[0] + zona[2]) // 2} {(zona[1] + zona[3]) // 2}")
    time.sleep(2)
    foto("15-palabra-clave")
    print("SERVICIO", "VoiceWakeService" in shell(f"dumpsys activity services {APP}"))
    esperar("la app sigue viva con la escucha", lambda: shell(f"pidof {APP}").strip())

    # Optimizar.
    shell(f"am force-stop {APP}")
    shell(f"am start -n {APP}/.MainActivity")
    tocar("Optimizar")
    se_ve("Batería")
    se_ve("Espacio")
    foto("16-optimizar")
    tocar("Liberar espacio")
    esperar("se abre el almacenamiento", lambda: APP + "/" not in delante())
    shell("input keyevent BACK")
    time.sleep(1)
    tocar("Volver")

    # Sin Gemini: se explica, no se cierra.
    servidor.shutdown()
    servidor.server_close()
    enviar("hola otra vez")
    se_ve("La conexión falló", exacto=False)
    shell("input keyevent BACK")
    time.sleep(1)
    foto("17-sin-conexion")
    assert "FATAL" not in shell("logcat -d -b crash"), shell("logcat -d -b crash")[-3000:]
    print("TODO BIEN")


if __name__ == "__main__":
    FOTOS.mkdir(exist_ok=True)
    servidor = gemini_de_mentira.crear(9000)
    threading.Thread(target=servidor.serve_forever, daemon=True).start()
    probar()
