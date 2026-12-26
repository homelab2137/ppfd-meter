package dev.growbox.ppfd

import org.junit.Assume.assumeTrue

/** False in the store flavor, which has house plants only. */
val hasStagedGuide: Boolean get() = GUIDE_STAGES.isNotEmpty()

/** Skips the rest of a test in a flavor without the staged guide. HomeGuideTest pins that home has it. */
fun assumeStagedGuide() = assumeTrue("home flavor only", hasStagedGuide)
