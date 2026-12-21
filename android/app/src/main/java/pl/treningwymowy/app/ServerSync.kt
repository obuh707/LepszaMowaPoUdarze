package pl.treningwymowy.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Wysyłanie wyników ćwiczeń na serwer „Lepsza Mowa – serwer” (np. komputer logopedy albo domowy PC).
 * Wspólne dla telefonu i Windows: czyta ten sam plik historii co [SpontaneousHistory].
 *
 * Działanie: po każdym zapisanym ćwiczeniu (i przy starcie) wysyła wpisy nowsze niż ostatnio wysłane
 * – z kilkudniowym zapasem, bo oceny AI dopisują się do wpisu już po zapisie. Serwer nadpisuje
 * wpisy o tym samym czasie i ćwiczeniu, więc powtórzenia niczego nie psują.
 */
object ServerSync {

    private const val PREFS = "sync"
    private const val FILE = "spontaneous_history.jsonl"
    private const val RESEND_MS = 3L * 24 * 3600 * 1000
    const val DEFAULT_PORT = 8765

    /** Opis urządzenia, np. „Android 14 – Pixel 7” albo „Windows 11” (ustawiane przez daną wersję aplikacji). */
    @Volatile var platform: String = ""
    @Volatile var appVersion: String = ""

    /** Nazwy ćwiczeń i miar do pokazania na serwerze (klucz → tytuł, ikona, miary); null = serwer pokaże klucze. */
    @Volatile var catalog: (() -> JSONObject)? = null
    @Volatile private var catalogSent = false

    /** Powiadomienie o wyniku wysyłania (np. odświeżenie napisu w ustawieniach). */
    @Volatile var onStatus: ((String) -> Unit)? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(ctx: Context) = prefs(ctx).getBoolean("on", false)
    fun address(ctx: Context) = prefs(ctx).getString("address", "") ?: ""
    fun name(ctx: Context) = prefs(ctx).getString("name", "") ?: ""
    fun key(ctx: Context) = prefs(ctx).getString("key", "") ?: ""
    fun status(ctx: Context) = prefs(ctx).getString("status", "") ?: ""

    /** Stały, losowy identyfikator tej instalacji – serwer rozróżnia po nim urządzenia. */
    fun deviceId(ctx: Context): String {
        val p = prefs(ctx)
        p.getString("device", null)?.let { return it }
        val id = UUID.randomUUID().toString()
        p.edit().putString("device", id).apply()
        return id
    }

    fun save(ctx: Context, on: Boolean, address: String, name: String, key: String) {
        val old = address(ctx)
        val e = prefs(ctx).edit()
            .putBoolean("on", on).putString("address", address.trim())
            .putString("name", name.trim()).putString("key", key.trim())
        // inny serwer → wyślij całą historię od nowa
        if (normalize(old) != normalize(address)) e.putString("lastSent", "0")
        e.apply()
        catalogSent = false
    }

    /** „192.168.1.10” → „http://192.168.1.10:8765”; adres z http(s):// i portem zostaje bez zmian. */
    fun normalize(address: String): String {
        var a = address.trim().trimEnd('/')
        if (a.isEmpty()) return ""
        if (!a.startsWith("http://") && !a.startsWith("https://")) a = "http://$a"
        val hostPart = a.substringAfter("://").substringBefore('/')
        if (!hostPart.substringAfterLast(']').contains(':')) {
            val scheme = a.substringBefore("://")
            val rest = a.substringAfter("://").substringAfter('/', "")
            a = "$scheme://$hostPart:$DEFAULT_PORT" + if (rest.isNotEmpty()) "/$rest" else ""
        }
        return a
    }

    private val lock = Any()
    @Volatile private var running = false
    @Volatile private var pending = false

    /** Wysyłanie w tle (bez czekania); kolejne wywołania w trakcie łączą się w jedno ponowne wysłanie. */
    fun syncAsync(ctx: Context) {
        if (!isOn(ctx) || address(ctx).isBlank()) return
        synchronized(lock) {
            if (running) { pending = true; return }
            running = true
        }
        Thread {
            try {
                do {
                    pending = false
                    runCatching { sync(ctx) }
                } while (pending)
            } finally {
                synchronized(lock) { running = false }
            }
        }.apply { isDaemon = true; name = "wysylanie-na-serwer" }.start()
    }

