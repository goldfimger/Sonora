package com.example

import com.example.ui.SLEEP_TIMER_MAX_MINUTES
import com.example.ui.SLEEP_TIMER_MIN_MINUTES
import com.example.ui.components.formatCountdown
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerFormattingTest {

  @Test
  fun sleepTimerBounds_areFifteenMinutesToTwoHours() {
    assertEquals(15, SLEEP_TIMER_MIN_MINUTES)
    assertEquals(120, SLEEP_TIMER_MAX_MINUTES)
  }

  @Test
  fun formatCountdown_formatsMinutesAndHoursCorrectly() {
    assertEquals("00:00", formatCountdown(-5L))
    assertEquals("00:00", formatCountdown(0L))
    assertEquals("15:00", formatCountdown(900L))
    assertEquals("59:59", formatCountdown(3599L))
    assertEquals("1:00:00", formatCountdown(3600L))
    assertEquals("2:00:00", formatCountdown(7200L))
  }
}
