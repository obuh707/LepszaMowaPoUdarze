package pl.lepszamowa.serwer

import java.io.File
import java.security.SecureRandom
import java.util.Properties

/**
 * Ustawienia serwera w pliku serwer.properties (w folderze danych). Tworzony przy pierwszym uruchomieniu
 * z losowym kluczem dostępu – ten klucz wpisuje się w aplikacji, żeby obcy nie mogli wysyłać danych.
 */
class Config(val dataDir: File) {
    val file = File(dataDir, "serwer.properties")
    var port = 8765
    var key = ""
    var password = ""
    var name = "Lepsza Mowa – serwer"

    init {
        dataDir.mkdirs()
        val p = Properties()
        val existed = file.exists()
        if (existed) file.reader(Charsets.UTF_8).use { p.load(it) }
        port = p.getProperty("port")?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 8765
        key = p.getProperty("klucz")?.trim() ?: randomKey()
        password = p.getProperty("haslo")?.trim() ?: ""
        name = p.getProperty("nazwa")?.trim()?.ifBlank { null } ?: name
        if (!existed) save()
    }

    fun save() {
        file.writeText("""
            |# Ustawienia serwera Lepsza Mowa. Po zmianie uruchom serwer ponownie.
            |#
            |# port – numer portu (domyślnie 8765; taki sam wpisz w aplikacji, jeśli go zmienisz)
            |port=$port
            |#
            |# klucz – wpisz go w aplikacji (Postępy → Wysyłanie na serwer). Puste = bez klucza (niezalecane).
            |klucz=$key
            |#
            |# haslo – hasło panelu w przeglądarce. Puste = panel działa tylko na tym komputerze.
            |# Ustaw je, jeśli chcesz oglądać wyniki z innego komputera lub telefonu.
            |haslo=$password
            |#
            |# nazwa – pokazywana w panelu i w aplikacji po teście połączenia
            |nazwa=$name
            |""".trimMargin(), Charsets.UTF_8)
    }

    private fun randomKey(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"   // bez 0/O i 1/I – łatwiej przepisać
        val r = SecureRandom()
        return (1..8).map { chars[r.nextInt(chars.length)] }.joinToString("")
    }
}
