package pl.lepszamowa.desktop

import pl.treningwymowy.app.LadderContent
import pl.treningwymowy.app.SpontaneousContent
import pl.treningwymowy.app.SpontaneousHistory
import pl.treningwymowy.app.VoiceContent
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Dimension
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.swing.JComboBox
import javax.swing.JLabel
import javax.swing.JPanel

/** Wykresy wyników z kolejnych ćwiczeń – lista ćwiczeń i miar budowana z historii. */
class ProgressScreen(private val win: MainWindow, private val initial: String? = null) : JPanel(BorderLayout()), Screen {
    override val component: Component get() = this

    companion object {
        private val TITLES: Map<String, String> by lazy {
            mapOf("WORDS" to "Słowa", "SENTENCES" to "Zdania", "TWISTERS" to "Łamańce językowe", "STRESS" to "Akcent w zdaniu",
                CheckupScreen.KEY to "Test tygodniowy", "RELAX" to "Oddech i luz") +
                SpontaneousContent.Task.values().associate { it.name to plain(it.title) } +
                VoiceContent.Exercise.values().associate { it.name to plain(it.title) } +
                LadderContent.SOUNDS.flatMap { snd -> LadderContent.Level.values().map { lv ->
                    LadderContent.historyKey(snd, lv) to "Drabinka ${snd.sounds} – ${lv.title.lowercase()}" } }
        }

        /** Czytelne nazwy miar (klucz → nazwa, jednostka). */
        private val LABELS = mapOf(
            "firstTry" to ("Za 1. razem" to "%"), "passed" to ("Zaliczone" to "%"), "score" to ("Wynik zadania" to ""),
            "duration" to ("Czas" to "s"), "loudness" to ("Głośność" to "dB"), "loudnessSd" to ("Wahania głośności" to "dB"),
            "drop" to ("Słabnięcie" to "dB"), "pitchSd" to ("Wahania tonu" to "półt."), "tremorF0" to ("Drżenie tonu" to "%"),
            "tremorAmp" to ("Drżenie głośności" to "%"), "tremorHz" to ("Rytm drżenia" to "Hz"), "jitter" to ("Jitter" to "%"),
            "shimmer" to ("Shimmer" to "%"), "pitch" to ("Wysokość głosu" to "Hz"), "inZone" to ("W strefie" to "%"),
            "below" to ("Za cicho" to "%"), "rate" to ("Tempo" to "syl/s"), "regularity" to ("Nierówność rytmu" to "%"),
            "range" to ("Rozpiętość / melodia" to "półt."), "correct" to ("Trafność" to "%"), "change" to ("Zmiana tonu" to "półt."),
            "count" to ("Liczba" to ""), "fade" to ("Słabnięcie głosu" to "dB"), "accuracy" to ("Wyraźne słowa" to "%"),
            "match" to ("Zgodność" to "%"), "pitchSpread" to ("Różnica tonu" to "półt."), "loudSpread" to ("Różnica głośności" to "dB"),
            "puffs" to ("Wydechy" to ""), "deviation" to ("Odchylenie od rytmu" to "%"), "freeRate" to ("Tempo bez rytmu" to "syl/s"),
            "fadeChange" to ("Zmiana tempa bez rytmu" to "%"), "snr" to ("Przewaga nad szumem" to "dB"), "noise" to ("Szum tła" to "dB"),
            "step" to ("Różnica dźwięków" to "półt."), "tapCv" to ("Nierówność tempa" to "%"), "pitchChange" to ("Zmiana wysokości" to "półt."),
            "minutes" to ("Czas" to "min"), "words" to ("Słowa" to ""), "articulation" to ("Tempo artykulacji" to "syl/s"),
            "pausesPerMin" to ("Przerwy na minutę" to ""), "longPauses" to ("Długie przerwy" to ""), "phraseDrop" to ("Spadek na końcu fraz" to "dB"),
            "pitchRange" to ("Melodia" to "półt."), "clarity" to ("Zrozumiałość" to "%"), "fillers" to ("Wtrącenia yyy/eee" to ""),
            "level" to ("Poziom drżenia (0–2)" to ""),
            "syntax" to ("Składnia (AI)" to "/5"), "sense" to ("Sens i spójność (AI)" to "/5"),
            "onTopic" to ("Zgodność z zadaniem (AI)" to "/5"),
            "atMarks" to ("Pauzy przy „/”" to "%"), "groupLen" to ("Słów na oddech" to ""), "breaths" to ("Dobrane oddechy" to ""),
            "ok" to ("Udane" to "%"), "length" to ("Długość zdania (poziom)" to ""), "gain" to ("Zysk z pchaniem" to "dB"),
            "carry" to ("Zysk bez pchania" to "dB"), "soft" to ("Miękkie starty" to "%"), "hard" to ("Twarde starty" to ""),
            "items" to ("Pozycji" to "")
        ) + CheckupScreen.METRICS.associate { it.key to (it.label to it.unit) }

        /** Nazwy ćwiczeń i miar dla serwera wyników (ServerSync). */
        fun catalogJson(): org.json.JSONObject {
            val ex = org.json.JSONObject()
            for ((k, t) in TITLES) ex.put(k, org.json.JSONObject().put("title", t))
            val ms = org.json.JSONObject()
            for ((k, v) in LABELS) ms.put(k, org.json.JSONObject().put("label", v.first).put("unit", v.second))
            return org.json.JSONObject().put("exercises", ex).put("metrics", ms)
        }
    }

