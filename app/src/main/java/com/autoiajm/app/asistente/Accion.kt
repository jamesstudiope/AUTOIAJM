package com.autoiajm.app.asistente

import org.json.JSONException
import org.json.JSONObject

/** Algo que la persona pidió hacer en el celular. */
sealed interface Accion {
    data class Alarma(val hora: Int, val minuto: Int, val texto: String) : Accion
    data class Temporizador(val segundos: Int, val texto: String) : Accion
    data class AbrirApp(val nombre: String) : Accion
    data class Buscar(val texto: String) : Accion
    data class Mapa(val lugar: String) : Accion
    data class Llamar(val numero: String) : Accion
    data class WhatsApp(val numero: String, val texto: String) : Accion
    data class Correo(val para: String, val asunto: String, val texto: String) : Accion
    data class Evento(val titulo: String, val inicio: String) : Accion
    data class Recordar(val titulo: String, val texto: String) : Accion
}

data class Respuesta(val texto: String, val accion: Accion?)

/** Lo que Gemini debe saber para contestar con [Respuesta]. */
fun instrucciones(ahora: String, memorias: List<String>): String = """
Eres AUTOIAJM, un asistente amable dentro de un celular Android. Hablas español sencillo y eres breve.
Ahora es $ahora.

Contesta siempre con un objeto JSON: {"respuesta": "lo que dices", "accion": null}
Si te piden hacer algo que esté en esta lista, pon en "accion" un solo objeto:
{"tipo":"alarma","hora":7,"minuto":30,"texto":"Despertar"}  (hora de 0 a 23; suena la próxima vez que llegue esa hora)
{"tipo":"temporizador","segundos":300,"texto":"Arroz"}
{"tipo":"abrir_app","nombre":"YouTube"}
{"tipo":"buscar","texto":"lo que se busca en internet"}
{"tipo":"mapa","lugar":"dirección o sitio"}
{"tipo":"llamar","numero":"999888777"}
{"tipo":"whatsapp","numero":"51999888777","texto":"mensaje"}  (con código de país; 51 si es un número peruano; numero vacío para elegir el contacto)
{"tipo":"correo","para":"a@b.com","asunto":"…","texto":"…"}
{"tipo":"evento","titulo":"Dentista","inicio":"2026-05-20T16:00"}  (citas y recordatorios para otro día)
{"tipo":"recordar","titulo":"Cumpleaños de Ana","texto":"Es el 4 de mayo"}  (solo si te piden recordar o guardar un dato)
Si falta un dato necesario, como el número o la hora, pregúntalo y deja "accion" en null.
Si te piden algo que no está en la lista, di con sinceridad que no puedes hacerlo.
La alarma y el temporizador se ponen solos. En llamadas, mensajes, correos y eventos solo dejas todo listo: la persona da el último toque, así que nunca digas que ya se envió o se guardó.
${if (memorias.isEmpty()) "" else "\nLo que la persona te pidió recordar. Úsalo cuando ayude:\n" + memorias.joinToString("\n") { "- $it" }}
""".trim()

/** Gemini a veces contesta texto suelto: entonces se muestra tal cual, sin acción. */
fun leerRespuesta(crudo: String): Respuesta {
    val limpio = crudo.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    val json = try {
        JSONObject(limpio)
    } catch (_: JSONException) {
        return Respuesta(crudo.trim(), null)
    }
    val accion = json.optJSONObject("accion")?.let(::leerAccion)
    val texto = json.optString("respuesta").trim()
    return Respuesta(texto.ifEmpty { if (accion != null) "Listo." else "No supe qué contestar." }, accion)
}

private fun leerAccion(a: JSONObject): Accion? {
    fun t(nombre: String) = if (a.isNull(nombre)) "" else a.optString(nombre).trim()
    return when (t("tipo")) {
        "alarma" -> Accion.Alarma(a.optInt("hora", -1), a.optInt("minuto", 0), t("texto"))
            .takeIf { it.hora in 0..23 && it.minuto in 0..59 }
        "temporizador" -> Accion.Temporizador(a.optInt("segundos"), t("texto")).takeIf { it.segundos in 1..86_400 }
        "abrir_app" -> Accion.AbrirApp(t("nombre")).takeIf { it.nombre.isNotEmpty() }
        "buscar" -> Accion.Buscar(t("texto")).takeIf { it.texto.isNotEmpty() }
        "mapa" -> Accion.Mapa(t("lugar")).takeIf { it.lugar.isNotEmpty() }
        "llamar" -> Accion.Llamar(soloNumero(t("numero"))).takeIf { it.numero.isNotEmpty() }
        "whatsapp" -> Accion.WhatsApp(soloNumero(t("numero")).removePrefix("+"), t("texto"))
        "correo" -> Accion.Correo(t("para"), t("asunto"), t("texto"))
        "evento" -> Accion.Evento(t("titulo"), t("inicio")).takeIf { it.titulo.isNotEmpty() }
        "recordar" -> Accion.Recordar(t("titulo"), t("texto")).takeIf { it.titulo.isNotEmpty() || it.texto.isNotEmpty() }
        else -> null
    }
}

private fun soloNumero(texto: String) = texto.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == 0) }
