"""Hace de Gemini y de micrófono para la prueba: no gasta cuota, ni necesita una clave, ni que alguien hable."""
import base64
import json
import queue
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

CLAVE = "clave-de-prueba"
frases = queue.Queue()  # Lo que se le «dice» al celular.
ACCIONES = {
    "alarma": {"tipo": "alarma", "hora": 7, "minuto": 30, "texto": "Despertar"},
    "abre los ajustes": {"tipo": "abrir_app", "nombre": "Settings"},
    "tardo un poco": {"tipo": "sms", "nombre": "maria", "texto": "Tardo un poco"},
    "ya llego": {"tipo": "sms", "nombre": "maria", "texto": "Ya llego"},
    "baja en los ajustes": {"tipo": "tarea", "texto": "abre los ajustes y baja"},
}
preguntas = []  # Lo que la app le preguntó a Gemini.


def contestar(pedido):
    if "steps" in json.dumps(pedido.get("generationConfig")):  # Auto pide una lista de pasos.
        return json.dumps({"steps": [{"action": "open_app", "target": "Settings"}, {"action": "scroll_down"}]})
    partes = pedido["contents"][-1]["parts"]
    pregunta = partes[-1]["text"]
    preguntas.append(pregunta)
    if "inlineData" in partes[0]:
        foto = base64.b64decode(partes[0]["inlineData"]["data"])
        assert foto[:2] == b"\xff\xd8", "la imagen debe llegar como JPEG"
        return "Veo una imagen de prueba."
    instrucciones = pedido.get("systemInstruction", {}).get("parts", [{}])[0].get("text", "")
    for clave, accion in ACCIONES.items():
        if clave in pregunta:
            return json.dumps({"respuesta": "Claro.", "accion": accion}, ensure_ascii=False)
    if "perro" in pregunta:
        return "Tu perro es Toby." if "Perro: Se llama Toby" in instrucciones else "No lo sé."
    if "conversando en voz alta" in instrucciones:
        return "Qué bueno que me cuentes. ¿Y qué más? 😀"
    return "Hola, soy la respuesta."


class Gemini(BaseHTTPRequestHandler):
    def do_GET(self):
        frase = ""
        if self.path == "/frase" and not frases.empty():
            frase = frases.get()
            print("oyó:", frase, flush=True)
        self._enviar(200, frase.encode(), "text/plain; charset=utf-8")

    def do_POST(self):
        pedido = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if self.headers.get("x-goog-api-key") != CLAVE:
            codigo, datos = 400, {"error": {"message": "API key not valid."}}
        else:
            codigo = 200
            datos = {"candidates": [{"content": {"role": "model", "parts": [{"text": contestar(pedido)}]}}]}
        self._enviar(codigo, json.dumps(datos).encode(), "application/json")

    def _enviar(self, codigo, cuerpo, tipo):
        self.send_response(codigo)
        self.send_header("Content-Type", tipo)
        self.send_header("Content-Length", str(len(cuerpo)))
        self.end_headers()
        self.wfile.write(cuerpo)

    def log_message(self, *_):
        pass


def crear(puerto):
    return ThreadingHTTPServer(("0.0.0.0", puerto), Gemini)
