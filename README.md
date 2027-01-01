# AUTOIAJM

Asistente para Android que conversa con Gemini y hace tareas en el celular.

| Sección | Qué hace |
|---|---|
| Inicio | Chat con el asistente |
| Voz | Le hablas y contesta en voz alta; se puede activar diciendo «Oye James» |
| Auto | Alarmas, temporizadores, abrir apps, buscar, mapas, llamadas, WhatsApp, correo y citas |
| Visión | Responde sobre una foto o una imagen |
| Memoria | Datos que el asistente tiene en cuenta al responder |

Cada persona pone su propia clave gratis de [Gemini](https://aistudio.google.com/apikey) en **Ajustes**.
La clave se guarda solo en el celular. No hace falta ningún servidor.

## Cómo se compila

GitHub lo hace solo ([android-build.yml](.github/workflows/android-build.yml)):

- En `main` firma el APK y lo publica en [Releases](../../releases/latest).
- En las demás ramas lo prueba en un celular simulado (`pruebas/probar.py`) con un Gemini de mentira.

La llave de firma está en el borrador «NO PUBLICAR - llave de firma del APK» de Releases. No lo publiques ni
lo borres: sin esa llave, Android no deja actualizar la app y hay que desinstalarla.
