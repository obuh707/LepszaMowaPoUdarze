package pl.lepszamowa.serwer

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Dane z aplikacji: dla każdego urządzenia plik z opisem (<id>.json) i wynikami (<id>.jsonl,
 * jedna linia JSON na ćwiczenie – ten sam format co historia w aplikacji).
 * Wpis rozpoznajemy po czasie i kluczu ćwiczenia, więc ponowne wysłanie tylko go nadpisuje.
 */
class Store(private val dir: File) {

    class Device(val id: String, var meta: JSONObject, val entries: LinkedHashMap<String, JSONObject>)

    private val devicesDir = File(dir, "urzadzenia").apply { mkdirs() }
    private val catalogFile = File(dir, "katalog.json")
    private val devices = LinkedHashMap<String, Device>()
    private var catalog = JSONObject()

    init {
        devicesDir.listFiles { f -> f.name.endsWith(".json") }?.forEach { f ->
            val id = f.name.removeSuffix(".json")
            if (!validId(id)) return@forEach
            val meta = runCatching { JSONObject(f.readText(Charsets.UTF_8)) }.getOrDefault(JSONObject())
            val entries = LinkedHashMap<String, JSONObject>()
            File(devicesDir, "$id.jsonl").takeIf { it.exists() }?.forEachLine(Charsets.UTF_8) { line ->
                runCatching { JSONObject(line) }.getOrNull()?.let { entries[entryKey(it)] = it }
            }
            devices[id] = Device(id, meta, entries)
        }
        catalog = runCatching { JSONObject(catalogFile.readText(Charsets.UTF_8)) }.getOrDefault(JSONObject())
    }

    companion object {
        private val ID = Regex("^[A-Za-z0-9-]{8,64}$")
        fun validId(id: String) = ID.matches(id)
        fun entryKey(o: JSONObject) = "${o.optLong("time")}|${o.optString("task")}"
    }

    class UploadResult(val added: Int, val updated: Int, val total: Int)

    @Synchronized
    fun upload(body: JSONObject, ip: String): UploadResult {
        val id = body.optString("device")
        require(validId(id)) { "nieprawidłowy identyfikator urządzenia" }
        val now = System.currentTimeMillis()
        val dev = devices.getOrPut(id) {
            Device(id, JSONObject().put("firstSeen", now), LinkedHashMap())
        }
        dev.meta.put("name", body.optString("name").take(80))
        dev.meta.put("platform", body.optString("platform").take(120))
        dev.meta.put("app", body.optString("app").take(40))
        dev.meta.put("lastSeen", now)
        dev.meta.put("lastIp", ip)

        var added = 0
        var updated = 0
        val arr = body.optJSONArray("entries") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            if (e.optLong("time") <= 0 || e.optString("task").isBlank()) continue
            val k = entryKey(e)
            val old = dev.entries[k]
            if (old == null) added++ else if (old.toString() != e.toString()) updated++ else continue
            dev.entries[k] = e
        }
        if (added + updated > 0) {
            val sorted = dev.entries.values.sortedBy { it.optLong("time") }
            dev.entries.clear()
            sorted.forEach { dev.entries[entryKey(it)] = it }
            writeAtomic(File(devicesDir, "$id.jsonl"), sorted.joinToString("") { it.toString() + "\n" })
        }
        dev.meta.put("lastAdded", added)
        if (added > 0) dev.meta.put("lastNewData", now)
        writeAtomic(File(devicesDir, "$id.json"), dev.meta.toString(2))

        body.optJSONObject("catalog")?.let { mergeCatalog(it) }
        return UploadResult(added, updated, dev.entries.size)
    }

    /** Nazwy ćwiczeń i miar przysłane przez aplikacje – nowsze nadpisują starsze, nic nie ginie. */
    private fun mergeCatalog(c: JSONObject) {
        for (section in listOf("exercises", "metrics")) {
            val src = c.optJSONObject(section) ?: continue
            val dst = catalog.optJSONObject(section) ?: JSONObject().also { catalog.put(section, it) }
            for (k in src.keys()) {
                val v = src.optJSONObject(k) ?: continue
                val prev = dst.optJSONObject(k)
                // nie zastępuj opisu z listą miar (z telefonu) uboższym (bez listy)
                if (prev != null && prev.has("metrics") && !v.has("metrics")) {
                    for (kk in v.keys()) if (kk != "metrics") prev.put(kk, v.get(kk))
                } else dst.put(k, v)
            }
        }
        writeAtomic(catalogFile, catalog.toString(1))
    }

    @Synchronized fun catalog(): JSONObject = JSONObject(catalog.toString())

    @Synchronized
    fun summaries(): JSONArray = JSONArray().apply {
        for (d in devices.values.sortedByDescending { it.meta.optLong("lastSeen") }) {
            val o = JSONObject(d.meta.toString())
            o.put("id", d.id)
            o.put("count", d.entries.size)
            // czasy ćwiczeń z ostatnich 60 dni – panel liczy z nich dni, serię itd. w strefie czasu przeglądarki
            val since = System.currentTimeMillis() - 60L * 86_400_000
            o.put("recent", JSONArray(d.entries.values.map { it.optLong("time") }.filter { it >= since }))
            o.put("first", d.entries.values.firstOrNull()?.optLong("time") ?: 0)
            o.put("last", d.entries.values.lastOrNull()?.optLong("time") ?: 0)
            put(o)
        }
    }

    @Synchronized
    fun device(id: String): JSONObject? {
        val d = devices[id] ?: return null
        return JSONObject(d.meta.toString()).put("id", id).put("entries", JSONArray(d.entries.values))
    }

    @Synchronized
    fun setAlias(id: String, alias: String): Boolean {
        val d = devices[id] ?: return false
        if (alias.isBlank()) d.meta.remove("alias") else d.meta.put("alias", alias.trim().take(80))
        writeAtomic(File(devicesDir, "$id.json"), d.meta.toString(2))
        return true
    }

    /** Usunięcie urządzenia: pliki trafiają do folderu „usuniete”, nie znikają od razu. */
    @Synchronized
    fun delete(id: String): Boolean {
        devices.remove(id) ?: return false
        val bin = File(dir, "usuniete").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        for (ext in listOf("json", "jsonl")) {
            val f = File(devicesDir, "$id.$ext")
            if (f.exists()) runCatching { Files.move(f.toPath(), File(bin, "$id-$stamp.$ext").toPath()) }
        }
        return true
    }

    @Synchronized
    fun csv(id: String): String? {
        val d = devices[id] ?: return null
        val keys = LinkedHashSet<String>()
        d.entries.values.forEach { e -> e.keys().forEach { if (it != "time" && it != "task" && it != "detail") keys += it } }
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
        val sb = StringBuilder("\uFEFF")   // BOM – Excel poprawnie pokaże polskie litery
        sb.append((listOf("data", "cwiczenie") + keys + "opis").joinToString(";")).append("\r\n")
        for (e in d.entries.values) {
            val row = ArrayList<String>()
            row += fmt.format(java.util.Date(e.optLong("time")))
            row += e.optString("task")
            for (k in keys) row += if (e.has(k) && !e.isNull(k)) e.opt(k).toString().replace('.', ',') else ""
            row += "\"" + e.optString("detail").replace("\"", "\"\"").replace("\n", " ") + "\""
            sb.append(row.joinToString(";")).append("\r\n")
        }
        return sb.toString()
    }

    @Synchronized fun deviceCount() = devices.size
    @Synchronized fun entryCount() = devices.values.sumOf { it.entries.size }

    private fun writeAtomic(f: File, text: String) {
        val tmp = File(f.path + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        try {
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: Exception) {
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
