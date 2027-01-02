# AUTOIAJM

Asistente personal para Android (10 o superior) que usa la API de Gemini.

## Qué hace

- **Asistente**: chat con Gemini. La conversación se guarda en el teléfono.
- **Voz**: conversa hablando. Escucha, responde en voz alta y vuelve a escuchar, sin tocar la pantalla,
  hasta que te despides («adiós», «eso es todo») o dejas de hablar. «Repite» lo dice otra vez.
  Opcionalmente, empieza con «Oye James» u «Hola auto», también con la app fuera de la vista o con
  la pantalla apagada. Para eso hay que encender «Responder fuera de la app» en la pantalla Voz.
- **Órdenes**: por voz o por escrito, abre apps, pone alarmas, busca, llama y envía mensajes por WhatsApp o
  SMS. Antes de enviar lee el mensaje y espera un «sí». Necesita los permisos de Contactos y Accesibilidad.
- **Visión**: hace una captura de pantalla y responde preguntas sobre ella.
- **Auto**: convierte una orden en pasos, que revisas antes de que se ejecuten en otras apps.
- **Memoria**: datos que el asistente tiene en cuenta en el chat.
- **Burbuja flotante**: abre AUTOIAJM desde cualquier app.

## Primeros pasos

1. Descarga `autoiajm.apk` de [Releases](../../releases/latest) en el celular y ábrelo.
2. Consigue una clave en <https://aistudio.google.com/apikey>.
3. En la app, abre **Ajustes**, pega la clave y pulsa **Guardar y probar**.
4. Activa los permisos que necesites: Accesibilidad (Auto) y Superposición (burbuja y voz).

Si Android muestra Accesibilidad como «Ajuste restringido»: Información de la app → menú ⋮ →
*Permitir ajustes restringidos*.

## Compilar

Requiere JDK 17 y el SDK de Android.

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Publicación

Cada cambio en `main` compila, firma y publica el APK en Releases. Las demás ramas se prueban en un
celular simulado (`pruebas/`), con un Gemini y un micrófono de mentira, y no publican nada.

El borrador de Releases «NO PUBLICAR - llave de firma del APK» guarda la llave. No lo publiques ni lo
borres: sin ella, Android no acepta las actualizaciones y habría que desinstalar la app.

## Backend opcional

`main.py` es un servidor independiente; la app no lo usa. No tiene autenticación: no lo publiques en
internet sin añadirla, porque cualquiera podría gastar tu cuota de Gemini.

```bash
pip install -r requirements.txt
GEMINI_API_KEY=tu_clave uvicorn main:app
```
