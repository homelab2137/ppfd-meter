package dev.growbox.ppfd

// The Google Play flavor has no staged guide: Play policy forbids it. Keep it that way;
// the checkStoreContent Gradle task fails the build if such content reaches the APK.

val GUIDE_STAGES: List<GrowthStage> = emptyList()

internal val GUIDE_PLANTS: List<Plant> = emptyList()

/** No stage exists, so this never matches one. */
internal const val DEFAULT_STAGE_ID = ""
internal const val GUIDE_CATEGORY_LABEL = ""
internal const val GUIDE_METER_TITLE = ""
internal const val STAGE_NOTE_TITLE = ""
internal const val SEARCH_HINT = "Szukaj rośliny lub nazwy łacińskiej..."
internal const val DARK_THEME_LAMPS = "przy lampach do doświetlania"
