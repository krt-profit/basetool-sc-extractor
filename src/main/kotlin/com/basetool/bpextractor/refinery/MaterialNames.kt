package com.basetool.bpextractor.refinery

/** Repairs transcription noise only when the visible text identifies a known commodity. */
internal object MaterialNames {

    /** Single-word ores from the [Star Citizen commodity catalogue](https://api.star-citizen.wiki/commodities). */
    private val ores = setOf(
        "AGRICIUM", "ALUMINUM", "BORASE", "COPPER", "GOLD", "IRON", "JACLIUM", "LINDINIUM",
        "RICCITE", "SALDYNIUM", "SAVRILIUM", "STILERON", "TIN", "TITANIUM", "TORITE", "TUNGSTEN",
    )

    private val constructionMaterials = listOf("CONSTRUCTION RUBBLE", "CONSTRUCTION SALVAGE")

    /** Keeps bracket style and scrolling fragments, including any missing letters at either edge. */
    fun clean(name: String): String {
        if (name.startsWith('\'') || name.startsWith('’')) {
            val fragment = name.drop(1)
            val known = fragment.indexOf(' ') > 0 && constructionMaterials.any { it.endsWith(fragment) }
            return if (known) fragment else name
        }
        if (name.endsWith(" (ORÉ)") && name.substringBeforeLast(' ') in ores) return name.dropLast(2) + "E)"
        if (!name.endsWith(" (ORE)") && !name.endsWith(" [ORE]")) return name
        val word = name.substringBeforeLast(' ')
        if (word in ores) return name
        val letters = word.filterNot(Char::isWhitespace)
        val ore = if (letters in ores) letters else ores.singleOrNull { hasSingleRepeat(letters, it) } ?: return name
        return ore + name.substring(word.length)
    }

    /** Accepts one extra copy of a letter immediately adjacent or separated by one other letter. */
    private fun hasSingleRepeat(letters: String, ore: String): Boolean {
        if (letters.length != ore.length + 1) return false
        val index = ore.indices.firstOrNull { ore[it] != letters[it] } ?: ore.length
        val extra = letters[index]
        val repeated = (1..2).any { distance ->
            letters.getOrNull(index - distance) == extra || letters.getOrNull(index + distance) == extra
        }
        return repeated && letters.regionMatches(index + 1, ore, index, ore.length - index)
    }
}
