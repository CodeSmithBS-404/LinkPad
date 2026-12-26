package com.example.linkpad.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.util.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SwipeableLinkNoteCard(
    item: LinkNoteEntity,
    collection: CollectionEntity?,
    isRetrying: Boolean,
    isGridMode: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    isVaultMode: Boolean,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpen: () -> Unit,
    onCopyUrl: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveVault: () -> Unit,
    onRetryFetch: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current

    if (inSelectionMode || isGridMode) {
        LinkNoteCard(
            item = item,
            collection = collection,
            isRetrying = isRetrying,
            isGridMode = isGridMode,
            isSelected = isSelected,
            inSelectionMode = inSelectionMode,
            isVaultMode = isVaultMode,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            onClick = onClick,
            onLongClick = onLongClick,
            onOpen = onOpen,
            onCopyUrl = onCopyUrl,
            onTogglePin = onTogglePin,
            onMoveVault = onMoveVault,
            onRetryFetch = onRetryFetch,
            onDelete = onDelete,
            modifier = modifier
        )
        return
    }

    val swipeState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.35f }
    )

    LaunchedEffect(swipeState.currentValue) {
        when (swipeState.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onMoveVault()
                swipeState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.StartToEnd -> {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTogglePin()
                swipeState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier,
        backgroundContent = {
            val direction = swipeState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> VaultAccent.copy(alpha = 0.22f)
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipeBg"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (swipeState.targetValue != SwipeToDismissBoxValue.Settled) 1.2f else 0.85f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                label = "swipeIconScale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgColor)
                    .padding(horizontal = 24.dp),
                contentAlignment = when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.scale(iconScale)
                        ) {
                            Icon(
                                imageVector = if (isVaultMode) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = VaultAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isVaultMode) "Unhide" else "Vault",
                                color = VaultAccent,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    SwipeToDismissBoxValue.StartToEnd -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.scale(iconScale)
                        ) {
                            Icon(
                                imageVector = if (item.isPinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.isPinned) "Unpin" else "Pin",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        }
    ) {
        LinkNoteCard(
            item = item,
            collection = collection,
            isRetrying = isRetrying,
            isGridMode = false,
            isSelected = isSelected,
            inSelectionMode = false,
            isVaultMode = isVaultMode,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            onClick = onClick,
            onLongClick = onLongClick,
            onOpen = onOpen,
            onCopyUrl = onCopyUrl,
            onTogglePin = onTogglePin,
            onMoveVault = onMoveVault,
            onRetryFetch = onRetryFetch,
            onDelete = onDelete
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun LinkNoteCard(
    item: LinkNoteEntity,
    collection: CollectionEntity?,
    isRetrying: Boolean,
    isGridMode: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    isVaultMode: Boolean,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpen: () -> Unit,
    onCopyUrl: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveVault: () -> Unit,
    onRetryFetch: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val platform = remember(item.platform) { Platform.fromKey(item.platform) }
    val formattedDate = remember(item.createdAt) { DateTimeFormatter.formatTimestamp(item.createdAt) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
    var menuExpanded by remember { mutableStateOf(false) }

    val thumbShape = RoundedCornerShape(
        topStart = if (isGridMode) 16.dp else 20.dp,
        topEnd = if (isGridMode) 16.dp else 20.dp
    )

    val thumbnailModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null && !inSelectionMode) {
        with(sharedTransitionScope) {
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
                .sharedElement(
                    sharedContentState = rememberSharedContentState(key = "thumb_${item.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ ->
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    }
                )
        }
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(thumbShape)
    }

    val titleModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null && !inSelectionMode) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "title_${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else {
        Modifier
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(if (isGridMode) 16.dp else 20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected || item.isPinned) 1.5.dp else 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                item.isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                isVaultMode -> VaultAccent.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isPinned || isSelected) 2.dp else 0.5.dp)
    ) {
        Column {
            Box(modifier = thumbnailModifier) {
                LinkThumbnail(
                    localThumbnailPath = item.localThumbnailPath,
                    thumbnailUrl = item.thumbnailUrl,
                    platform = platform,
                    url = item.url,
                    title = item.title,
                    isLoading = isRetrying,
                    compact = isGridMode,
                    modifier = Modifier.matchParentSize()
                )

                if (inSelectionMode) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        shape = CircleShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Black.copy(alpha = 0.45f)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier
                                .padding(3.dp)
                                .size(20.dp)
                        )
                    }
                }

                if (item.isPinned && !inSelectionMode) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 2.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(if (isGridMode) 12.dp else 14.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isGridMode) 10.dp else 14.dp)
                    .padding(top = if (isGridMode) 8.dp else 12.dp, bottom = 4.dp)
            ) {
                if (isGridMode) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlatformBadge(platform = platform, compact = true)
                        collection?.let { CollectionBadge(collection = it) }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            PlatformBadge(platform = platform)
                            collection?.let { CollectionBadge(collection = it) }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isGridMode) 6.dp else 8.dp))

                Text(
                    text = item.title,
                    style = if (isGridMode) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = titleModifier
                )

                if (item.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (isGridMode) 7.dp else 10.dp,
                                vertical = if (isGridMode) 5.dp else 7.dp
                            ),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(if (isGridMode) 12.dp else 14.dp)
                            )
                            Spacer(modifier = Modifier.width(if (isGridMode) 4.dp else 6.dp))
                            Text(
                                text = item.note,
                                style = if (isGridMode) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (isGridMode) 2 else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (item.reminderAt != null && item.reminderAt > System.currentTimeMillis()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = DateTimeFormatter.formatTimestamp(item.reminderAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!inSelectionMode) {
                Spacer(modifier = Modifier.height(if (isGridMode) 2.dp else 6.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    thickness = 0.5.dp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isGridMode) 2.dp else 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onOpen, modifier = Modifier.size(if (isGridMode) 34.dp else 40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open link",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (isGridMode) 16.dp else 19.dp)
                        )
                    }
                    IconButton(onClick = onCopyUrl, modifier = Modifier.size(if (isGridMode) 34.dp else 40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy URL",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(if (isGridMode) 15.dp else 18.dp)
                        )
                    }
                    if (!isVaultMode) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(if (isGridMode) 34.dp else 40.dp)) {
                            Icon(
                                imageVector = if (item.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (item.isPinned) "Unpin" else "Pin",
                                tint = if (item.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (isGridMode) 16.dp else 19.dp)
                            )
                        }
                    }
                    if (!isGridMode) {
                        IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "Open detail editor",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onRetryFetch,
                            enabled = !isRetrying,
                            modifier = Modifier.size(40.dp)
                        ) {
                            if (isRetrying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry metadata fetch",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(if (isGridMode) 34.dp else 40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More actions",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (isGridMode) 17.dp else 20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (isVaultMode) "Unhide / Move to Main" else "Move to Hidden Vault")
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isVaultMode) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = VaultAccent
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMoveVault()
                                }
                            )
                            if (isGridMode) {
                                DropdownMenuItem(
                                    text = { Text(if (isRetrying) "Fetching..." else "Retry thumbnail") },
                                    enabled = !isRetrying,
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onRetryFetch()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isGridMode) Icons.Rounded.DeleteOutline else Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
