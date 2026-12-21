package pl.lepszamowa.serwer

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.Executors

/**
 * Serwer HTTP: przyjmuje wyniki z aplikacji (/api/upload, z kluczem) i pokazuje panel w przeglądarce.
 * Panel bez hasła jest dostępny tylko z tego komputera; z innych – po ustawieniu hasła (logowanie przeglądarki).
 */
class Server(private val cfg: Config, private val store: Store) {

    /** Ostatnie zdarzenie (do okna programu). */
    @Volatile var onEvent: ((String) -> Unit)? = null

    private lateinit var http: HttpServer

    fun start() {
        http = HttpServer.create(InetSocketAddress(cfg.port), 0)
        http.executor = Executors.newFixedThreadPool(8)
        http.createContext("/") { ex -> runCatching { handle(ex) }.onFailure { err ->
            runCatching { send(ex, 500, "text/plain", "Błąd serwera: ${err.message}".toByteArray()) }
        }; ex.close() }
        http.start()
    }

    fun stop() = http.stop(0)

    private fun handle(ex: HttpExchange) {
        val path = ex.requestURI.path
        val method = ex.requestMethod
        when {
            path == "/api/ping" -> {
                if (!keyOk(ex)) return json(ex, 401, JSONObject().put("error", "klucz"))
                json(ex, 200, JSONObject().put("ok", true).put("name", cfg.name))
            }
            path == "/api/upload" && method == "POST" -> upload(ex)
            path.startsWith("/api/") -> { if (panelOk(ex)) panelApi(ex, path, method) }
            method == "GET" -> { if (panelOk(ex)) static(ex, path) }
            else -> send(ex, 405, "text/plain", "Metoda niedozwolona".toByteArray())
        }
    }

    // ---------------- aplikacje ----------------

    private fun keyOk(ex: HttpExchange): Boolean {
        if (cfg.key.isBlank()) return true
        val got = ex.requestHeaders.getFirst("X-Klucz")?.trim().orEmpty()
        return MessageDigest.isEqual(got.uppercase().toByteArray(), cfg.key.uppercase().toByteArray())
    }

    private fun upload(ex: HttpExchange) {
        if (!keyOk(ex)) {
            onEvent?.invoke("Odrzucono wysyłkę z ${ip(ex)} – zły klucz dostępu")
            return json(ex, 401, JSONObject().put("error", "nieprawidłowy klucz"))
        }
        val bytes = readBody(ex, 25 * 1024 * 1024) ?: return json(ex, 413, JSONObject().put("error", "za duże dane"))
        val body = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull()
            ?: return json(ex, 400, JSONObject().put("error", "nieprawidłowe dane"))
        val r = try { store.upload(body, ip(ex)) } catch (e: IllegalArgumentException) {
            return json(ex, 400, JSONObject().put("error", e.message))
        }
        val who = body.optString("name").ifBlank { body.optString("platform").ifBlank { "urządzenie" } }
        onEvent?.invoke("$who: nowe ${r.added}, zmienione ${r.updated}, razem ${r.total}")
        json(ex, 200, JSONObject().put("ok", true).put("added", r.added).put("updated", r.updated).put("total", r.total))
    }

    // ---------------- panel ----------------

    private fun isLocal(ex: HttpExchange) = ex.remoteAddress.address.isLoopbackAddress

    private fun panelOk(ex: HttpExchange): Boolean {
        if (cfg.password.isBlank()) {
            if (isLocal(ex)) return true
            send(ex, 403, "text/html; charset=utf-8", ("<meta charset=utf-8><body style='font-family:sans-serif;padding:30px'>" +
                "<h2>Panel jest dostępny tylko na komputerze z serwerem</h2>" +
                "<p>Aby oglądać wyniki z innego komputera lub telefonu, ustaw hasło panelu w pliku " +
                "<code>serwer.properties</code> (linia <code>haslo=...</code>) i uruchom serwer ponownie.</p>").toByteArray())
            return false
        }
        val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
        if (auth.startsWith("Basic ")) {
            val dec = runCatching { String(Base64.getDecoder().decode(auth.removePrefix("Basic ").trim()), Charsets.UTF_8) }.getOrDefault("")
            val pass = dec.substringAfter(':', "")
            if (MessageDigest.isEqual(pass.toByteArray(), cfg.password.toByteArray())) return true
        }
        ex.responseHeaders.add("WWW-Authenticate", "Basic realm=\"Lepsza Mowa - panel\", charset=\"UTF-8\"")
        send(ex, 401, "text/plain; charset=utf-8", "Podaj hasło panelu (dowolna nazwa użytkownika).".toByteArray())
        return false
    }

