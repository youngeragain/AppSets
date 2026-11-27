package xcj.app.appsets.ui.compose.media.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xcj.app.appsets.im.model.CommonURIJson
import xcj.app.appsets.ui.compose.LocalUseCaseOfMediaRemoteExo
import xcj.app.appsets.ui.compose.LocalUseCaseOfNowSpaceContent
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.ShowNavBar
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.appsets.ui.model.state.NowSpaceContent
import xcj.app.appsets.usecase.MediaRemoteExoUseCase
import xcj.app.starter.android.util.UriProvider

private data class LocalAudioTrack(
    val id: Long,
    val uri: Uri,
    val albumArtUri: Uri?,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
)

@Composable
fun MusicLibraryPage(
    onOpenAudioPlayer: () -> Unit,
) {
    ShowNavBar()
    val context = LocalContext.current
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    val nowSpaceContentUseCase = LocalUseCaseOfNowSpaceContent.current
    val audioPlayerState by mediaRemoteExoUseCase.audioPlayerState
    val colorScheme = MaterialTheme.colorScheme

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    var reloadToken by remember { mutableIntStateOf(0) }
    var tracks by remember { mutableStateOf<List<LocalAudioTrack>?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            reloadToken += 1
        }
    }

    LaunchedEffect(hasAudioPermission, reloadToken) {
        if (!hasAudioPermission) {
            tracks = null
            isRefreshing = false
            return@LaunchedEffect
        }
        isRefreshing = true
        try {
            // Keep the last successful list on screen while re-querying.
            // Setting it to null first removed the song count and made the
            // refresh button jump vertically for a frame.
            tracks = withContext(Dispatchers.IO) {
                queryLocalAudio(context)
            }
        } finally {
            isRefreshing = false
        }
    }

    val playTrack: (LocalAudioTrack) -> Unit = { track ->
        val uriString = track.uri.toString()
        nowSpaceContentUseCase.setAudioPlayerContent(
            NowSpaceContent.AudioPlayer(
                uriProvider = UriProvider.fromUri(track.uri)
            )
        )
        mediaRemoteExoUseCase.playOrPauseAudio(
            context,
            CommonURIJson(
                bioId = uriString,
                bioName = track.title,
                uri = uriString
            )
        )
    }

    val currentTrack = tracks?.firstOrNull { track ->
        audioPlayerState.id == track.uri.toString()
    }
    val heroAlbumArtUri = currentTrack?.albumArtUri
        ?: tracks?.firstOrNull()?.albumArtUri
    val heroMetadata = audioPlayerState.mediaMetadata?.takeIf {
        audioPlayerState.id != MediaRemoteExoUseCase.DEFAULT_EMPTY_UUID
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.surface)
    ) {
        VerticalOverscrollBox(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column {
                        MusicLibraryHero(
                            count = tracks?.size,
                            isRefreshing = isRefreshing,
                            onRefresh = { reloadToken += 1 },
                            metadata = heroMetadata,
                            albumArtUri = heroAlbumArtUri
                        )
                        // Keep the slot in the hero item so the animated card
                        // can grow from zero height without leaving a gap.
                        AnimatedVisibility(
                            visible = audioPlayerState.id !=
                                    MediaRemoteExoUseCase.DEFAULT_EMPTY_UUID,
                            enter = fadeIn(
                                animationSpec = tween(
                                    durationMillis = 220,
                                    delayMillis = 40
                                )
                            ) + expandVertically(
                                expandFrom = Alignment.Top,
                                animationSpec = spring(
                                    dampingRatio = 0.84f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + slideInVertically(
                                initialOffsetY = { -it / 5 },
                                animationSpec = tween(
                                    durationMillis = 300,
                                    easing = FastOutSlowInEasing
                                )
                            ),
                            exit = fadeOut(
                                animationSpec = tween(durationMillis = 160)
                            ) + shrinkVertically(
                                shrinkTowards = Alignment.Top,
                                animationSpec = tween(
                                    durationMillis = 220,
                                    easing = FastOutSlowInEasing
                                )
                            ) + slideOutVertically(
                                targetOffsetY = { -it / 6 },
                                animationSpec = tween(
                                    durationMillis = 220,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    top = 10.dp,
                                    end = 16.dp
                                )
                            ) {
                                NowPlayingCard(
                                    onOpenAudioPlayer = onOpenAudioPlayer,
                                    onPlayPauseClick = {
                                        if (audioPlayerState.isPlaying) {
                                            mediaRemoteExoUseCase.requestPause()
                                        } else {
                                            mediaRemoteExoUseCase.requestPlay()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.local_music),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                when {
                    !hasAudioPermission -> {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                PermissionCard(
                                    onRequestPermission = {
                                        permissionLauncher.launch(audioPermission)
                                    }
                                )
                            }
                        }
                    }

                    tracks == null -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    tracks.isNullOrEmpty() -> {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyLibraryCard(
                                    onRefresh = { reloadToken += 1 }
                                )
                            }
                        }
                    }

                    else -> {
                        items(
                            items = tracks.orEmpty(),
                            key = { track -> track.id }
                        ) { track ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                TrackRow(
                                    track = track,
                                    isCurrent = audioPlayerState.id == track.uri.toString(),
                                    isPlaying = audioPlayerState.isPlaying,
                                    onClick = { playTrack(track) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicLibraryHero(
    count: Int?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    metadata: MediaMetadata?,
    albumArtUri: Uri?,
) {
    val colorScheme = MaterialTheme.colorScheme
    var refreshSpinTarget by remember { mutableFloatStateOf(0f) }
    val refreshSpin by animateFloatAsState(
        targetValue = refreshSpinTarget,
        animationSpec = tween(
            durationMillis = if (isRefreshing) 700 else 520,
            easing = FastOutSlowInEasing
        ),
        label = "musicRefreshSpin"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(
                RoundedCornerShape(
                    topStart = 0.dp,
                    topEnd = 0.dp,
                    bottomEnd = 32.dp,
                    bottomStart = 32.dp
                )
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colorScheme.surfaceVariant,
                            colorScheme.surface
                        )
                    )
                )
        )
        if (metadata?.artworkData != null || metadata?.artworkUri != null) {
            AudioArtwork(
                metadata = metadata,
                modifier = Modifier
                    .matchParentSize()
                    .blur(36.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                fallback = {}
            )
        } else if (albumArtUri != null) {
            AnyImage(
                modifier = Modifier
                    .matchParentSize()
                    .blur(36.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                model = albumArtUri
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colorScheme.surface.copy(alpha = 0.30f),
                            colorScheme.surface.copy(alpha = 0.88f),
                            colorScheme.surface
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.music_library),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                if (count != null) {
                    Text(
                        text = stringResource(
                            xcj.app.appsets.R.string.songs_count,
                            count
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .border(
                        width = 1.dp,
                        color = colorScheme.outline.copy(alpha = 0.25f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = {
                        refreshSpinTarget += 360f
                        onRefresh()
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(refreshSpin),
                        painter = painterResource(
                            xcj.app.compose_share.R.drawable.ic_round_refresh_24
                        ),
                        contentDescription = stringResource(
                            xcj.app.appsets.R.string.refresh
                        ),
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    onOpenAudioPlayer: () -> Unit,
    onPlayPauseClick: () -> Unit,
) {
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    val audioPlayerState by mediaRemoteExoUseCase.audioPlayerState
    val colorScheme = MaterialTheme.colorScheme
    val title = audioPlayerState.title.ifBlank {
        stringResource(xcj.app.appsets.R.string.audio)
    }
    val artist = audioPlayerState.art.ifBlank {
        stringResource(xcj.app.appsets.R.string.unknown_artist)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colorScheme.surfaceVariant.copy(alpha = 0.32f))
            .clickable(onClick = onOpenAudioPlayer)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AudioArtwork(
            metadata = audioPlayerState.mediaMetadata,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            fallback = {
                Icon(
                    modifier = Modifier.size(28.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_audiotrack_24),
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant
                )
            }
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(xcj.app.appsets.R.string.now_playing),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(CircleShape),
                progress = { audioPlayerState.progress },
                color = colorScheme.onSurfaceVariant,
                trackColor = colorScheme.onSurface.copy(alpha = 0.10f)
            )
        }
        AudioPlayPauseButton(
            isPlaying = audioPlayerState.isPlaying,
            onClick = onPlayPauseClick,
            size = 44.dp
        )
    }
}

@Composable
private fun TrackRow(
    track: LocalAudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) {
                    colorScheme.surfaceVariant.copy(alpha = 0.42f)
                } else {
                    colorScheme.surface
                }
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            if (track.albumArtUri != null) {
                AnyImage(
                    modifier = Modifier.fillMaxSize(),
                    model = track.albumArtUri
                )
            } else {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_audiotrack_24),
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(track.artist, track.album)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { stringResource(xcj.app.appsets.R.string.unknown_artist) },
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant
        )
        if (isCurrent) {
            Text(
                text = if (isPlaying) "●" else "Ⅱ",
                fontSize = 10.sp,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionCard(
    onRequestPermission: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colorScheme.surfaceVariant.copy(alpha = 0.30f))
            .padding(18.dp)
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.audio_permission_denied),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onRequestPermission) {
            Text(text = stringResource(xcj.app.appsets.R.string.grant_audio_permission))
        }
    }
}

@Composable
private fun EmptyLibraryCard(onRefresh: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colorScheme.surfaceVariant.copy(alpha = 0.30f))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.no_local_music),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = onRefresh) {
            Text(text = stringResource(xcj.app.appsets.R.string.refresh))
        }
    }
}

private fun queryLocalAudio(context: Context): List<LocalAudioTrack> {
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.IS_MUSIC
    )
    val tracks = mutableListOf<LocalAudioTrack>()
    runCatching {
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val displayNameIndex =
                cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val title = cursor.getString(titleIndex)
                    ?: cursor.getString(displayNameIndex)
                    ?: continue
                val albumId = cursor.getLong(albumIdIndex)
                tracks.add(
                    LocalAudioTrack(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        albumArtUri = if (albumId > 0) {
                            ContentUris.withAppendedId(
                                Uri.parse("content://media/external/audio/albumart"),
                                albumId
                            )
                        } else {
                            null
                        },
                        title = title,
                        artist = cursor.getString(artistIndex),
                        album = cursor.getString(albumIndex),
                        durationMs = cursor.getLong(durationIndex)
                    )
                )
            }
        }
    }
    return tracks
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
