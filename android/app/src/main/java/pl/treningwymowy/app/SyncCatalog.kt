package pl.treningwymowy.app

import android.app.Activity
import android.text.InputType
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import org.json.JSONArray
import org.json.JSONObject

/** Nazwy ćwiczeń i miar dla serwera – żeby panel pokazywał „Pa-ta-ka” zamiast „DDK”. */
object SyncCatalog {
    fun build(): JSONObject {
        val ex = JSONObject()
        val metrics = JSONObject()
        for (i in ExerciseRegistry.ALL) {
            val ms = JSONArray()
            for (m in i.metrics) {
                val o = JSONObject().put("key", m.key).put("label", m.label).put("unit", m.unit)
                m.higherBetter?.let { o.put("higher", it) }
                ms.put(o)
                if (!metrics.has(m.key)) metrics.put(m.key, JSONObject(o.toString()).apply { remove("key") })
            }
            ex.put(i.key, JSONObject().put("title", i.title).put("icon", i.icon).put("metrics", ms))
        }
        return JSONObject().put("exercises", ex).put("metrics", metrics)
    }
}

/** Ustawienia wysyłania wyników na serwer (Postępy → „Wysyłanie wyników na serwer”). */
object SyncDialog {

    fun show(a: Activity) {
        val dp = a.resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(22), px(8), px(22), 0)
        }
        fun label(t: String) = TextView(a).apply { text = t; textSize = 14f; setPadding(0, px(10), 0, 0) }
        col.addView(TextView(a).apply {
            textSize = 15f
            text = "Wyniki ćwiczeń mogą trafiać na komputer z programem „Lepsza Mowa – serwer” " +
                "(np. u logopedy albo w domu). Adres i klucz pokazuje okno tego programu. " +
                "Telefon i komputer muszą być w tej samej sieci Wi-Fi."
        })
        val on = CheckBox(a).apply { text = "Wysyłaj wyniki po każdym ćwiczeniu"; textSize = 16f; isChecked = ServerSync.isOn(a) }
        col.addView(on)
        col.addView(label("Adres serwera (np. 192.168.1.10:8765)"))
        val addr = EditText(a).apply {
            setText(ServerSync.address(a)); isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        col.addView(addr)
        col.addView(label("Klucz dostępu"))
        val key = EditText(a).apply {
            setText(ServerSync.key(a)); isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        col.addView(key)
        col.addView(label("Imię lub nazwa (tak będziesz widoczny na serwerze)"))
        val name = EditText(a).apply {
            setText(ServerSync.name(a)); isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        col.addView(name)
        val status = TextView(a).apply { textSize = 14f; setPadding(0, px(10), 0, px(6)); text = ServerSync.status(a) }
        col.addView(status)

        val dlg = AlertDialog.Builder(a)
            .setTitle("Wysyłanie wyników na serwer")
            .setView(android.widget.ScrollView(a).apply { addView(col) })
            .setPositiveButton("Zapisz i wyślij", null)
            .setNeutralButton("Sprawdź połączenie", null)
            .setNegativeButton("Zamknij", null)
            .create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                status.text = "Sprawdzam…"
                val ad = addr.text.toString(); val k = key.text.toString()
                Thread { val r = ServerSync.test(ad, k); a.runOnUiThread { status.text = r } }.start()
            }
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (on.isChecked && addr.text.isBlank()) { status.text = "Wpisz adres serwera."; return@setOnClickListener }
                ServerSync.save(a, on.isChecked, addr.text.toString(), name.text.toString(), key.text.toString())
                if (!on.isChecked) { status.text = "Wysyłanie wyłączone."; return@setOnClickListener }
                status.text = "Wysyłam…"
                Thread { val r = ServerSync.sync(a); a.runOnUiThread { status.text = r } }.start()
            }
        }
        dlg.show()
    }
}
