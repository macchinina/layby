package app.layby.core

/**
 * 6.0: reading the answers of an ELM327 OBD-II adapter (the standard "mode 01" readings every car since 2001 in
 * Europe, 1996 in the US, has to give). Only reading: Layby never sends a command that changes or clears anything.
 * Pure logic, written for Layby (MIT).
 */
object ObdParse {
    /** What Layby asks, in turn: engine revs, coolant, throttle, engine load, fuel level, outside air. */
    val PIDS = listOf("0C", "05", "11", "04", "2F", "46")

    /** Set up once after connecting: reset, no echo, no line feeds, no spaces, no headers, protocol found by itself. */
    val INIT = listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")

    /** Only these may be sent: AT set-up, the battery voltage, and "01xx" readings. Nothing that writes or clears. */
    fun allowed(cmd: String): Boolean {
        val c = cmd.trim().uppercase()
        return c in INIT || c == "ATRV" || Regex("^01[0-9A-F]{2}$").matches(c)
    }

    /** One reading, in the units the screens show. */
    data class Value(val pid: String, val v: Double)

    /**
     * The answer to "01<pid>": the data bytes after "41 <pid>", whatever spacing, echo or "SEARCHING..." comes
     * with it; null when the car doesn't give that reading (NO DATA, ?, errors) or the answer is cut.
     */
    fun bytes(pid: String, raw: String): IntArray? {
        val s = raw.uppercase().replace(Regex("[^0-9A-F]"), "")
        val key = "41" + pid.uppercase()
        val i = s.indexOf(key)
        if (i < 0) return null
        val hex = s.substring(i + key.length)
        val n = need(pid)
        if (hex.length < n * 2) return null
        return IntArray(n) { hex.substring(it * 2, it * 2 + 2).toInt(16) }
    }

    private fun need(pid: String) = when (pid.uppercase()) { "0C" -> 2; else -> 1 }

    fun value(pid: String, raw: String): Value? {
        val b = bytes(pid, raw) ?: return null
        val v = when (pid.uppercase()) {
            "0C" -> (b[0] * 256 + b[1]) / 4.0          // rpm
            "05", "46", "0F" -> b[0] - 40.0            // °C
            "11", "04", "2F" -> b[0] * 100.0 / 255.0   // %
            else -> return null
        }
        return Value(pid.uppercase(), v)
    }

    /** "12.6V" (ATRV) -> 12.6; null when not a voltage. */
    fun volts(raw: String): Double? = Regex("(\\d{1,2}(?:\\.\\d)?)\\s*V", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.toDoubleOrNull()
        ?.takeIf { it in 5.0..20.0 }

    /** The car doesn't give this reading: stop asking after a few tries, so the others come faster. */
    fun unsupported(raw: String): Boolean {
        val s = raw.uppercase()
        return "NO DATA" in s || s.trim().trimEnd('>').trim() == "?" || "UNABLE TO CONNECT" in s || "CAN ERROR" in s
    }
}
