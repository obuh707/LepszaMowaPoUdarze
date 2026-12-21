package pl.treningwymowy.app

import android.content.Context

/**
 * Definicja tempa w mowie spontanicznej: co mierzymy (z przerwami / bez przerw), w jakiej jednostce
 * (sylaby na sekundę / słowa na minutę) i jaki zakres uznajemy za dobre tempo. Wspólne dla telefonu i Windows.
 */
object RateDefinition {
    enum class Measure(val label: String) {
        WITH_PAUSES("z przerwami (tempo mowy)"),
        NO_PAUSES("bez przerw (tempo artykulacji)")
    }

    enum class Unit(val label: String, val short: String) {
        SYL("sylaby na sekundę", "syl/s"),
        WPM("słowa na minutę", "słów/min")
    }

    data class Def(val measure: Measure, val unit: Unit, val min: Double, val max: Double) {
        fun fmt(v: Double) = if (unit == Unit.WPM) "%.0f".format(v) else "%.1f".format(v)
        /** Np. „2,5–5,0 syl/s z przerwami”. */
        fun label() = "${fmt(min)}–${fmt(max)} ${unit.short} ${if (measure == Measure.WITH_PAUSES) "z przerwami" else "bez przerw"}"
    }

    /** Typowy zakres dla danej miary i jednostki (wartości domyślne). */
    fun defaults(m: Measure, u: Unit): Def = when (m) {
        Measure.WITH_PAUSES -> if (u == Unit.SYL) Def(m, u, 2.5, 5.0) else Def(m, u, 70.0, 140.0)
        Measure.NO_PAUSES -> if (u == Unit.SYL) Def(m, u, 4.0, 6.5) else Def(m, u, 110.0, 180.0)
    }

    val DEFAULT = defaults(Measure.WITH_PAUSES, Unit.SYL)

    @Volatile var current: Def = DEFAULT
        private set

    private const val PREFS = "rate_definition"

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, 0)
        current = runCatching {
            val m = Measure.valueOf(p.getString("measure", DEFAULT.measure.name) ?: DEFAULT.measure.name)
            val u = Unit.valueOf(p.getString("unit", DEFAULT.unit.name) ?: DEFAULT.unit.name)
            val d = defaults(m, u)
            val min = p.getFloat("min", d.min.toFloat()).toDouble()
            val max = p.getFloat("max", d.max.toFloat()).toDouble()
            if (min > 0 && max > min) Def(m, u, min, max) else d
        }.getOrDefault(DEFAULT)
    }

    fun save(ctx: Context, d: Def) {
        require(d.min > 0 && d.max > d.min) { "Górna granica musi być większa od dolnej." }
        ctx.getSharedPreferences(PREFS, 0).edit()
            .putString("measure", d.measure.name).putString("unit", d.unit.name)
            .putFloat("min", d.min.toFloat()).putFloat("max", d.max.toFloat()).apply()
        current = d
    }

    /** Tempo wypowiedzi według definicji (null – za krótka wypowiedź). */
    fun value(m: SpeechMetrics.Result, d: Def = current): Double? {
        if (m.durationSec <= 0 || m.wordCount == 0) return null
        val speakSec = if (m.articulationRate > 0) m.syllables / m.articulationRate else m.durationSec
        return when (d.unit) {
            Unit.SYL -> if (d.measure == Measure.WITH_PAUSES) m.speechRate else m.articulationRate
            Unit.WPM -> m.wordCount * 60.0 / (if (d.measure == Measure.WITH_PAUSES) m.durationSec else speakSec.coerceAtLeast(0.5))
        }
    }

    /** Parsowanie liczby z przecinkiem albo kropką. */
    fun parse(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()
}
