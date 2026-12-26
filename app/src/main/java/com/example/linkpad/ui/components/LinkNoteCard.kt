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
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.model.AttachmentMeta
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryJsonCodec
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.preferences.CardStyle
import com.example.linkpad.data.preferences.ThumbnailStyle
import com.example.linkpad.ui.theme.LocalAppearanceConfig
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
    onToggleChecklistItem: (String) -> Unit = {},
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
            onToggleChecklistItem = onToggleChecklistItem,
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
            onDelete = onDelete,
            onToggleChecklistItem = onToggleChecklistItem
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
    onToggleChecklistItem: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val entryType = remember(item.entryType) { EntryType.fromKey(item.entryType) }
    val platform = remember(item.platform) { Platform.fromKey(item.platform) }
    val formattedDate = remember(item.createdAt) { DateTimeFormatter.formatRelativeAndExact(item.createdAt) }
    val checklistItems = remember(item.checklistJson) { EntryJsonCodec.decodeChecklist(item.checklistJson) }
    val attachments = remember(item.attachmentPathsJson) { EntryJsonCodec.decodeAttachments(item.attachmentPathsJson) }
    val colorTag = remember(item.colorTagHex) { item.colorTagHex?.let { parseHexColor(it) } }
    val haptics = LocalHapticFeedback.current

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

    val appearance = LocalAppearanceConfig.current
    val cardCorner = appearance.cornerRoundness.radius
    val thumbAspect = appearance.thumbnailStyle.aspectRatio
    val showLinkThumbnail = entryType == EntryType.LINK && appearance.thumbnailStyle != ThumbnailStyle.TEXT_ONLY
    val isCompactRow = appearance.cardStyle == CardStyle.COMPACT && !isGridMode

    val cardBgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        colorTag != null -> androidx.compose.ui.graphics.lerp(
            MaterialTheme.colorScheme.surface,
            colorTag,
            0.08f
        )
        appearance.cardStyle == CardStyle.FLAT -> MaterialTheme.colorScheme.background
        appearance.cardStyle == CardStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }

    val cardElevation = when (appearance.cardStyle) {
        CardStyle.ELEVATED -> if (item.isPinned || isSelected) 5.dp else 3.dp
        CardStyle.FLAT -> 0.dp
        CardStyle.GLASS, CardStyle.COMPACT -> if (item.isPinned || isSelected) 2.dp else 0.5.dp
    }

    val thumbShape = RoundedCornerShape(
        topStart = cardCorner,
        topEnd = cardCorner
    )

    val thumbnailModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null && !inSelectionMode) {
        with(sharedTransitionScope) {
            Modifier
                .fillMaxWidth()
                .aspectRatio(thumbAspect ?: (16f / 9f))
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
            .aspectRatio(thumbAspect ?: (16f / 9f))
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
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        border = BorderStroke(
            width = if (isSelected || item.isPinned) 1.5.dp else if (appearance.cardStyle == CardStyle.FLAT) 0.5.dp else 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                item.isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                colorTag != null -> colorTag.copy(alpha = 0.4f)
                isVaultMode -> VaultAccent.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation)
    ) {
        if (isCompactRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showLinkThumbnail) {
                    Box(
                        modifier = Modifier
                            .size(width = 96.dp, height = 72.dp)
                            .clip(RoundedCornerShape((cardCorner - 4.dp).coerceAtLeast(6.dp)))
                    ) {
                        LinkThumbnail(
                            localThumbnailPath = item.localThumbnailPath,
                            thumbnailUrl = item.thumbnailUrl,
                            platform = platform,
                            url = item.url.orEmpty(),
                            title = item.title,
                            isLoading = isRetrying,
                            compact = true,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (entryType == EntryType.LINK) {
                            PlatformBadge(platform = platform, compact = true)
                        } else {
                            EntryTypeBadge(entryType = entryType, accent = colorTag ?: MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            return@Card
        }

        Column {
            // Top visual area depends on entryType and thumbnailStyle
            if (showLinkThumbnail) {
                Box(modifier = thumbnailModifier) {
                    LinkThumbnail(
                        localThumbnailPath = item.localThumbnailPath,
                        thumbnailUrl = item.thumbnailUrl,
                        platform = platform,
                        url = item.url.orEmpty(),
                        title = item.title,
                        isLoading = isRetrying,
                        compact = isGridMode,
                        modifier = Modifier.matchParentSize()
                    )
                    // Subtle bottom gradient scrim for OLED depth & readable glass collection pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                                )
                            )
                    )
                    // Floating platform pill badge in top-left
                    if (!inSelectionMode) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp),
                            shape = RoundedCornerShape(50),
                            color = Color(0xCC0B0D14)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = platform.icon(),
                                    contentDescription = null,
                                    tint = platform.accentColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = platform.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    // Floating glass collection pill at bottom-left inside thumbnail overlay
                    // so having or omitting a Collection NEVER shifts grid card heights
                    if (isGridMode && collection != null) {
                        val colAccent = remember(collection.colorHex) { parseHexColor(collection.colorHex) }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            shape = RoundedCornerShape(50),
                            color = Color(0xB30B0D14),
                            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = collectionIcon(collection.iconName),
                                    contentDescription = null,
                                    tint = colAccent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = collection.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    CardOverlays(
                        isPinned = item.isPinned,
                        hasReminder = item.reminderAt != null && item.reminderAt > System.currentTimeMillis(),
                        isSelected = isSelected,
                        inSelectionMode = inSelectionMode,
                        isGridMode = isGridMode
                    )
                }
            } else if (colorTag != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(colorTag)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isGridMode) 10.dp else 14.dp)
                    .padding(top = if (isGridMode) 8.dp else 12.dp, bottom = 4.dp)
            ) {
                // Header badges + timestamp (omitted for Grid link cards because badges live on thumbnail overlay)
                if (!isGridMode || !showLinkThumbnail) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            if (entryType != EntryType.LINK) {
                                EntryTypeBadge(entryType = entryType, accent = colorTag ?: MaterialTheme.colorScheme.primary)
                            }
                            collection?.let { CollectionBadge(collection = it) }
                        }
                        if (entryType != EntryType.LINK && (item.isPinned || inSelectionMode)) {
                            Icon(
                                imageVector = if (inSelectionMode) Icons.Rounded.CheckCircle else Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = if (isSelected || item.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(16.dp)
                            )
                        } else if (!isGridMode) {
                            Text(
                                text = formattedDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    if (isGridMode) {
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                }

                if (isGridMode) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(if (isGridMode) 5.dp else 8.dp))

                Text(
                    text = item.title,
                    style = if (isGridMode) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    minLines = if (isGridMode) 2 else 1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = titleModifier
                )

                if (isGridMode) {
                    // Uniform single-line note/checklist/file preview slot keeps every card in a row aligned
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        when {
                            entryType == EntryType.CHECKLIST && checklistItems.isNotEmpty() -> {
                                val firstCheck = checklistItems.first()
                                val checkedCount = checklistItems.count { it.isChecked }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        ChecklistPreviewRow(
                                            item = firstCheck,
                                            onToggle = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleChecklistItem(firstCheck.id)
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "$checkedCount/${checklistItems.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            attachments.isNotEmpty() -> {
                                val first = attachments.first()
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = attachmentIcon(first),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = first.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            item.note.isNotBlank() -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = item.note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            item.reminderAt != null && item.reminderAt > System.currentTimeMillis() -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Alarm,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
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
                            else -> Spacer(modifier = Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    // Inline interactive checklist preview directly on list card
                    if (entryType == EntryType.CHECKLIST && checklistItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val previewItems = checklistItems.take(4)
                        val checkedCount = checklistItems.count { it.isChecked }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            previewItems.forEach { checkItem ->
                                ChecklistPreviewRow(
                                    item = checkItem,
                                    onToggle = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleChecklistItem(checkItem.id)
                                    }
                                )
                            }
                            val remaining = checklistItems.size - previewItems.size
                            Text(
                                text = buildString {
                                    append("$checkedCount/${checklistItems.size} done")
                                    if (remaining > 0) append(" • +$remaining more")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // File attachment preview badge
                    if (attachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val first = attachments.first()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = attachmentIcon(first),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = first.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (attachments.size > 1) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "+${attachments.size - 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // Note body preview
                    if (item.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        if (entryType == EntryType.NOTE) {
                            Text(
                                text = item.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 1.dp)
                                            .size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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
                    if (!item.url.isNullOrBlank()) {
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
                    } else {
                        IconButton(onClick = onClick, modifier = Modifier.size(if (isGridMode) 34.dp else 40.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "Open editor",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(if (isGridMode) 17.dp else 20.dp)
                            )
                        }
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

                    if (!isGridMode && entryType == EntryType.LINK) {
                        IconButton(
                            onClick = onRetryFetch,
                            enabled = !isRetrying,
                            modifier = Modifier.size(40.dp)
                        ) {
                            if (isRetrying) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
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
                            if (isGridMode && entryType == EntryType.LINK) {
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
                                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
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

@Composable
private fun EntryTypeBadge(entryType: EntryType, accent: Color) {
    val icon = when (entryType) {
        EntryType.NOTE -> Icons.Rounded.Description
        EntryType.CHECKLIST -> Icons.Rounded.Checklist
        EntryType.FILE -> Icons.Rounded.AttachFile
        EntryType.LINK -> Icons.Rounded.Description
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = entryType.label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ChecklistPreviewRow(
    item: ChecklistItem,
    onToggle: () -> Unit
) {
    val textAlpha by animateFloatAsState(
        targetValue = if (item.isChecked) 0.55f else 1f,
        label = "checkAlpha"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (item.isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
            contentDescription = if (item.isChecked) "Uncheck" else "Check",
            tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = item.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alpha(textAlpha)
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.CardOverlays(
    isPinned: Boolean,
    hasReminder: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    isGridMode: Boolean
) {
    if (inSelectionMode) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            shape = CircleShape,
            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f)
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
    if ((isPinned || hasReminder) && !inSelectionMode) {
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (hasReminder) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC0B0D14)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = "Reminder set",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(if (isGridMode) 12.dp else 13.dp)
                    )
                }
            }
            if (isPinned) {
                Surface(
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
                            .size(if (isGridMode) 12.dp else 13.dp)
                    )
                }
            }
        }
    }
}

fun attachmentIcon(meta: AttachmentMeta): ImageVector = when {
    meta.mimeType.startsWith("image/") -> Icons.Rounded.Image
    meta.mimeType.contains("pdf", ignoreCase = true) -> Icons.Rounded.PictureAsPdf
    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
}
