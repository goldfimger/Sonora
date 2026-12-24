package com.example.core.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.domain.model.AudioFolder
import com.example.domain.model.AudioTrack
import java.util.Locale

data class SafScanResult(
  val folders: List<AudioFolder>,
  val tracks: List<AudioTrack>,
  val skippedUris: List<String>,
)

object SafAudioScanner {
  private const val MAX_DEPTH = 6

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
      "webm",
    )

  private val PROJECTION =
    arrayOf(
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_SIZE,
    )

  fun isAudioFile(displayName: String, mimeType: String?): Boolean {
    if (!mimeType.isNullOrBlank() && mimeType.startsWith("audio/", ignoreCase = true)) {
      return true
    }
    val ext = extensionOf(displayName)
    return ext in AUDIO_EXTENSIONS
  }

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

  fun friendlyFolderName(treeUri: Uri): String {
    val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
    val segment = docId.substringAfter(':', docId).trimEnd('/').substringAfterLast('/')
    return segment.ifBlank { "Music" }
  }

  /**
   * Scans granted SAF document trees using direct DocumentsContract queries (much faster than
   * DocumentFile.listFiles on Android 15 / low-RAM devices) and returns ONLY folders that contain
   * at least one audio file. Matches same-folder `.lrc` lyric files in the same cursor pass.
   */
  fun scanTrees(context: Context, treeUriStrings: Collection<String>): SafScanResult {
    val resolver = context.contentResolver
    val foldersById = LinkedHashMap<String, MutableList<AudioTrack>>()
    val folderMetaById = LinkedHashMap<String, Triple<String, String, String>>() // name, path, treeUri
    val skippedUris = mutableListOf<String>()

    for (rawUri in treeUriStrings) {
      val treeUri = runCatching { Uri.parse(rawUri) }.getOrNull()
      if (treeUri == null) {
        skippedUris.add(rawUri)
        continue
      }

      val rootDocId =
        runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
      if (rootDocId.isNullOrBlank()) {
        skippedUris.add(rawUri)
        continue
      }

      val rootName = friendlyFolderName(treeUri)
      val visitedDocs = HashSet<String>()

      val ok =
        scanDirectoryRecursive(
          resolver = resolver,
          treeUri = treeUri,
          rawTreeUri = rawUri,
          parentDocId = rootDocId,
          folderName = rootName,
          relativePath = rootName,
          depth = 0,
          visitedDocs = visitedDocs,
          foldersById = foldersById,
          folderMetaById = folderMetaById,
        )

      if (!ok) {
        skippedUris.add(rawUri)
      }
    }

    val folders =
      foldersById
        .filter { it.value.isNotEmpty() }
        .map { (folderId, trackList) ->
          val (name, path, treeUri) = folderMetaById[folderId] ?: Triple("Music", "Music", "")
          AudioFolder(
            id = folderId,
            name = name,
            relativePath = path,
            treeUri = treeUri,
            tracks = trackList.sortedBy { it.title.lowercase(Locale.ROOT) },
          )
        }
        .sortedBy { it.name.lowercase(Locale.ROOT) }

    val allTracks = folders.flatMap { it.tracks }
    return SafScanResult(folders = folders, tracks = allTracks, skippedUris = skippedUris)
  }

  private fun scanDirectoryRecursive(
    resolver: ContentResolver,
    treeUri: Uri,
    rawTreeUri: String,
    parentDocId: String,
    folderName: String,
    relativePath: String,
    depth: Int,
    visitedDocs: MutableSet<String>,
    foldersById: MutableMap<String, MutableList<AudioTrack>>,
    folderMetaById: MutableMap<String, Triple<String, String, String>>,
  ): Boolean {
    if (depth > MAX_DEPTH || !visitedDocs.add(parentDocId)) return true

    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val subDirs = mutableListOf<Pair<String, String>>()
    val pendingAudio = mutableListOf<PendingAudioDoc>()
    val lrcByBaseName = HashMap<String, String>()

    val cursor =
      try {
        resolver.query(childrenUri, PROJECTION, null, null, null)
      } catch (_: SecurityException) {
        return false
      } catch (_: Exception) {
        return false
      } ?: return false

    cursor.use { c ->
      val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
      val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
      val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
      val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

      while (c.moveToNext()) {
        if (idIdx < 0 || nameIdx < 0) continue
        val docId = c.getString(idIdx) ?: continue
        val name = c.getString(nameIdx) ?: continue
        val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
        val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L

        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
          if (!name.startsWith(".")) {
            subDirs.add(docId to name)
          }
          continue
        }

        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
        val ext = extensionOf(name)

        if (ext == "lrc") {
          lrcByBaseName[baseNameOf(name).lowercase(Locale.ROOT)] = docUri
        } else if (isAudioFile(name, mime)) {
          pendingAudio.add(
            PendingAudioDoc(
              docId = docId,
              displayName = name,
              extension = ext.uppercase(Locale.ROOT).ifBlank { "AUDIO" },
              mimeType = mime ?: "audio/*",
              sizeBytes = size,
              contentUri = docUri,
            )
          )
        }
      }
    }

    if (pendingAudio.isNotEmpty()) {
      val folderId = "$rawTreeUri|$parentDocId"
      val list = foldersById.getOrPut(folderId) { mutableListOf() }
      folderMetaById[folderId] = Triple(folderName, relativePath, rawTreeUri)

      for (item in pendingAudio) {
        val baseLower = baseNameOf(item.displayName).lowercase(Locale.ROOT)
        list.add(
          AudioTrack(
            id = "$rawTreeUri|${item.docId}",
            title = parseTitleFromFileName(item.displayName),
            artist = folderName,
            album = folderName,
            durationMs = 0L,
            sizeBytes = item.sizeBytes,
            folderId = folderId,
            folderName = folderName,
            extension = item.extension,
            mimeType = item.mimeType,
            contentUri = item.contentUri,
            lrcUri = lrcByBaseName[baseLower],
          )
        )
      }
    }

    for ((subDocId, subName) in subDirs) {
      scanDirectoryRecursive(
        resolver = resolver,
        treeUri = treeUri,
        rawTreeUri = rawTreeUri,
        parentDocId = subDocId,
        folderName = subName,
        relativePath = "$relativePath/$subName",
        depth = depth + 1,
        visitedDocs = visitedDocs,
        foldersById = foldersById,
        folderMetaById = folderMetaById,
      )
    }

    return true
  }

  private data class PendingAudioDoc(
    val docId: String,
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val sizeBytes: Long,
    val contentUri: String,
  )
}
