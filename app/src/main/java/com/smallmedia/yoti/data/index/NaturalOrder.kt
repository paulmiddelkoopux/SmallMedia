package com.smallmedia.yoti.data.index

/**
 * Case-insensitive natural order: "2_koe" before "10_paard", "Track9" before "track10".
 * Ties fall back to the plain string so the order is always total and stable.
 */
object NaturalOrder : Comparator<String> {
    private val chunk = Regex("\\d+|\\D+")

    override fun compare(a: String, b: String): Int {
        val ca = chunk.findAll(a).map { it.value }.toList()
        val cb = chunk.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(ca.size, cb.size)) {
            val x = ca[i]
            val y = cb[i]
            val result = if (x[0].isDigit() && y[0].isDigit()) compareNumbers(x, y) else x.compareTo(y, ignoreCase = true)
            if (result != 0) return result
        }
        if (ca.size != cb.size) return ca.size - cb.size
        return a.compareTo(b)
    }

    private fun compareNumbers(x: String, y: String): Int {
        val tx = x.trimStart('0')
        val ty = y.trimStart('0')
        if (tx.length != ty.length) return tx.length - ty.length
        val byValue = tx.compareTo(ty)
        // "01" vs "1": equal value, shorter (fewer leading zeros) first.
        return if (byValue != 0) byValue else x.length - y.length
    }
}
