package com.diaadia.app.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class EmojiTest {
    @Test fun preservesComplexEmojiGraphemesWithoutTruncation() {
        assertEquals("🏃‍♀️", singleEmoji("", "🏃‍♀️"))
        assertEquals("🏃🏽‍♀️", singleEmoji("", "🏃🏽‍♀️"))
        assertEquals("👨‍👩‍👧‍👦", singleEmoji("", "👨‍👩‍👧‍👦"))
        assertEquals("🇪🇸", singleEmoji("", "🇪🇸"))
        assertEquals("❤️‍🔥", singleEmoji("", "❤️‍🔥"))
        assertEquals("1️⃣", singleEmoji("", "1️⃣"))
    }

    @Test fun typingNewEmojiReplacesPreviousWithoutBackspace() {
        assertEquals("🏃‍♀️", singleEmoji("✅", "✅🏃‍♀️"))
        assertEquals("💧", singleEmoji("🏃‍♀️", "💧🏃‍♀️"))
        assertEquals("", singleEmoji("💧", ""))
        assertEquals("", singleEmoji("💧", "   "))
    }

    @Test fun splitsMultipleEmojisIntoDistinctClusters() {
        assertEquals(listOf("💧", "🏃‍♀️", "🇪🇸", "❤️‍🔥"), graphemeClusters("💧🏃‍♀️🇪🇸❤️‍🔥"))
    }
}
