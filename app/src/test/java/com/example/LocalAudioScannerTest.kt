package com.example

import com.example.core.storage.LocalAudioScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAudioScannerTest {

  @Test
  fun isAudioFile_filtersOnlySupportedAudioExtensions() {
    assertTrue(LocalAudioScanner.isAudioFile("track.mp3"))
    assertTrue(LocalAudioScanner.isAudioFile("lossless.FLAC"))
    assertTrue(LocalAudioScanner.isAudioFile("voice.opus"))
    assertTrue(LocalAudioScanner.isAudioFile("album.m4a"))
    assertFalse(LocalAudioScanner.isAudioFile("cover.jpg"))
    assertFalse(LocalAudioScanner.isAudioFile("song.lrc"))
    assertFalse(LocalAudioScanner.isAudioFile("readme.txt"))
  }

  @Test
  fun parseTitleAndBaseName_handleExtensionsAndUnderscores() {
    assertEquals("my song", LocalAudioScanner.parseTitleFromFileName("my_song.mp3"))
    assertEquals("01. Intro", LocalAudioScanner.baseNameOf("01. Intro.flac"))
    assertEquals("flac", LocalAudioScanner.extensionOf("01. Intro.FLAC"))
    assertEquals("", LocalAudioScanner.extensionOf("noext"))
  }

  @Test
  fun shouldSkipDirectory_skipsAndroidAtRootAndHiddenDirs() {
    assertTrue(LocalAudioScanner.shouldSkipDirectory("Android", isAtStorageRoot = true))
    assertTrue(LocalAudioScanner.shouldSkipDirectory("android", isAtStorageRoot = true))
    assertTrue(LocalAudioScanner.shouldSkipDirectory(".thumbnails", isAtStorageRoot = false))
    assertFalse(LocalAudioScanner.shouldSkipDirectory("Music", isAtStorageRoot = true))
    assertFalse(LocalAudioScanner.shouldSkipDirectory("Android", isAtStorageRoot = false))
  }
}
