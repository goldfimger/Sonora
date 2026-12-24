package com.example.core.storage

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import com.example.domain.model.AudioFolder
import com.example.domain.model.AudioTrack
import java.io.File
import java.util.Locale

data class LocalScanResult(
  val folders: List<AudioFolder>,
  val tracks: List<AudioTrack>,
)

object LocalAudioScanner {
  private const val MAX_DEPTH = 7

  private val AUDIO_EXTENSIONS =
    setOf(
      "mp3",
      "m4a",
      "aac",
      "flac",
      "wav",
      "ogg",
      "opus",
      "alac",
      "aiff",
      "aif",
      "wma",
      "ape",
      "mid",
      "midi",
    )

  fun shouldSkipDirectory(name: String, isAtStorageRoot: Boolean): Boolean {
    if (name.startsWith(".")) return true
    if (isAtStorageRoot && name.equals("Android", ignoreCase = true)) return true
    return false
  }

  fun isAudioFile(fileName: String): Boolean = extensionOf(fileName) in AUDIO_EXTENSIONS

  fun extensionOf(fileName: String): String {
    val dot = fileName.lastIndexOf('.')
    if (dot <= 0 || dot == fileName.lastIndex) return ""
    return fileName.substring(dot + 1).lowercase(Locale.ROOT)
  }

  fun baseNameOf(fileName: String): String {
    val dot = fileName.lastIndexOf('.')
    return if (dot > 0) fileName.substring(0, dot) else fileName
  }

  fun parseTitleFromFileName(fileName: String): String =
    baseNameOf(fileName).replace('_', ' ').trim().ifBlank { fileName }

  fun discoverStorageRoots(context: Context): List<File> {
    val roots = LinkedHashMap<String, File>()

    fun addRoot(dir: File?) {
      if (dir != null && dir.exists() && dir.isDirectory && dir.canRead()) {
        val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        roots.putIfAbsent(canonical, dir)
      }
    }

    addRoot(Environment.getExternalStorageDirectory())

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val sm = context.getSystemService(StorageManager::class.java)
      sm?.storageVolumes?.forEach { volume ->
        addRoot(volume.directory)
      }
    } else {
      // Derive mounted external volume roots (e.g., SD card) from app external files dirs.
      context.getExternalFilesDirs(null).forEach { appDir ->
        val path = appDir?.absolutePath ?: return@forEach
        val idx = path.indexOf("/Android/data")
        if (idx > 0) {
          addRoot(File(path.substring(0, idx)))
        }
      }
    }

    return roots.values.toList()
  }

  /**
   * Scans internal storage and mounted SD cards using direct filesystem access (requires All Files
   * Access on Android 11+) and returns ONLY folders that contain at least one audio file. Matches
   * same-folder `.lrc` files during the same directory pass.
   */
  fun scanAllStorage(context: Context): LocalScanResult {
    val roots = discoverStorageRoots(context)
    val visitedCanonicalDirs = HashSet<String>()
    val folders = mutableListOf<AudioFolder>()

    for (root in roots) {
      val rootCanonical = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
      val rootLabel =
        if (rootCanonical == runCatching { Environment.getExternalStorageDirectory().canonicalPath }.getOrNull()) {
          "Internal"
        } else {
          root.name.ifBlank { "SD Card" }
        }

      scanDirRecursive(
        dir = root,
        rootPath = root.absolutePath,
        rootLabel = rootLabel,
        depth = 0,
        visited = visitedCanonicalDirs,
        outFolders = folders,
      )
    }

    val sortedFolders = folders.sortedBy { it.name.lowercase(Locale.ROOT) }
    val allTracks = sortedFolders.flatMap { it.tracks }
    return LocalScanResult(folders = sortedFolders, tracks = allTracks)
  }

  private fun scanDirRecursive(
    dir: File,
    rootPath: String,
    rootLabel: String,
    depth: Int,
    visited: MutableSet<String>,
    outFolders: MutableList<AudioFolder>,
  ) {
    if (depth > MAX_DEPTH) return
    val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: return
    if (!visited.add(canonical)) return

    val entries = try {
      dir.listFiles()
    } catch (_: SecurityException) {
      null
    } ?: return

    val audioFiles = mutableListOf<File>()
    val lrcByBaseName = HashMap<String, File>()
    val subDirs = mutableListOf<File>()

    val isRoot = depth == 0
    for (entry in entries) {
      val name = entry.name
      if (name.startsWith(".")) continue

      if (entry.isDirectory) {
        if (shouldSkipDirectory(name, isAtStorageRoot = isRoot)) {
          continue
        }
        subDirs.add(entry)
      } else if (entry.isFile && entry.length() > 0L) {
        val ext = extensionOf(name)
        if (ext == "lrc") {
          lrcByBaseName[baseNameOf(name).lowercase(Locale.ROOT)] = entry
        } else if (ext in AUDIO_EXTENSIONS) {
          audioFiles.add(entry)
        }
      }
    }

    if (audioFiles.isNotEmpty()) {
      val folderName = if (dir.absolutePath == rootPath) rootLabel else dir.name
      val rel =
        dir.absolutePath
          .removePrefix(rootPath)
          .trimStart('/')
          .let { if (it.isBlank()) rootLabel else "$rootLabel/$it" }
      val folderId = canonical

      val tracks =
        audioFiles
          .map { file ->
            val baseLower = baseNameOf(file.name).lowercase(Locale.ROOT)
            val lrcFile = lrcByBaseName[baseLower]
            AudioTrack(
              id = file.absolutePath,
              title = parseTitleFromFileName(file.name),
              artist = folderName,
              album = folderName,
              durationMs = 0L,
              sizeBytes = file.length(),
              folderId = folderId,
              folderName = folderName,
              extension = extensionOf(file.name).uppercase(Locale.ROOT).ifBlank { "AUDIO" },
              mimeType = "audio/*",
              contentUri = Uri.fromFile(file).toString(),
              lrcUri = lrcFile?.let { Uri.fromFile(it).toString() },
            )
          }
          .sortedBy { it.title.lowercase(Locale.ROOT) }

      outFolders.add(
        AudioFolder(
          id = folderId,
          name = folderName,
          relativePath = rel,
          treeUri = "",
          tracks = tracks,
        )
      )
    }

    for (subDir in subDirs) {
      scanDirRecursive(
        dir = subDir,
        rootPath = rootPath,
        rootLabel = rootLabel,
        depth = depth + 1,
        visited = visited,
        outFolders = outFolders,
      )
    }
  }
}
