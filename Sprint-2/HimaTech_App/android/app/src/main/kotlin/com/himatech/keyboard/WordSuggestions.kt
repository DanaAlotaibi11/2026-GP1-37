package com.himatech.keyboard

import android.content.Context
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Word suggestions for the strip above the keys.
 *
 * Sources:
 *  - assets/words_ar.tsv, words_en.tsv: FrequencyWords (Hermit Dave, CC BY-SA 4.0), cleaned and
 *    filtered with assets/word_blocklist.txt. Loaded once, off the main thread.
 *  - Words this child used, learned ON THIS PHONE ONLY (see [LearnedWords]).
 * Matching ignores tashkeel and أإآ/ا, ة/ه, ى/ي differences, but suggests the dictionary spelling.
 */
object WordSuggestions {
    private class Dict(val words: Array<String>, val normalized: Array<String>)

    @Volatile private var arabic: Dict? = null
    @Volatile private var english: Dict? = null
    @Volatile private var loading = false

    /** Starts loading the dictionaries in the background; suggestions are empty until then. */
    fun preload(context: Context) {
        synchronized(this) { if (loading) return; loading = true }
        val app = context.applicationContext
        Executors.newSingleThreadExecutor().execute {
            try {
                WordFilter.load(app)
                arabic = read(app, "words_ar.tsv")
                english = read(app, "words_en.tsv")
            } catch (e: Exception) {
                android.util.Log.w("HimaKeyboard", "suggestions: dictionary not loaded (${e.javaClass.simpleName})")
            }
        }
    }

    private fun read(context: Context, asset: String): Dict {
        val words = ArrayList<String>(30000)
        context.assets.open(asset).bufferedReader().useLines { lines ->
            for (line in lines) {
                val tab = line.indexOf('\t')
                val w = if (tab > 0) line.substring(0, tab) else line
                if (w.isNotEmpty() && !WordFilter.isBlocked(w)) words.add(w)
            }
        }
        return Dict(words.toTypedArray(), Array(words.size) { Emojis.normalize(words[it]) })
    }

    /** Up to 3 words for the partial word [prefix], best first. */
    fun suggest(context: Context, prefix: String): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val isArabic = TextBoundary.containsArabic(prefix)
        val dict = (if (isArabic) arabic else english) ?: return emptyList()
        val p = Emojis.normalize(prefix)
        val result = ArrayList<String>(3)
        val seen = HashSet<String>()
        fun add(word: String) {
            val n = Emojis.normalize(word)
            if (seen.add(n)) result.add(word)
        }
        // Words this child uses a lot come first (only if used at least twice).
        for (w in LearnedWords.matching(context, p, isArabic)) { add(w); if (result.size == 3) return result }
        // Then the dictionary, most frequent first.
        for (i in dict.words.indices) {
            if (dict.normalized[i].startsWith(p)) {
                add(dict.words[i])
                if (result.size == 3) break
            }
        }
        return result
    }
}

/** Child-safety filter shared by suggestions and learning. Same rules as the dictionary build. */
object WordFilter {
    @Volatile private var exact: Set<String> = emptySet()
    @Volatile private var roots: List<String> = emptyList()
    @Volatile private var loaded = false

    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        val e = HashSet<String>()
        val r = ArrayList<String>()
        context.assets.open("word_blocklist.txt").bufferedReader().useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val word = Emojis.normalize(line.substringAfter(':'))
                when (line.substringBefore(':')) {
                    "exact" -> e.add(word)
                    "root" -> r.add(word)
                }
            }
        }
        exact = e; roots = r; loaded = true
    }

    fun isBlocked(word: String): Boolean {
        val n = Emojis.normalize(word)
        if (roots.any { n.contains(it) }) return true
        return variants(n).any { it in exact }
    }

    private val prefixes = listOf("", "و", "ف", "ب", "ل", "ك")
    private val suffixes = listOf("ها", "هم", "ك", "ه", "ي")

    private fun variants(w: String): Set<String> {
        val out = HashSet<String>()
        out.add(w)
        for (p in prefixes) {
            if (p.isNotEmpty() && !w.startsWith(p)) continue
            val a = w.substring(p.length)
            out.add(a)
            if (a.startsWith("ال") && a.length > 3) out.add(a.substring(2))
        }
        for (v in out.toList()) for (s in suffixes) if (v.endsWith(s) && v.length > s.length + 1) out.add(v.dropLast(s.length))
        return out
    }
}

/**
 * Words the child uses, kept ONLY on this phone so suggestions improve (like the phone's own keyboard).
 * Stores single words and how often each was used: no sentences, no word order, no times.
 * Never shown to the parent, never in alerts, never sent anywhere. Max [MAX_WORDS] words.
 * Learned only from sent messages the model found Normal (Arabic) or that it doesn't analyze (English),
 * never from password fields or inside HimaTech, and never blocked words.
 * Cleared when the child is unpaired or deleted, or from the parent settings.
 */
object LearnedWords {
    private const val FILE = "himatech_learned_words"
    private const val KEY = "words"
    private const val MAX_WORDS = 2000
    private const val MAX_WORD_LENGTH = 24

    private var cache: HashMap<String, Int>? = null

    @Synchronized
    private fun map(context: Context): HashMap<String, Int> = cache ?: HashMap<String, Int>().also { m ->
        try {
            val o = JSONObject(prefs(context).getString(KEY, "{}") ?: "{}")
            for (k in o.keys()) m[k] = o.optInt(k, 1)
        } catch (e: Exception) { /* start empty */ }
        cache = m
    }

    /** Learns the words of a finished message. The text itself is not kept. */
    @Synchronized
    fun learn(context: Context, message: String) {
        val words = Regex("[\\p{L}']+").findAll(message).map { it.value.trim('\'') }
            .filter { it.length in 2..MAX_WORD_LENGTH && !WordFilter.isBlocked(it) }
            .map { if (TextBoundary.containsArabic(it)) it else it.lowercase() }
            .toList()
        if (words.isEmpty()) return
        val m = map(context)
        for (w in words) m[w] = (m[w] ?: 0) + 1
        if (m.size > MAX_WORDS) {
            // Forget the least used words first.
            m.entries.sortedBy { it.value }.take(m.size - MAX_WORDS).map { it.key }.forEach { m.remove(it) }
        }
        prefs(context).edit().putString(KEY, JSONObject(m as Map<*, *>).toString()).apply()
    }

    /** Learned words starting with normalized [prefix], used at least twice, most used first. */
    @Synchronized
    fun matching(context: Context, prefix: String, arabic: Boolean): List<String> =
        map(context).entries.asSequence()
            .filter { it.value >= 2 && TextBoundary.containsArabic(it.key) == arabic }
            .filter { Emojis.normalize(it.key).startsWith(prefix) && Emojis.normalize(it.key) != prefix }
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }
            .toList()

    @Synchronized
    fun clear(context: Context) {
        cache = HashMap()
        prefs(context).edit().remove(KEY).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
