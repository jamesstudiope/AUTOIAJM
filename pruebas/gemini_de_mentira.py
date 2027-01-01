"""Contesta como Gemini, pero siempre lo mismo: así la prueba no gasta la cuota ni necesita una clave."""
import base64
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

CLAVE = "clave-de-prueba"


def contestar(pedido):
    instrucciones = pedido["system_instruction"]["parts"][0]["text"]
    partes = pedido["contents"][-1]["parts"]
    pregunta = partes[-1]["text"].lower()
    if "inline_data" in partes[0]:
        foto = base64.b64decode(partes[0]["inline_data"]["data"])
        assert foto[:2] == b"\xff\xd8", "la imagen debe llegar como JPEG"
        return "Veo una imagen de prueba."
    accion, respuesta = None, "Hola, soy la respuesta."
    if "alarma" in pregunta:
        accion, respuesta = {"tipo": "alarma", "hora": 7, "minuto": 30, "texto": "Despertar"}, "Pongo la alarma."
    elif "abre" in pregunta:
        accion, respuesta = {"tipo": "abrir_app", "nombre": "settings"}, "Abro los ajustes."
    elif "inventada" in pregunta:
        accion, respuesta = {"tipo": "abrir_app", "nombre": "inventada"}, "La abro."
    elif "recuerda" in pregunta:
        accion, respuesta = {"tipo": "recordar", "titulo": "Color favorito", "texto": "Azul"}, "Lo recordaré."
    elif "color" in pregunta:
        respuesta = "Tu color es azul." if "Color favorito: Azul" in instrucciones else "No lo sé."
    return json.dumps({"respuesta": respuesta, "accion": accion}, ensure_ascii=False)


class Gemini(BaseHTTPRequestHandler):
    def do_POST(self):
        pedido = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if self.headers.get("x-goog-api-key") != CLAVE:
            return self._enviar(400, {"error": {"message": "API key not valid."}})
        texto = contestar(pedido)
        self._enviar(200, {"candidates": [{"content": {"role": "model", "parts": [{"text": texto}]}}]})

    def _enviar(self, codigo, datos):
        cuerpo = json.dumps(datos).encode()
        self.send_response(codigo)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(cuerpo)))
        self.end_headers()
        self.wfile.write(cuerpo)


def crear(puerto):
    return ThreadingHTTPServer(("0.0.0.0", puerto), Gemini)
