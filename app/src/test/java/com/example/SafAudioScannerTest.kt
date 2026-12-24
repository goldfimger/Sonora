package com.example

import com.example.core.storage.SafAudioScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafAudioScannerTest {

  @Test
  fun isAudioFile_detectsMimeAndExtensionFallback() {
    assertTrue(SafAudioScanner.isAudioFile("track.unknown", "audio/mpeg"))
    assertTrue(SafAudioScanner.isAudioFile("song.flac", "application/octet-stream"))
    assertTrue(SafAudioScanner.isAudioFile("voice.OPUS", null))
    assertTrue(SafAudioScanner.isAudioFile("classic.m4a", ""))
    assertFalse(SafAudioScanner.isAudioFile("cover.jpg", "image/jpeg"))
    assertFalse(SafAudioScanner.isAudioFile("lyrics.lrc", "text/plain"))
    assertFalse(SafAudioScanner.isAudioFile("notes.txt", null))
  }

  @Test
  fun parseTitleAndBaseName_cleanlyHandleExtensionsAndUnderscores() {
    assertEquals("my song", SafAudioScanner.parseTitleFromFileName("my_song.mp3"))
    assertEquals("01. Intro", SafAudioScanner.baseNameOf("01. Intro.flac"))
    assertEquals("flac", SafAudioScanner.extensionOf("01. Intro.FLAC"))
    assertEquals("", SafAudioScanner.extensionOf("noext"))
  }
}
