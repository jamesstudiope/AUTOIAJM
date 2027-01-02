"""Recorre AUTOIAJM en un celular simulado. Lo ejecuta GitHub y deja fotos en pantallas/."""
import html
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
    import base64, io  # TEMPORAL
    from PIL import Image  # TEMPORAL
    im = Image.open(FOTOS / f"{nombre}.png").convert("RGB"); im.thumbnail((460, 1000)); b = io.BytesIO(); im.save(b, "JPEG", quality=70)  # TEMPORAL
    print("FOTO", nombre, base64.b64encode(b.getvalue()).decode(), flush=True)  # TEMPORAL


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
    # Lo último que pasó en la app.
    registro = adb("logcat", "-d", "-v", "time", texto=False).decode(errors="replace").splitlines()
    print("\n".join([l for l in registro if re.search("AUTOIAJM|SpeechRecog|com.autoiajm", l)][-90:]))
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


def quitar_teclado():
    if "mInputShown=true" in shell("dumpsys input_method"):
        shell("input keyevent BACK")
        time.sleep(1)


def enviar(texto):
    escribir(texto)
    se_ve(texto)
    tocar("Enviar")
    quitar_teclado()


def decir(frase):
    """Le habla al celular y espera a que lo oiga."""
    gemini_de_mentira.frases.put(frase)
    esperar(f"oye «{frase}»", gemini_de_mentira.frases.empty, 40)


def tocar_con_accesibilidad(zona):
    """Leer la pantalla apaga un momento la accesibilidad y sale un aviso que empuja todo hacia abajo."""
    vistas = pantalla()
    aviso = next((v[4][1] for v in vistas if v[0] == "Activa el servicio de accesibilidad"), None)
    casilla = next(v[4][1] for v in vistas if v[3].endswith("EditText"))
    sobra = casilla - aviso if aviso else 0
    time.sleep(5)
    x1, y1, x2, y2 = zona
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2 - sobra}")
    time.sleep(1)


def conversar(frase, pregunta=None):
    """Dice algo y comprueba que le llegue a Gemini, sin tocar la pantalla."""
    decir(frase)
    esperar("se lo pregunta a Gemini", lambda: (pregunta or frase) in gemini_de_mentira.preguntas, 15)


def crear_contacto(nombre, numero):
    tabla = "content insert --uri content://com.android.contacts/"
    shell(tabla + "raw_contacts --bind account_type:n: --bind account_name:n:")
    fila = re.findall(r"_id=(\d+)", shell("content query --uri content://com.android.contacts/raw_contacts --projection _id"))[-1]
    datos = f"data --bind raw_contact_id:i:{fila} --bind mimetype:s:vnd.android.cursor.item/"
    shell(tabla + datos + f"name --bind data1:s:'{nombre}'")
    shell(tabla + datos + f"phone_v2 --bind data1:s:{numero} --bind data2:i:2")
    print(shell("content query --uri content://com.android.contacts/data/phones --projection display_name:data1"))


