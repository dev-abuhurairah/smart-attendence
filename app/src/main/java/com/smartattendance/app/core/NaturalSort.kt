package com.smartattendance.app.core

/**
 * Normalizes a program name by trimming, collapsing internal whitespace, and lowercasing.
 */
private val MULTI_SPACE_REGEX = Regex("\\s+")

fun normalizeProgramName(name: String): String =
    name.trim().replace(MULTI_SPACE_REGEX, " ").lowercase()

/**
 * Normalizes a roll number for case-insensitive uniqueness checks while preserving display text.
 */
fun normalizeRollNumber(roll: String): String =
    roll.trim().lowercase()

/**
 * Zero-allocation natural alphanumeric comparator so "2" < "10" and "CS-02" < "CS-10".
 */
object NaturalRollComparator : Comparator<String> {

    override fun compare(a: String, b: String): Int {
        var ia = 0
        var endA = a.length
        while (ia < endA && a[ia].isWhitespace()) ia++
        while (endA > ia && a[endA - 1].isWhitespace()) endA--

        var ib = 0
        var endB = b.length
        while (ib < endB && b[ib].isWhitespace()) ib++
        while (endB > ib && b[endB - 1].isWhitespace()) endB--

        while (ia < endA && ib < endB) {
            val isDigitA = isAsciiDigit(a[ia])
            val isDigitB = isAsciiDigit(b[ib])

            var nextIa = ia + 1
            while (nextIa < endA && isAsciiDigit(a[nextIa]) == isDigitA) nextIa++

            var nextIb = ib + 1
            while (nextIb < endB && isAsciiDigit(b[nextIb]) == isDigitB) nextIb++

            val cmp = if (isDigitA && isDigitB) {
                compareDigitChunks(a, ia, nextIa, b, ib, nextIb)
            } else {
                compareTextChunksIgnoreCase(a, ia, nextIa, b, ib, nextIb)
            }
            if (cmp != 0) return cmp

            ia = nextIa
            ib = nextIb
        }

        if (ia < endA) return 1
        if (ib < endB) return -1
        return a.compareTo(b, ignoreCase = true)
    }

    private fun isAsciiDigit(c: Char): Boolean = c in '0'..'9'

    private fun compareDigitChunks(
        a: String, startA: Int, endA: Int,
        b: String, startB: Int, endB: Int
    ): Int {
        var nzA = startA
        while (nzA < endA && a[nzA] == '0') nzA++
        var nzB = startB
        while (nzB < endB && b[nzB] == '0') nzB++

        val sigLenA = endA - nzA
        val sigLenB = endB - nzB
        if (sigLenA != sigLenB) return sigLenA.compareTo(sigLenB)

        for (k in 0 until sigLenA) {
            val diff = a[nzA + k].code - b[nzB + k].code
            if (diff != 0) return diff
        }
        return (endA - startA).compareTo(endB - startB)
    }

    private fun compareTextChunksIgnoreCase(
        a: String, startA: Int, endA: Int,
        b: String, startB: Int, endB: Int
    ): Int {
        val lenA = endA - startA
        val lenB = endB - startB
        val minLen = minOf(lenA, lenB)
        for (k in 0 until minLen) {
            val ca = a[startA + k]
            val cb = b[startB + k]
            if (ca != cb) {
                val ua = ca.uppercaseChar()
                val ub = cb.uppercaseChar()
                if (ua != ub) {
                    val la = ua.lowercaseChar()
                    val lb = ub.lowercaseChar()
                    if (la != lb) return la.code - lb.code
                }
            }
        }
        return lenA.compareTo(lenB)
    }
}
