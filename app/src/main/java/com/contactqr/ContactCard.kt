package com.contactqr

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/** type: CELL / WORK / HOME (για τα websites δεν χρησιμοποιείται). */
data class LabeledValue(val type: String, val value: String)

data class ContactCard(
    val firstName: String = "",
    val lastName: String = "",
    val phones: List<LabeledValue> = emptyList(),
    val emails: List<LabeledValue> = emptyList(),
    val company: String = "",
    val title: String = "",
    val websites: List<LabeledValue> = emptyList(),
    val address: String = "",
    val notes: String = "",
) {
    val displayName: String get() = "$firstName $lastName".trim()

    /** Κενή = κανένα πεδίο δεν θα μεταφερόταν (ίδιος κανόνας με τη φόρμα: «ό,τι αφήσεις κενό δεν μεταφέρεται»). */
    val isEmpty: Boolean
        get() = listOf(firstName, lastName, company, title, address, notes).all { it.isBlank() } &&
            listOf(phones, emails, websites).all { list -> list.none { it.value.isNotBlank() } }
}

/**
 * Αποθήκευση της κάρτας στο τηλέφωνο. Μένει μόνο τοπικά, ό,τι συμπληρώνει ο χρήστης.
 */
class CardStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("contact_qr", Context.MODE_PRIVATE)

    fun load(): ContactCard =
        prefs.getString(KEY_CARD, null)?.let { CardCodec.fromJson(it) } ?: ContactCard()

    fun save(card: ContactCard) {
        // keepBlank: οι κενές γραμμές της φόρμας δεν χάνονται όταν αλλάζει καρτέλα.
        prefs.edit().putString(KEY_CARD, CardCodec.toJson(card, keepBlank = true)).apply()
    }

    private companion object {
        const val KEY_CARD = "card"
    }
}

/**
 * Η κάρτα μεταφέρεται ως σύνδεσμο https://<cardHost>/#<payload>, που μπαίνει σε κώδικα QR.
 *
 * payload = base64url(deflate-raw(JSON)). Τα δεδομένα βρίσκονται στο fragment (#),
 * που δεν στέλνεται ποτέ στον server. Έτσι:
 *  - η εφαρμογή Contact QR τα διαβάζει από τον κώδικα QR, χωρίς internet,
 *  - ένα iPhone (ή Android χωρίς την εφαρμογή) ανοίγει τη σελίδα, που φτιάχνει το .vcf τοπικά.
 */
object CardCodec {
    private const val MAX_DECODED_BYTES = 64 * 1024

    /**
     * keepBlank = false (μεταφορά): trim και παράλειψη κενών τιμών, για μικρότερο σύνδεσμο.
     * keepBlank = true (τοπική αποθήκευση): οι τιμές μένουν όπως τις έγραψε ο χρήστης,
     * μαζί με τις κενές γραμμές λιστών που μόλις πρόσθεσε.
     */
    fun toJson(card: ContactCard, keepBlank: Boolean = false): String {
        val o = JSONObject()
        o.put("v", 1)
        o.putText("f", card.firstName, keepBlank)
        o.putText("l", card.lastName, keepBlank)
        o.putPairs("p", card.phones, keepBlank)
        o.putPairs("e", card.emails, keepBlank)
        o.putText("o", card.company, keepBlank)
        o.putText("t", card.title, keepBlank)
        val urls = if (keepBlank) card.websites.map { it.value }
        else card.websites.map { it.value.trim() }.filter { it.isNotEmpty() }
        if (urls.isNotEmpty()) o.put("u", JSONArray(urls))
        o.putText("a", card.address, keepBlank)
        o.putText("n", card.notes, keepBlank)
        return o.toString()
    }

    fun fromJson(json: String): ContactCard? = try {
        val o = JSONObject(json)
        ContactCard(
            firstName = o.optString("f"),
            lastName = o.optString("l"),
            phones = o.getPairs("p"),
            emails = o.getPairs("e"),
            company = o.optString("o"),
            title = o.optString("t"),
            websites = o.optJSONArray("u")?.let { arr ->
                (0 until arr.length()).map { LabeledValue("URL", arr.optString(it)) }
            } ?: emptyList(),
            address = o.optString("a"),
            notes = o.optString("n"),
        )
    } catch (e: Exception) {
        null
    }

    fun toUrl(card: ContactCard): String =
        "https://${BuildConfig.CARD_HOST}${BuildConfig.CARD_PATH}/#${encodePayload(card)}"

    /** Επιστρέφει την κάρτα μόνο αν ο σύνδεσμος ανήκει στο δικό μας domain. */
    fun fromUrl(url: String): ContactCard? {
        val uri = Uri.parse(url)
        if (uri.scheme != "https" || uri.host != BuildConfig.CARD_HOST) return null
        val path = uri.path ?: return null
        if (path != BuildConfig.CARD_PATH && path != BuildConfig.CARD_PATH + "/") return null
        val payload = uri.encodedFragment ?: return null
        return decodePayload(payload)
    }

    private fun encodePayload(card: ContactCard): String {
        val raw = toJson(card).toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        val out = ByteArrayOutputStream()
        try {
            deflater.setInput(raw)
            deflater.finish()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                out.write(buf, 0, deflater.deflate(buf))
            }
        } finally {
            deflater.end()
        }
        return Base64.encodeToString(
            out.toByteArray(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
    }

    private fun decodePayload(payload: String): ContactCard? {
        val inflater = Inflater(true)
        return try {
            val compressed = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1024)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
                if (out.size() > MAX_DECODED_BYTES) return null // προστασία από "zip bomb"
            }
            fromJson(out.toString(Charsets.UTF_8.name()))
        } catch (e: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun JSONObject.putText(key: String, value: String, keepBlank: Boolean) {
        val v = if (keepBlank) value else value.trim()
        if (v.isNotEmpty()) put(key, v)
    }

    private fun JSONObject.putPairs(key: String, list: List<LabeledValue>, keepBlank: Boolean) {
        val arr = JSONArray()
        list.filter { keepBlank || it.value.isNotBlank() }.forEach {
            arr.put(JSONArray().put(it.type).put(if (keepBlank) it.value else it.value.trim()))
        }
        if (arr.length() > 0) put(key, arr)
    }

    private fun JSONObject.getPairs(key: String): List<LabeledValue> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONArray(i)?.let { LabeledValue(it.optString(0, "CELL"), it.optString(1)) }
        }
    }
}
