package com.autoiajm.app.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.autoiajm.app.automation.normalizeText
import java.util.Locale

data class Contact(val name: String, val number: String)

sealed interface ContactMatch {
    data class Found(val contact: Contact) : ContactMatch
    /** Hay que preguntar o explicar algo antes de seguir. */
    data class Unclear(val message: String) : ContactMatch
}

/** Busca en la agenda. Los números no se envían a Gemini: solo se usan dentro del teléfono. */
class Contacts(private val context: Context) {

    fun find(who: String): ContactMatch {
        val digits = who.filter { it.isDigit() || it == '+' }
        if (digits.length >= 6 && who.none { it.isLetter() }) {
            return ContactMatch.Found(Contact(who.trim(), international(digits)))
        }
        if (!hasContactsPermission(context)) {
            return ContactMatch.Unclear(
                "Para buscar a $who necesito el permiso de contactos. Actívalo en la sección Voz de AUTOIAJM, o dime el número."
            )
        }
        return when (val match = pickContact(readAll(), who)) {
            is ContactMatch.Found ->
                ContactMatch.Found(match.contact.copy(number = international(match.contact.number)))
            is ContactMatch.Unclear -> match
        }
    }

    private class Row(val contact: Contact, val isPrimary: Boolean, val isMobile: Boolean)

    /** De cada persona, primero el número principal y los móviles, antes que el fijo de casa o del trabajo. */
    private fun readAll(): List<Contact> = buildList<Row> {
        context.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.IS_SUPER_PRIMARY, Phone.TYPE),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val contact = Contact(cursor.getString(0) ?: continue, cursor.getString(1) ?: continue)
                add(Row(contact, cursor.getInt(2) != 0, cursor.getInt(3) == Phone.TYPE_MOBILE))
            }
        }
    }.sortedWith(compareByDescending<Row> { it.isPrimary }.thenByDescending { it.isMobile }).map { it.contact }

    /** WhatsApp necesita el código del país, que en la agenda casi nunca está. */
    private fun international(number: String): String {
        val phone = context.getSystemService(TelephonyManager::class.java)
        val country = listOf(phone.simCountryIso, phone.networkCountryIso, Locale.getDefault().country)
            .firstOrNull { !it.isNullOrBlank() } ?: "PE"
        return PhoneNumberUtils.formatNumberToE164(number, country.uppercase())
            ?: PhoneNumberUtils.normalizeNumber(number)
    }
}

fun hasContactsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

/** Ante la duda no elige: un mensaje a la persona equivocada no se puede deshacer. */
fun pickContact(contacts: List<Contact>, who: String): ContactMatch {
    val wanted = normalizeText(who).removePrefix("mi ").removePrefix("a ")
    fun matching(rule: (String) -> Boolean) =
        contacts.filter { rule(normalizeText(it.name)) }.distinctBy { normalizeText(it.name) }

    val found = matching { it == wanted || it == normalizeText(who) }
        .ifEmpty { matching { name -> (" $name ").contains(" $wanted ") } }
        .ifEmpty { matching { name -> name.split(" ").any { it.startsWith(wanted) } } }
    return when {
        wanted.isEmpty() || found.isEmpty() -> ContactMatch.Unclear("No encuentro a $who en tus contactos. ¿Con qué nombre lo tienes guardado?")
        found.size == 1 -> ContactMatch.Found(found.single())
        else -> ContactMatch.Unclear(
            "Tengo varios: ${found.take(4).joinToString(", ") { it.name }}. ¿A cuál de ellos?"
        )
    }
}
