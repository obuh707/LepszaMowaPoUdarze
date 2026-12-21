package pl.lepszamowa.serwer

import org.json.JSONArray
import org.json.JSONObject
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StoreTest {
    private fun body(vararg entries: JSONObject) = JSONObject()
        .put("device", "abcdef12-3456").put("name", "Jan").put("platform", "Android 14")
        .put("entries", JSONArray(entries.toList()))

    private fun e(t: Long, task: String, v: Double) = JSONObject().put("time", t).put("task", task).put("rate", v)

    @Test
    fun uploadIsIdempotentAndSurvivesRestart() {
        val dir = createTempDirectory("serwer").toFile()
        val s = Store(dir)
        assertEquals(2, s.upload(body(e(1000, "DDK", 4.5), e(2000, "VOWEL", 9.0)), "127.0.0.1").added)
        val again = s.upload(body(e(1000, "DDK", 4.5), e(2000, "VOWEL", 9.0)), "127.0.0.1")
        assertEquals(0, again.added); assertEquals(0, again.updated); assertEquals(2, again.total)
        // ten sam wpis z dopisaną oceną (np. AI) → aktualizacja, nie nowy wpis
        val amended = s.upload(body(e(1000, "DDK", 4.5).put("sense", 4.0)), "127.0.0.1")
        assertEquals(1, amended.updated); assertEquals(2, amended.total)

        val reloaded = Store(dir)
        val d = reloaded.device("abcdef12-3456")!!
        assertEquals(2, d.getJSONArray("entries").length())
        assertEquals(4.0, d.getJSONArray("entries").getJSONObject(0).getDouble("sense"))
        assertEquals("Jan", d.getString("name"))
    }

    @Test
    fun rejectsBadDeviceId() {
        val s = Store(createTempDirectory("serwer").toFile())
        assertFailsWith<IllegalArgumentException> { s.upload(JSONObject().put("device", "../../x"), "1.2.3.4") }
    }
}
