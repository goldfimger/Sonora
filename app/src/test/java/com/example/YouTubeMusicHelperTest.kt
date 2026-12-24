package com.example

import com.example.data.youtube.YouTubeMusicHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YouTubeMusicHelperTest {
  @Test
  fun extractYouTubeUrl_convertsShortLinkAndSharedText() {
    val shared = "Listen to this track: https://youtu.be/dQw4w9WgXcQ!"
    assertEquals(
      "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
      YouTubeMusicHelper.extractYouTubeUrl(shared),
    )
  }

  @Test
  fun normalizeToMusicUrl_handlesPlaylistAndRejectsNonYouTube() {
    assertEquals(
      "https://music.youtube.com/playlist?list=PL12345",
      YouTubeMusicHelper.normalizeToMusicUrl("https://www.youtube.com/playlist?list=PL12345"),
    )
    assertEquals("PLAYLIST", YouTubeMusicHelper.detectItemType("https://music.youtube.com/playlist?list=PL12345"))
    assertNull(YouTubeMusicHelper.normalizeToMusicUrl("https://example.com/not-youtube"))
  }
}
