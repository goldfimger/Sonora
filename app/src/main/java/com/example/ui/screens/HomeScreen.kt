package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.SectionHeader
import com.example.ui.navigation.Routes

private data class LibraryTile(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val route: String,
  val testTag: String,
  val accent: Boolean = false,
)

@Composable
fun HomeScreen(
  trackCount: Int,
  folderCount: Int,
  playlistCount: Int,
  favoritesCount: Int,
  recentCount: Int,
  mostPlayedCount: Int,
  onNavigate: (String) -> Unit,
  contentPadding: PaddingValues,
) {
  val libraryTiles =
    listOf(
      LibraryTile(
        title = "Songs",
        subtitle = if (trackCount > 0) "$trackCount songs" else "All songs",
        icon = Icons.Outlined.MusicNote,
        route = Routes.SONGS,
        testTag = "home_tile_songs",
        accent = true,
      ),
      LibraryTile("Albums", "By album", Icons.Outlined.Album, Routes.ALBUMS, "home_tile_albums"),
      LibraryTile("Artists", "By artist", Icons.Outlined.Person, Routes.ARTISTS, "home_tile_artists"),
      LibraryTile("Genres", "By genre", Icons.Outlined.Category, Routes.GENRES, "home_tile_genres"),
      LibraryTile(
        title = "Folders",
        subtitle = if (folderCount > 0) "$folderCount audio folders" else "Audio folders",
        icon = Icons.Outlined.Folder,
        route = Routes.FOLDERS,
        testTag = "home_tile_folders",
      ),
      LibraryTile(
        title = "Playlists",
        subtitle = "$playlistCount saved",
        icon = Icons.Outlined.LibraryMusic,
        route = Routes.PLAYLISTS,
        testTag = "home_tile_playlists",
      ),
      LibraryTile(
        title = "Favorites",
        subtitle = "$favoritesCount tracks",
        icon = Icons.Outlined.FavoriteBorder,
        route = Routes.FAVORITES,
        testTag = "home_tile_favorites",
      ),
      LibraryTile(
        title = "Recently Played",
        subtitle = "$recentCount logged",
        icon = Icons.Outlined.History,
        route = Routes.RECENTLY_PLAYED,
        testTag = "home_tile_recent",
      ),
      LibraryTile(
        title = "Most Played",
        subtitle = "$mostPlayedCount ranked",
        icon = Icons.AutoMirrored.Outlined.TrendingUp,
        route = Routes.MOST_PLAYED,
        testTag = "home_tile_most_played",
      ),
    )

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 4.dp,
        bottom = contentPadding.calculateBottomPadding() + 16.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      SectionHeader(
        title = stringResource(R.string.home_categories_title),
        actionLabel = "Search",
        onAction = { onNavigate(Routes.SEARCH) },
      )
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        libraryTiles.chunked(3).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowItems.forEach { tile ->
              LibraryCategoryTileCard(
                tile = tile,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(tile.route) },
              )
            }
          }
        }
      }
    }

    item { SectionHeader(title = stringResource(R.string.home_quick_tools_title)) }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        QuickToolCard(
          title = "YT Music",
          subtitle = "Stream directly",
          icon = Icons.Outlined.OndemandVideo,
          onClick = { onNavigate(Routes.YOUTUBE_MUSIC) },
          modifier = Modifier.weight(1f).testTag("home_tool_yt_music"),
          highlight = true,
        )
        QuickToolCard(
          title = "Queue",
          subtitle = "Up next",
          icon = Icons.AutoMirrored.Outlined.QueueMusic,
          onClick = { onNavigate(Routes.QUEUE) },
          modifier = Modifier.weight(1f).testTag("home_tool_queue"),
        )
      }
    }

    item {
      QuickToolCard(
        title = "Audio Lab",
        subtitle = "Audio advisor",
        icon = Icons.Outlined.AutoAwesome,
        onClick = { onNavigate(Routes.AUDIO_LAB) },
        modifier = Modifier.fillMaxWidth().testTag("home_tool_audio_lab"),
      )
    }
  }
}

@Composable
private fun LibraryCategoryTileCard(
  tile: LibraryTile,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Card(
    onClick = onClick,
    modifier = modifier.height(104.dp).testTag(tile.testTag),
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (tile.accent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerLow
          }
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(
        modifier =
          Modifier.size(34.dp)
            .clip(CircleShape)
            .background(
              if (tile.accent) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = tile.icon,
          contentDescription = null,
          tint =
            if (tile.accent) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
      Column {
        Text(
          text = tile.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = tile.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun QuickToolCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlight: Boolean = false,
) {
  Card(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (highlight) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.surfaceContainer
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(CircleShape)
            .background(
              if (highlight) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (highlight) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
