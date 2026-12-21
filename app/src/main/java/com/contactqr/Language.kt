package com.contactqr

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Η γλώσσα της εφαρμογής: «el» (ελληνικά) ή «en» (αγγλικά).
 *
 * Η επιλογή αποθηκεύεται στις SharedPreferences. Αν δεν έχει γίνει ακόμα επιλογή,
 * η εφαρμογή χρησιμοποιεί τη γλώσσα της συσκευής (ελληνικά αν είναι ελληνική, αλλιώς αγγλικά).
 */
object AppLanguage {
    const val GREEK = "el"
    const val ENGLISH = "en"

    private const val PREFS = "contact_qr"   // ίδιο αρχείο με την κάρτα
    private const val KEY_LANGUAGE = "language"

    /** Ισχύει μόνο αν ο χρήστης έχει διαλέξει γλώσσα. Αλλιώς δείχνουμε τον πρώτο διάλογο. */
    fun isChosen(context: Context): Boolean = prefs(context).contains(KEY_LANGUAGE)

    /** Η γλώσσα που ισχύει τώρα: «el» ή «en». */
    fun current(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE, null)
            ?: if (Locale.getDefault().language == "el") GREEK else ENGLISH

    fun set(context: Context, language: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, language).apply()
    }

    /**
     * Φτιάχνει Context με τη γλώσσα που έχει επιλέξει ο χρήστης.
     * Τα strings.xml φορτώνουν από αυτό το Context, άρα όλη η οθόνη εμφανίζεται στη σωστή γλώσσα.
     */
    fun wrap(base: Context): Context {
        val locale = Locale.forLanguageTag(current(base))
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
