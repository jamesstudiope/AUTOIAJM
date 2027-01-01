package com.autoiajm.app.data

import android.content.Context

/** Lo que la persona elige en la app. Se queda en el celular. */
class Ajustes(context: Context) {
    private val prefs = context.getSharedPreferences("autoiajm_prefs", Context.MODE_PRIVATE)

    var clave: String
        get() = prefs.getString("gemini_api_key", "").orEmpty().trim()
        set(valor) = prefs.edit().putString("gemini_api_key", valor.trim()).apply()

    var respuestaEnVoz: Boolean
        get() = prefs.getBoolean("respuesta_en_voz", true)
        set(valor) = prefs.edit().putBoolean("respuesta_en_voz", valor).apply()
}
