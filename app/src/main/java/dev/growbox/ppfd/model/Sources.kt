package dev.growbox.ppfd.model

/** How a figure relates to its source. */
enum class SourceType {
    /** The source states this number. */
    DIRECT,

    /** An estimate worked out from the source, for example from foot-candles or a light class. */
    CONVERTED,

    /** No source found. */
    NONE,
}

data class Figure(val value: Int, val type: SourceType, val url: String?) {
    init {
        require((type == SourceType.NONE) == (url == null)) { "A figure needs a URL or a no-source mark" }
    }

    companion object {
        fun direct(value: Int, url: String) = Figure(value, SourceType.DIRECT, url)
        fun converted(value: Int, url: String) = Figure(value, SourceType.CONVERTED, url)
        fun unsourced(value: Int) = Figure(value, SourceType.NONE, null)
    }
}

/** PPFD band and hours of light per day. [note] is a caveat shown beside the range. */
data class LightNeeds(val min: Figure, val max: Figure, val hours: Figure, val note: String? = null)

enum class ToxicityLevel { TOXIC, NOT_TOXIC, UNKNOWN }

data class Toxicity(
    val cats: ToxicityLevel,
    val dogs: ToxicityLevel,
    val sourceUrl: String? = null,
    val note: String? = null,
)
