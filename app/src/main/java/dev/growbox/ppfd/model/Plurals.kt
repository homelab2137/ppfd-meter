package dev.growbox.ppfd.model

private fun plural(count: Int, one: String, few: String, many: String): String {
    val word = when {
        count == 1 -> one
        count % 10 in 2..4 && count % 100 !in 12..14 -> few
        else -> many
    }
    return "$count $word"
}

/** "1 gatunek", "2 gatunki", "5 gatunków", "22 gatunki". */
fun speciesCount(count: Int): String = plural(count, "gatunek", "gatunki", "gatunków")

/** "1 sztuka", "2 sztuki", "5 sztuk", "22 sztuki". */
fun piecesCount(count: Int): String = plural(count, "sztuka", "sztuki", "sztuk")
