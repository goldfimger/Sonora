package com.example

import com.example.core.lyrics.LrcAutoLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LrcAutoLoaderTest {
  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun loadForAudioPath_findsSameFolderMatchingLrcCaseInsensitive() {
    val folder = tempFolder.newFolder("Music")
    val audioFile = File(folder, "My_Favorite_Song.flac").apply { writeText("") }
    File(folder, "my_favorite_song.LRC").apply {
      writeText("[00:05.00]First synced line\n[00:10.50]Second line")
    }

    val loaded = LrcAutoLoader.loadForAudioPath(audioFile.absolutePath)
    assertNotNull(loaded)
    assertEquals("my_favorite_song.LRC", loaded?.fileName)
    assertEquals(2, loaded?.lines?.size)
    assertEquals("First synced line", loaded?.lines?.get(0)?.text)
  }

  @Test
  fun loadForAudioPath_returnsNullWhenNoMatchingLrcExists() {
    val folder = tempFolder.newFolder("NoLyrics")
    val audioFile = File(folder, "TrackA.mp3").apply { writeText("") }
    File(folder, "TrackB.lrc").apply { writeText("[00:01.00]Different song") }

    assertNull(LrcAutoLoader.loadForAudioPath(audioFile.absolutePath))
  }
}
