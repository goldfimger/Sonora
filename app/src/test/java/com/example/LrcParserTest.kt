package com.example

import com.example.core.lyrics.LrcParser
import com.example.domain.model.EqPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
  @Test
  fun parse_sortsMultipleTimestampsAndFormatsCorrectly() {
    val raw =
      """
      [ti:Acoustic Test]
      [00:12.50]Second line
      [00:04.25][00:25.000]Repeated hook
      """
        .trimIndent()

    val lines = LrcParser.parse(raw)
    assertEquals(3, lines.size)
    assertEquals(4_250L, lines[0].timestampMs)
    assertEquals("Repeated hook", lines[0].text)
    assertEquals(12_500L, lines[1].timestampMs)
    assertEquals("Second line", lines[1].text)
    assertEquals(25_000L, lines[2].timestampMs)
    assertEquals("00:12", LrcParser.formatTimestamp(12_500L))
  }

  @Test
  fun presets_allHaveFiveBands() {
    EqPreset.entries.forEach { preset ->
      assertTrue(
        "Preset ${preset.name} must define 5 EQ bands",
        preset.bandLevelsMb.size == 5,
      )
    }
  }
}
