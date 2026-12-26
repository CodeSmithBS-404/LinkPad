package com.example.linkpad.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.metadata.UrlExtractor
import java.io.File

fun Platform.icon(): ImageVector = when (this) {
    Platform.INSTAGRAM -> Icons.Rounded.PhotoCamera
    Platform.YOUTUBE -> Icons.Rounded.PlayCircleFilled
    Platform.DISCORD -> Icons.Rounded.Forum
    Platform.TWITCH -> Icons.Rounded.LiveTv
    Platform.TIKTOK -> Icons.Rounded.MusicNote
    Platform.X -> Icons.Rounded.Tag
    Platform.REDDIT -> Icons.Rounded.QuestionAnswer
    Platform.WEB -> Icons.Rounded.Language
}

fun collectionIcon(iconName: String): ImageVector = when (iconName.lowercase()) {
    "play" -> Icons.Rounded.PlayCircleFilled
    "sparkle" -> Icons.Rounded.AutoAwesome
    "code" -> Icons.Rounded.Code
    "book" -> Icons.AutoMirrored.Rounded.MenuBook
    else -> Icons.Rounded.Folder
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF6366F1)): Color = try {
    Color(hex.toColorInt())
} catch (_: Exception) {
    fallback
}

@Composable
fun PlatformBadge(
    platform: Platform,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = platform.accentColor.copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = platform.icon(),
                contentDescription = null,
                tint = platform.accentColor,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Spacer(modifier = Modifier.width(if (compact) 3.dp else 5.dp))
            Text(
                text = platform.displayName,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = platform.accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CollectionBadge(
    collection: CollectionEntity,
    modifier: Modifier = Modifier
) {
    val accent = remember(collection.colorHex) { parseHexColor(collection.colorHex) }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = collectionIcon(collection.iconName),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = collection.name,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlatformPlaceholder(
    platform: Platform,
    url: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    smallIconModel: Any? = null
) = DomainHeroCard(
    platform = platform,
    url = url,
    modifier = modifier,
    compact = compact,
    smallIconModel = smallIconModel
)

/**
 * Sleek dark-tinted Domain Hero Card rendered whenever a thumbnail is missing
 * or its natural resolution is below 240x140 px (preventing blurry stretched favicons).
 */
@Composable
fun DomainHeroCard(
    platform: Platform,
    url: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    smallIconModel: Any? = null
) {
    val host = remember(url, platform) { UrlExtractor.extractHost(url) ?: platform.displayName }
    val gradientStart = remember(platform) { lerp(Color(0xFF0E121B), platform.accentColor, 0.26f) }
    val gradientEnd = remember(platform) { lerp(Color(0xFF090B11), platform.gradientEndColor, 0.14f) }

    Box(
        modifier = modifier
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(gradientStart, gradientEnd),
                    start = Offset(0f, 0f),
                    end = Offset(700f, 450f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 74.dp else 132.dp)
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
                .background(platform.accentColor.copy(alpha = 0.14f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(if (compact) 52.dp else 92.dp)
                .align(Alignment.BottomStart)
                .background(platform.gradientEndColor.copy(alpha = 0.10f), CircleShape)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Surface(
                modifier = Modifier.size(if (compact) 40.dp else 44.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (smallIconModel != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(smallIconModel)
                                .crossfade(true)
                                .build(),
                            contentDescription = host,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.size(if (compact) 22.dp else 26.dp)
                        )
                    } else {
                        Icon(
                            imageVector = platform.icon(),
                            contentDescription = platform.displayName,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(if (compact) 5.dp else 7.dp))
            Text(
                text = host,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 420f, 0f),
        end = Offset(translateAnim, 260f)
    )
    Box(modifier = modifier.background(brush))
}

private sealed interface ResolvedThumbState {
    data class FullHd(val model: Any) : ResolvedThumbState
    data class LowResIcon(val model: Any?) : ResolvedThumbState
}

@Composable
fun LinkThumbnail(
    localThumbnailPath: String?,
    thumbnailUrl: String?,
    platform: Platform,
    url: String,
    title: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    compact: Boolean = false
) {
    val resolved: ResolvedThumbState = remember(localThumbnailPath, thumbnailUrl) {
        val localFile = localThumbnailPath?.takeIf { it.isNotBlank() }?.let(::File)
        if (localFile != null && localFile.exists()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(localFile.absolutePath, bounds)
            when {
                LocalThumbnailStore.isValidThumbnailDimensions(bounds.outWidth, bounds.outHeight) ->
                    ResolvedThumbState.FullHd(localFile)
                bounds.outWidth > 0 && bounds.outHeight > 0 ->
                    ResolvedThumbState.LowResIcon(localFile)
                !thumbnailUrl.isNullOrBlank() ->
                    ResolvedThumbState.FullHd(thumbnailUrl)
                else ->
                    ResolvedThumbState.LowResIcon(null)
            }
        } else if (!thumbnailUrl.isNullOrBlank()) {
            ResolvedThumbState.FullHd(thumbnailUrl)
        } else {
            ResolvedThumbState.LowResIcon(null)
        }
    }

    var remoteLowResModel by remember(thumbnailUrl, localThumbnailPath) { mutableStateOf<Any?>(null) }

    Crossfade(
        targetState = Pair(isLoading, resolved),
        animationSpec = tween(durationMillis = 280),
        label = "thumbCrossfade",
        modifier = modifier
    ) { (loading, state) ->
        when {
            loading -> ShimmerBox(modifier = Modifier.fillMaxSize())
            state is ResolvedThumbState.LowResIcon -> {
                DomainHeroCard(
                    platform = platform,
                    url = url,
                    compact = compact,
                    smallIconModel = state.model,
                    modifier = Modifier.fillMaxSize()
                )
            }
            remoteLowResModel != null -> {
                DomainHeroCard(
                    platform = platform,
                    url = url,
                    compact = compact,
                    smallIconModel = remoteLowResModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
            state is ResolvedThumbState.FullHd -> {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(state.model)
                        .size(Size.ORIGINAL)
                        .precision(Precision.EXACT)
                        .crossfade(true)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize(),
                    onSuccess = { success ->
                        val image = success.result.image
                        if (!LocalThumbnailStore.isValidThumbnailDimensions(image.width, image.height)) {
                            remoteLowResModel = state.model
                        }
                    },
                    loading = { ShimmerBox(modifier = Modifier.fillMaxSize()) },
                    error = {
                        DomainHeroCard(
                            platform = platform,
                            url = url,
                            compact = compact,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                )
            }
        }
    }
}
