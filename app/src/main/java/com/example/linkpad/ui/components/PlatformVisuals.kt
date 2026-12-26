package com.example.linkpad.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.metadata.UrlExtractor

fun Platform.icon(): ImageVector = when (this) {
    Platform.INSTAGRAM -> Icons.Rounded.PhotoCamera
    Platform.YOUTUBE -> Icons.Rounded.PlayCircleFilled
    Platform.DISCORD -> Icons.Rounded.Forum
    Platform.TWITCH -> Icons.Rounded.LiveTv
    Platform.X -> Icons.Rounded.Tag
    Platform.REDDIT -> Icons.Rounded.QuestionAnswer
    Platform.WEB -> Icons.Rounded.Language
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
        color = platform.accentColor.copy(alpha = 0.14f)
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
fun PlatformPlaceholder(
    platform: Platform,
    url: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val host = UrlExtractor.extractHost(url) ?: platform.displayName
    Box(
        modifier = modifier
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(platform.accentColor, platform.gradientEndColor),
                    start = Offset(0f, 0f),
                    end = Offset(700f, 450f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Subtle decorative circles for visual depth
        Box(
            modifier = Modifier
                .size(if (compact) 72.dp else 120.dp)
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .background(Color.White.copy(alpha = 0.10f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(if (compact) 52.dp else 88.dp)
                .align(Alignment.BottomStart)
                .background(Color.White.copy(alpha = 0.08f), CircleShape)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 40.dp else 56.dp)
                    .background(Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = platform.icon(),
                    contentDescription = platform.displayName,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 22.dp else 30.dp)
                )
            }
            if (!compact) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = host,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 400f, 0f),
        end = Offset(translateAnim, 250f)
    )
    Box(modifier = modifier.background(brush))
}

@Composable
fun LinkThumbnail(
    thumbnailUrl: String?,
    platform: Platform,
    url: String,
    title: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    compact: Boolean = false
) {
    Box(modifier = modifier) {
        when {
            isLoading -> {
                ShimmerBox(modifier = Modifier.fillMaxSize())
            }
            !thumbnailUrl.isNullOrBlank() -> {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(thumbnailUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        ShimmerBox(modifier = Modifier.fillMaxSize())
                    },
                    error = {
                        PlatformPlaceholder(
                            platform = platform,
                            url = url,
                            compact = compact,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                )
            }
            else -> {
                PlatformPlaceholder(
                    platform = platform,
                    url = url,
                    compact = compact,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