    private fun lastSent(ctx: Context) = prefs(ctx).getString("lastSent", "0")?.toLongOrNull() ?: 0L

    /** Wysyła wyniki teraz (wywoływać poza wątkiem interfejsu). Zwraca opis wyniku dla użytkownika. */
    @Synchronized
    fun sync(ctx: Context, full: Boolean = false): String {
        val base = normalize(address(ctx))
        if (base.isEmpty()) return setStatus(ctx, "Nie podano adresu serwera.")
        val lines = File(ctx.filesDir, FILE).takeIf { it.exists() }?.readLines().orEmpty()
        val all = lines.mapNotNull { runCatching { JSONObject(it) }.getOrNull() }
        val since = if (full) 0L else lastSent(ctx).let { if (it == 0L) 0L else it - RESEND_MS }
        val toSend = all.filter { it.optLong("time") > since }
        val newest = all.maxOfOrNull { it.optLong("time") } ?: 0L

        return try {
            var reply = post(ctx, base, toSend)
            // serwer ma mniej wpisów niż telefon (np. nowy serwer albo skasowane dane) → całość od nowa
            if (!full && reply.optInt("total", Int.MAX_VALUE) < all.size && toSend.size < all.size)
                reply = post(ctx, base, all)
            prefs(ctx).edit().putString("lastSent", newest.toString()).apply()
            val total = reply.optInt("total", all.size)
            setStatus(ctx, "Wysłano ${fmtTime(System.currentTimeMillis())} – na serwerze $total ${wyniki(total)}.")
        } catch (e: Exception) {
            setStatus(ctx, "Nie udało się wysłać (${fmtTime(System.currentTimeMillis())}): ${describe(e)}")
        }
    }

    /** Sprawdza połączenie i klucz bez wysyłania wyników. */
    fun test(address: String, key: String): String = try {
        val c = open(normalize(address) + "/api/ping", key)
        c.requestMethod = "GET"
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        c.disconnect()
        when (code) {
            in 200..299 -> "Połączono z serwerem: ${runCatching { JSONObject(body).optString("name") }.getOrDefault("").ifBlank { "OK" }}."
            401, 403 -> "Serwer odpowiada, ale klucz jest nieprawidłowy."
            else -> "Serwer odpowiedział błędem $code."
        }
    } catch (e: Exception) {
        "Brak połączenia: ${describe(e)}"
    }

    private fun post(ctx: Context, base: String, entries: List<JSONObject>): JSONObject {
        val body = JSONObject().apply {
            put("device", deviceId(ctx))
            put("name", name(ctx))
            put("platform", platform)
            put("app", appVersion)
            put("entries", JSONArray(entries))
            if (!catalogSent) catalog?.let { f -> runCatching { put("catalog", f()) } }
        }.toString().toByteArray(Charsets.UTF_8)
        val c = open("$base/api/upload", key(ctx))
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.setFixedLengthStreamingMode(body.size)
        c.outputStream.use { it.write(body) }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        c.disconnect()
        when (code) {
            in 200..299 -> {}
            401, 403 -> throw IllegalStateException("nieprawidłowy klucz dostępu")
            else -> throw IllegalStateException("błąd serwera $code")
        }
        catalogSent = true
        return runCatching { JSONObject(text) }.getOrDefault(JSONObject())
    }

    private fun open(url: String, key: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 20000
            if (key.isNotBlank()) setRequestProperty("X-Klucz", key.trim())
        }

    private fun describe(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "nie znaleziono komputera o tym adresie"
        is java.net.ConnectException -> "serwer nie odpowiada (czy jest uruchomiony i w tej samej sieci?)"
        is java.net.SocketTimeoutException -> "za długo czekano na odpowiedź"
        is java.net.MalformedURLException -> "nieprawidłowy adres"
        else -> e.message ?: e.javaClass.simpleName
    }

    private fun setStatus(ctx: Context, s: String): String {
        prefs(ctx).edit().putString("status", s).apply()
        runCatching { onStatus?.invoke(s) }
        return s
    }

    private fun fmtTime(t: Long) = java.text.SimpleDateFormat("d.MM HH:mm", java.util.Locale("pl")).format(java.util.Date(t))

    private fun wyniki(n: Int) = when {
        n == 1 -> "wynik"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "wyniki"
        else -> "wyników"
    }
}
