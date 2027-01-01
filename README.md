# AUTOIAJM

Asistente personal para Android (10 o superior) que usa la API de Gemini.

## Qué hace

- **Asistente**: chat con Gemini. La conversación se guarda en el teléfono.
- **Voz**: habla y escucha la respuesta. Opcionalmente, se activa con «Oye James» u «Hola auto».
- **Visión**: hace una captura de pantalla y responde preguntas sobre ella.
- **Auto**: convierte una orden en pasos, que revisas antes de que se ejecuten en otras apps.
- **Memoria**: datos que el asistente tiene en cuenta en el chat.
- **Burbuja flotante**: abre AUTOIAJM desde cualquier app.

## Primeros pasos

1. Instala el APK (pestaña *Actions* → última compilación → `AUTOIAJM-debug-apk`).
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

## Backend opcional

`main.py` es un servidor independiente; la app no lo usa. No tiene autenticación: no lo publiques en
internet sin añadirla, porque cualquiera podría gastar tu cuota de Gemini.

```bash
pip install -r requirements.txt
GEMINI_API_KEY=tu_clave uvicorn main:app
```