    private fun panelApi(ex: HttpExchange, path: String, method: String) {
        val parts = path.removePrefix("/api/").split('/')
        when {
            parts == listOf("info") -> json(ex, 200, JSONObject()
                .put("name", cfg.name).put("port", cfg.port).put("key", cfg.key)
                .put("addresses", lanAddresses()).put("dataDir", cfg.dataDir.absolutePath)
                .put("local", isLocal(ex)).put("version", VERSION))
            parts == listOf("devices") -> json(ex, 200, JSONObject().put("devices", store.summaries()))
            parts == listOf("catalog") -> json(ex, 200, store.catalog())
            parts.size == 2 && parts[0] == "device" && method == "GET" ->
                store.device(parts[1])?.let { json(ex, 200, it) } ?: json(ex, 404, JSONObject().put("error", "brak"))
            parts.size == 3 && parts[0] == "device" && parts[2] == "csv" -> {
                val csv = store.csv(parts[1]) ?: return json(ex, 404, JSONObject().put("error", "brak"))
                ex.responseHeaders.add("Content-Disposition", "attachment; filename=\"wyniki-${parts[1].take(8)}.csv\"")
                send(ex, 200, "text/csv; charset=utf-8", csv.toByteArray(Charsets.UTF_8))
            }
            parts.size == 3 && parts[0] == "device" && parts[2] == "alias" && method == "POST" -> {
                val b = readBody(ex, 10_000)?.let { runCatching { JSONObject(String(it, Charsets.UTF_8)) }.getOrNull() } ?: JSONObject()
                json(ex, if (store.setAlias(parts[1], b.optString("alias"))) 200 else 404, JSONObject().put("ok", true))
            }
            parts.size == 3 && parts[0] == "device" && parts[2] == "delete" && method == "POST" ->
                json(ex, if (store.delete(parts[1])) 200 else 404, JSONObject().put("ok", true))
            else -> json(ex, 404, JSONObject().put("error", "nie ma takiego adresu"))
        }
    }

    private fun static(ex: HttpExchange, path: String) {
        val name = when (path) { "/", "" -> "index.html"; else -> path.removePrefix("/") }
        if (name.contains("..") || name.contains('\\')) return send(ex, 404, "text/plain", ByteArray(0))
        val bytes = javaClass.getResourceAsStream("/panel/$name")?.use { it.readBytes() }
            ?: return send(ex, 404, "text/plain; charset=utf-8", "Nie znaleziono".toByteArray())
        val type = when (name.substringAfterLast('.')) {
            "html" -> "text/html; charset=utf-8"; "js" -> "text/javascript; charset=utf-8"
            "css" -> "text/css; charset=utf-8"; "svg" -> "image/svg+xml"; "png" -> "image/png"
            else -> "application/octet-stream"
        }
        send(ex, 200, type, bytes)
    }

    // ---------------- pomocnicze ----------------

    private fun ip(ex: HttpExchange) = ex.remoteAddress.address.hostAddress

    private fun readBody(ex: HttpExchange, max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(65536)
        ex.requestBody.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > max) return null
            }
        }
        return out.toByteArray()
    }

    private fun json(ex: HttpExchange, code: Int, o: JSONObject) =
        send(ex, code, "application/json; charset=utf-8", o.toString().toByteArray(Charsets.UTF_8))

    private fun send(ex: HttpExchange, code: Int, type: String, bytes: ByteArray) {
        ex.responseHeaders.set("Content-Type", type)
        ex.responseHeaders.set("Cache-Control", "no-store")
        ex.responseHeaders.set("X-Content-Type-Options", "nosniff")
        ex.sendResponseHeaders(code, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) ex.responseBody.use { it.write(bytes) }
    }

    companion object {
        /** Adresy tego komputera w sieci lokalnej (do wpisania w aplikacji). */
        fun lanAddresses(): List<String> = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .filterNot { n -> listOf("vmware", "virtualbox", "vethernet", "hyper-v", "docker", "wsl").any { n.displayName.lowercase().contains(it) } }
                .flatMap { it.inetAddresses.toList() }
                .filter { it is java.net.Inet4Address && !it.isLinkLocalAddress }
                .map(InetAddress::getHostAddress)
                .sortedBy { if (it.startsWith("192.168.")) 0 else if (it.startsWith("10.")) 1 else 2 }
        }.getOrDefault(emptyList())
    }
}