    private val hist = SpontaneousHistory.load(App)
    private val tasks = hist.map { it.task }.distinct().sortedBy { TITLES[it] ?: it }
    private val exBox = JComboBox(tasks.map { TITLES[it] ?: it }.toTypedArray()).apply { font = Fonts.plain(16) }
    private val metricBox = JComboBox<String>().apply { font = Fonts.plain(16) }
    private var metricKeys = listOf<String>()
    private val chart = LineChart(emptyList(), "")
    private val info = wrapLabel("", 15, Palette.textSecondary, width = 760)

    init {
        background = Palette.bg
        add(header("Postępy") { win.showHome() }, BorderLayout.NORTH)
        val col = column()
        if (tasks.isEmpty()) {
            col.add(wrapLabel("Nie ma jeszcze wyników. Zrób dowolne ćwiczenie – tutaj pojawią się wykresy.", 18))
        } else {
            col.add(row(JLabel("Ćwiczenie:").apply { font = Fonts.plain(16) }, exBox,
                JLabel("   Miara:").apply { font = Fonts.plain(16) }, metricBox))
            col.add(gap(12))
            chart.preferredSize = Dimension(760, 320); chart.maximumSize = Dimension(Int.MAX_VALUE, 340)
            col.add(chart)
            col.add(gap(10))
            col.add(info)
            val start = initial?.takeIf { it in tasks } ?: hist.last().task
            exBox.selectedIndex = tasks.indexOf(start).coerceAtLeast(0)
            exBox.addActionListener { fillMetrics() }
            metricBox.addActionListener { draw() }
            fillMetrics()
        }
        add(scroll(col), BorderLayout.CENTER)
    }

    private fun fillMetrics() {
        val key = tasks[exBox.selectedIndex]
        val entries = hist.filter { it.task == key }
        metricKeys = entries.flatMap { e -> e.json.keys().asSequence().toList() }
            .filter { it !in setOf("time", "task", "detail") && entries.count { e -> e.value(it) != null } >= 1 }
            .distinct()
            .sortedBy { k -> if (k == "score" || k == CheckupScreen.METRICS.firstOrNull()?.key) "" else LABELS[k]?.first ?: "~$k" }
        metricBox.removeAllItems()
        metricKeys.forEach { metricBox.addItem(LABELS[it]?.first ?: it) }
        draw()
    }

    private fun draw() {
        val key = tasks.getOrNull(exBox.selectedIndex) ?: return
        val m = metricKeys.getOrNull(metricBox.selectedIndex) ?: return
        val unit = LABELS[m]?.second ?: ""
        val entries = hist.filter { it.task == key }.mapNotNull { e -> e.value(m)?.let { e.time to it } }
        val df = SimpleDateFormat("d.MM", Locale("pl", "PL"))
        chart.setData(entries.map { it.second }, unit, entries.map { df.format(Date(it.first)) }.let { if (it.size >= 2) listOf(it.first(), it.last()) else it })
        info.setHtml(if (entries.isEmpty()) "Brak wyników tej miary." else
            "Wyników: ${entries.size}. Ostatni: ${"%.1f".format(entries.last().second)} $unit (${df.format(Date(entries.last().first))}). " +
                "Pierwszy: ${"%.1f".format(entries.first().second)} $unit.", 760)
    }
}
