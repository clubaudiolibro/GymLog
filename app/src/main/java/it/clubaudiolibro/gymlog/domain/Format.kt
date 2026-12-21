package it.clubaudiolibro.gymlog.domain

import java.text.Collator
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formati italiani: pesi con la virgola, date gg.mm.aa, tempi m:ss. */
object Fmt {
    private val IT = Locale.ITALIAN
    private val kgFormat = DecimalFormat("0.##", DecimalFormatSymbols(IT))
    private val oneDecimal = DecimalFormat("0.#", DecimalFormatSymbols(IT))
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yy", IT)

    /** 22.5 → "22,5"; 60.0 → "60". */
    fun kg(v: Double?): String = if (v == null) "" else kgFormat.format(v)

    /** Un decimale al massimo: 3.0 → "3", 2.75 → "2,8". */
    fun decimal1(v: Double): String = oneDecimal.format(v)

    /** "2026-12-21" → "21.12.26". */
    fun date(day: String): String = LocalDate.parse(day.take(10)).format(dateFormat)

    /** Istante ISO → data locale "gg.mm.aa". */
    fun dateOfInstant(iso: String, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.parse(iso).atZone(zone).toLocalDate().format(dateFormat)

    /** 75 → "1:15". */
    fun time(seconds: Int): String = (seconds / 60).toString() + ":" + (seconds % 60).toString().padStart(2, '0')

    /** Nome di un preset: 45 s, 1 min, 1 min 30. */
    fun presetLabel(s: Int): String = if (s < 60) "$s s" else (s / 60).toString() + " min" + if (s % 60 != 0) " ${s % 60}" else ""

    /** Rende valido un link (aggiunge https:// se manca); null se non è un indirizzo web. */
    fun safeUrl(raw: String?): String? {
        var s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        if (!Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(s)) s = "https://$s"
        return try {
            val u = java.net.URI(s)
            val host = u.host
            if ((u.scheme == "http" || u.scheme == "https") && host != null && host.contains('.')) u.toString() else null
        } catch (e: java.net.URISyntaxException) {
            null
        }
    }

    /** Legge un peso scritto a mano: "22,5" o "22.5". null se non valido. */
    fun parseKg(raw: String): Double? {
        val s = raw.trim().replace(',', '.')
        if (!Regex("^\\d{1,4}(\\.\\d{1,2})?$").matches(s)) return null
        return s.toDouble()
    }
}

private val collator: Collator = Collator.getInstance(Locale.ITALIAN).apply { strength = Collator.PRIMARY }

/** Confronto alfabetico italiano, senza distinguere maiuscole e accenti. */
val byNameComparator: Comparator<String> = Comparator { a, b -> collator.compare(a, b) }

/** Testo normalizzato per la ricerca (minuscolo, senza accenti). */
fun normalizeForSearch(s: String): String =
    Normalizer.normalize(s.lowercase(Locale.ITALIAN), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