def probar():
    print(adb("install", "-r", str(APK)))
    shell("settings put system font_scale 1.3")  # Mucha gente usa la letra grande.
    shell(f"settings put secure voice_recognition_service {APP}/.EscuchaDeMentira")
    shell(f"am start -n {APP}/.MainActivity")
    se_ve("Abrir Ajustes", segundos=40)
    foto("01-inicio")

    # Ajustes: una clave mala se explica y una buena funciona.
    tocar("Abrir Ajustes")
    escribir("mala")
    quitar_teclado()
    tocar("Guardar y probar")
    se_ve("rechazó la clave", exacto=False)
    escribir("x")
    shell("input keyevent MOVE_END; for i in 1 2 3 4 5 6 7 8; do input keyevent DEL; done")
    shell(f"input text {gemini_de_mentira.CLAVE}")
    quitar_teclado()
    tocar("Guardar y probar")
    se_ve("Gemini responde correctamente", exacto=False)
    foto("02-ajustes")
    tocar("Volver")

    # Memoria y chat.
    tocar("Memoria")
    escribir("Perro")
    escribir("Se llama Toby", casilla=1)
    quitar_teclado()
    tocar("Guardar")
    se_ve("Se llama Toby")
    foto("03-memoria")
    tocar("Volver")
    enviar("hola")
    se_ve("Hola, soy la respuesta.")
    enviar("mi perro")
    se_ve("Tu perro es Toby.")
    foto("04-chat")

    # Charla por voz: se toca el robot una vez y después solo se habla.
    shell(f"pm grant {APP} android.permission.RECORD_AUDIO")
    shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    tocar("Robot AUTOIAJM")
    se_ve("Terminar")
    conversar("hoy comí ceviche")
    foto("05-charla")
    conversar("estaba muy rico")
    antes = len(gemini_de_mentira.preguntas)
    decir("repite")
    conversar("gracias")
    assert len(gemini_de_mentira.preguntas) == antes + 1, "«repite» no debe ir a Gemini"
    decir("adiós")
    se_ve("Toca y conversamos")
    foto("06-voz")

    # Si nadie contesta, se despide sola.
    tocar("Conversar")
    se_ve("Toca y conversamos", segundos=90)

    # Palabra clave, con la app fuera de la vista y sin permiso para mostrarse encima.
    x1, y1, x2, y2 = se_ve("Activar palabra clave")
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(2)
    for _ in range(4):
        if buscar("Permitir en segundo plano"):
            break
        shell("input swipe 500 1700 500 1100 400")
        time.sleep(1)
    foto("07-palabra-clave")
    tocar("Permitir en segundo plano")
    tocar(r"^allow$", exacto=False)
    esperar("Android no la apagará", lambda: APP in shell("dumpsys deviceidle whitelist"), 10)
    shell("input keyevent HOME")
    decir("esto no es contigo")
    conversar("Oye James, qué tal tu día", "qué tal tu día")
    conversar("cuéntame más")
    foto("08-fuera-de-la-app")
    decir("adiós")
    time.sleep(6)
    decir("esto tampoco")
    time.sleep(3)
    decir("hola james")
    conversar("aquí estoy de nuevo")
    for ajeno in ("esto no es contigo", "esto tampoco"):
        assert ajeno not in gemini_de_mentira.preguntas, "sin palabra clave no debe responder"
    decir("adiós")
    time.sleep(6)

    # Pantalla apagada y con el ahorro de energía de Android al máximo.
    shell("dumpsys battery unplug; input keyevent SLEEP")
    time.sleep(3)
    print(shell("dumpsys deviceidle force-idle"))
    conversar("oye james sigues despierto", "sigues despierto")
    conversar("con la pantalla apagada")
    decir("adiós")
    time.sleep(6)
    shell("dumpsys deviceidle unforce; dumpsys battery reset; input keyevent WAKEUP; wm dismiss-keyguard")
    time.sleep(2)

    # Con permiso para mostrarse encima, además abre la pantalla.
    shell(f"appops set {APP} SYSTEM_ALERT_WINDOW allow")
    shell("input keyevent HOME")
    time.sleep(2)
    conversar("oye james ábrete", "ábrete")
    esperar("la palabra clave abre la app", lambda: APP in delante(), 10)
    se_ve("Terminar")
    decir("eso es todo")
    se_ve("Toca y conversamos")
    decir("hay mucha bulla")
    shell("input swipe 500 1700 500 1100 400")
    se_ve("«hay mucha bulla»", exacto=False)
    foto("09-lo-que-oye")

    # Visión: captura la pantalla y pregunta por ella.
    tocar("Volver")
    tocar("Visión")
    tocar("Capturar pantalla")
    for _ in range(3):  # El permiso de Android cambia según la versión.
        aviso = buscar(r"^(start now|start|next|share screen)$", exacto=False)
        if not aviso:
            break
        foto("10-permiso")
        shell(f"input tap {(aviso[0] + aviso[2]) // 2} {(aviso[1] + aviso[3]) // 2}")
        time.sleep(2)
    se_ve("Captura de pantalla", segundos=40)
    tocar("Analizar")
    se_ve("Veo una imagen de prueba.")
    foto("11-vision")
    tocar("Volver")

    # Auto: abre otra app con el servicio de accesibilidad.
    shell(f"settings put secure enabled_accessibility_services {APP}/{APP}.services.AutoIajmAccessibilityService")
    shell("settings put secure accessibility_enabled 1")
    tocar("Tarea")
    se_ve("Preparar pasos")
    tocar_con_accesibilidad(next(v[4] for v in pantalla() if v[3].endswith("EditText")))
    shell("input text 'abre%slos%sajustes'")
    quitar_teclado()
    tocar_con_accesibilidad(se_ve("Preparar pasos"))
    tocar_con_accesibilidad(se_ve("Ejecutar"))
    esperar("Auto abre los ajustes", lambda: "com.android.settings" in delante())
    time.sleep(4)
    volver()
    se_ve("Tarea completada.")
    tocar("Volver")

    # Órdenes de palabra, con la app fuera de la vista. Aquí no se lee la pantalla: eso apaga la accesibilidad.
    shell(f"pm grant {APP} android.permission.READ_CONTACTS")
    crear_contacto("María Prueba", "999888777")
    shell("input keyevent HOME")
    time.sleep(4)
    conversar("oye james abre los ajustes", "abre los ajustes")
    esperar("abre la app pedida", lambda: "com.android.settings" in delante(), 15)
    time.sleep(3)
    shell("input keyevent HOME")
    conversar("oye james pon una alarma", "pon una alarma")
    esperar("pone la alarma", lambda: "7:30" in shell("settings get system next_alarm_formatted"), 15)
    conversar("dile que tardo un poco")
    decir("no")
    conversar("dile que ya llego")
    decir("sí")
    esperar("el mensaje sale", lambda: "Ya llego" in shell("content query --uri content://sms --projection body"), 40)
    foto("13-mensaje")
    assert "Tardo" not in shell("content query --uri content://sms --projection body"), "sin un «sí» no se envía"
    time.sleep(5)
    shell("input keyevent HOME")
    conversar("oye james baja en los ajustes", "baja en los ajustes")
    decir("sí, hazlo")
    esperar("hace la tarea", lambda: "com.android.settings" in delante(), 15)
    time.sleep(8)
    volver()
    shell("input swipe 500 1000 500 1800 400")
    foto("14-ordenes")
    tocar("Volver")
    se_ve("Tarea completada.")
    tocar("Asistente")
    foto("15-historial")
    shell("input swipe 500 700 500 1300 400")
    se_ve("Mensaje enviado a María Prueba.")
    tocar("Volver")

    # Sin Gemini: se explica, no se cierra.
    servidor.shutdown()
    servidor.server_close()
    enviar("hola otra vez")
    se_ve("No se pudo conectar con Gemini", exacto=False)
    foto("12-sin-conexion")
    assert "FATAL" not in shell("logcat -d -b crash"), shell("logcat -d -b crash")[-3000:]
    print("TODO BIEN")


if __name__ == "__main__":
    FOTOS.mkdir(exist_ok=True)
    servidor = gemini_de_mentira.crear(9000)
    threading.Thread(target=servidor.serve_forever, daemon=True).start()
    probar()
