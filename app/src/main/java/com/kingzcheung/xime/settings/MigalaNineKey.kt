package com.kingzcheung.xime.settings

/** Migala3 nine-key mapping: U is on 8; the space key keeps its original behavior. */
internal object MigalaNineKey {
    const val ID = "cyime_migala3_t9"
    const val NAME = "米旮旯三·九键"
    private fun groups(vararg values: String) = values.flatMapIndexed { i, group ->
        group.split(" ").filter(String::isNotEmpty).map { it to ('1' + i) }
    }.toMap()

    private val initials = groups("", "b c", "d f ch", "g h r", "j k l", "m n", "p q s", "t zh sh", "w x y z")
    private val finals = groups("ong ou ing", "a iang ai", "e ve ue er en", "i ia uang ie", "ang an",
        "o in uo iong ui", "ao uan", "un iu eng u v ei", "ian ua uai iao")

    internal fun hint(key: Char): String = if (key == '1') "ong ou ing" else
        initials.filterValues { it == key }.keys.joinToString(" ")

    internal fun digits(reading: String): String? {
        finals[reading]?.let { return "2$it" }
        val onset = listOf("zh", "ch", "sh").firstOrNull { reading.startsWith(it) } ?: reading.take(1)
        val first = initials[onset] ?: return null
        val last = finals[reading.drop(onset.length)] ?: return null
        return "$first$last"
    }

    data class Entry(val reading: String, val digits: String, val spelling: String)
    val entries = DoublePinyinScheme.SYLLABLES.distinct().sorted().mapNotNull { pinyin ->
        digits(pinyin)?.let { pinyin to it }
    }.mapIndexed { i, (pinyin, digits) ->
        require(i < 26 * 26)
        Entry(pinyin, digits, "" + ('a' + i / 26) + ('a' + i % 26))
    }
    val byPinyin = entries.associateBy(Entry::reading)

    // Exact two-letter internal codes let the existing native left-selection path lock
    // the chosen reading. Bracketed intermediates prevent one xform chaining into another.
    val algebra: List<String> get() = buildList {
        for ((reading, _, spelling) in entries) add("xform/^$reading$/<$spelling>/")
        add("erase/^[a-z]+$/")
        add("xform/^<([a-z]{2})>$/\$1/")
        for ((_, digits, spelling) in entries) {
            add("derive/^$spelling\$/$digits/")
        }
    }
}
