package app.layby.core

/**
 * 6.0: a Premium code as people paste it. Codes are LAYBY-XXXX-XXXX-XXXX; an email translator can turn "LAYBY"
 * into another word ("PAGO A PLAZOS-C332-…") or drop it, so the last three blocks are what counts (tested).
 */
object PremiumCode {
    private val TAIL = Regex("([0-9A-Z]{4})[\\s-]*([0-9A-Z]{4})[\\s-]*([0-9A-Z]{4})$")

    fun normalize(input: String): String {
        val s = input.trim().uppercase().trimEnd('.', ',', ';', ')', ']')
        val m = TAIL.find(s) ?: return s
        val (a, b, c) = m.destructured
        return "LAYBY-$a-$b-$c"
    }
}
