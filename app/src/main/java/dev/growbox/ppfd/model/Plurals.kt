package dev.growbox.ppfd.model

/** "1 gatunek", "2 gatunki", "5 gatunków", "22 gatunki". */
fun speciesCount(count: Int): String {
    val word = when {
        count == 1 -> "gatunek"
        count % 10 in 2..4 && count % 100 !in 12..14 -> "gatunki"
        else -> "gatunków"
    }
    return "$count $word"
}
