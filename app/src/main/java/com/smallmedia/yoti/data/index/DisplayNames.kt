package com.smallmedia.yoti.data.index

object DisplayNames {
    private val numberPrefix = Regex("^\\d+[_\\-. ]+")
    private val separators = Regex("[_]+")
    private val spaces = Regex("\\s+")

    /** "01_Mama.jpg" -> "Mama", "Nijntje_Verhaaltjes" -> "Nijntje Verhaaltjes". */
    fun pretty(name: String, isFile: Boolean = true): String {
        val base = if (isFile) baseName(name) else name
        val cleaned = base.replace(numberPrefix, "").replace(separators, " ").replace(spaces, " ").trim()
        return cleaned.ifEmpty { base }
    }

    fun baseName(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    fun extension(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot < name.length - 1) name.substring(dot + 1).lowercase() else ""
    }
}
