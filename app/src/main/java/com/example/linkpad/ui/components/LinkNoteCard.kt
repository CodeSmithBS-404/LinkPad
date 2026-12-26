package com.example.linkpad.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

@Immutable
data class LinkCardUiModel(
    val item: LinkNoteEntity,
    val collection: CollectionEntity?,
    val isRetrying: Boolean,
    val isGridMode: Boolean,
    val isSelected: Boolean,
    val inSelectionMode: Boolean,
    val isVaultMode: Boolean,
    val isExpanded: Boolean = false,
    val isGeneratingAi: Boolean = false
)

@Stable
class LinkCardActions(
    val onClick: () -> Unit,
    val onLongClick: () -> Unit,
    val onOpen: () -> Unit,
    val onCopyUrl: () -> Unit,
    val onTogglePin: () -> Unit,
    val onMoveVault: () -> Unit,
    val onRetryFetch: () -> Unit,
    val onDelete: () -> Unit,
    val onToggleChecklistItem: (String) -> Unit = {},
    val onToggleExpand: () -> Unit = {},
    val onSaveInlineNote: (String) -> Unit = {},
    val onSaveInlineAiNotes: (String) -> Unit = {},
    val onGenerateAiNotes: () -> Unit = {},
    val onOpenFullView: () -> Unit = onClick
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableLinkNoteCard(
    model: LinkCardUiModel,
    actions: LinkCardActions,
    modifier: Modifier = Modifier
) {
    if (model.inSelectionMode || model.isGridMode) {
        LinkNoteCard(model = model, actions = actions, modifier = modifier)
        return
    }

    val haptics = LocalHapticFeedback.current
    val swipeState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.35f }
    )

    LaunchedEffect(swipeState.currentValue) {
        when (swipeState.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onMoveVault()
                swipeState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.StartToEnd -> {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onTogglePin()
                swipeState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier,
        backgroundContent = {
            SwipeBackground(
                direction = swipeState.dismissDirection,
                isTargetReached = swipeState.targetValue != SwipeToDismissBoxValue.Settled,
                isVaultMode = model.isVaultMode,
                isPinned = model.item.isPinned
            )
        }
    ) {
        LinkNoteCard(
            model = model.copy(inSelectionMode = false, isGridMode = false),
            actions = actions
        )
    }
}

@Composable
private fun SwipeBackground(
    direction: SwipeToDismissBoxValue,
    isTargetReached: Boolean,
    isVaultMode: Boolean,
    isPinned: Boolean
) {
    val bgColor by animateColorAsState(
        targetValue = when (direction) {
            SwipeToDismissBoxValue.EndToStart -> VaultAccent.copy(alpha = 0.24f)
            SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
            SwipeToDismissBoxValue.Settled -> Color.Transparent
        },
        label = "swipeBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isTargetReached) 1.18f else 0.88f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "swipeIconScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .padding(horizontal = 24.dp),
        contentAlignment = if (direction == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        when (direction) {
            SwipeToDismissBoxValue.EndToStart -> Row(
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
            SwipeToDismissBoxValue.StartToEnd -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.scale(iconScale)
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPinned) "Unpin" else "Pin",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }
}

@Composable
fun LinkNoteCard(
    model: LinkCardUiModel,
    actions: LinkCardActions,
    modifier: Modifier = Modifier
) {
    val item = model.item
    val entryType = remember(item.entryType) { EntryType.fromKey(item.entryType) }
    val platform = remember(item.platform) { Platform.fromKey(item.platform) }
    val colorTag = remember(item.colorTagHex) { item.colorTagHex?.let { parseHexColor(it) } }
    val appearance = LocalAppearanceConfig.current

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )

    val cardCorner = appearance.cornerRoundness.radius
    val showLinkThumbnail = entryType == EntryType.LINK && appearance.thumbnailStyle != ThumbnailStyle.TEXT_ONLY
    val isCompactRow = appearance.cardStyle == CardStyle.COMPACT && !model.isGridMode

    val cardBgColor = when {
        model.isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        colorTag != null -> lerp(MaterialTheme.colorScheme.surface, colorTag, 0.08f)
        appearance.cardStyle == CardStyle.FLAT -> MaterialTheme.colorScheme.background
        appearance.cardStyle == CardStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = actions.onClick,
                onLongClick = actions.onLongClick
            ),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        border = BorderStroke(
            width = if (model.isSelected || item.isPinned) 1.5.dp else 1.dp,
            color = when {
                model.isSelected -> MaterialTheme.colorScheme.primary
                item.isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                colorTag != null -> colorTag.copy(alpha = 0.45f)
                model.isVaultMode -> VaultAccent.copy(alpha = 0.3f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = when (appearance.cardStyle) {
                CardStyle.ELEVATED -> if (item.isPinned || model.isSelected) 5.dp else 3.dp
                CardStyle.FLAT -> 0.dp
                else -> if (item.isPinned || model.isSelected) 2.dp else 0.5.dp
            }
        )
    ) {
        if (isCompactRow) {
            CompactCardRow(model = model, entryType = entryType, platform = platform, showThumb = showLinkThumbnail)
        } else {
            Column {
                if (showLinkThumbnail) {
                    CardMediaHeader(model = model, platform = platform, cardCorner = cardCorner)
                } else if (colorTag != null) {
                    Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(colorTag))
                }
                CardBody(
                    model = model,
                    entryType = entryType,
                    colorTag = colorTag,
                    showLinkThumbnail = showLinkThumbnail,
                    onToggleChecklistItem = actions.onToggleChecklistItem
                )
                if (!model.inSelectionMode) {
                    CardActionBar(model = model, entryType = entryType, actions = actions)
                    AnimatedVisibility(
                        visible = model.isExpanded && entryType == EntryType.LINK,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                    ) {
                        ExpandedLinkPanel(model = model, actions = actions)
                    }
                }
            }
        }
    }
}


@Composable
private fun CompactCardRow(
    model: LinkCardUiModel,
    entryType: EntryType,
    platform: Platform,
    showThumb: Boolean
) {
    val item = model.item
    val formattedDate = remember(item.createdAt) { DateTimeFormatter.formatRelativeAndExact(item.createdAt) }
    val cardCorner = LocalAppearanceConfig.current.cornerRoundness.radius
    val colorTag = remember(item.colorTagHex) { item.colorTagHex?.let { parseHexColor(it) } }
    Row(
        modifier = Modifier.fillMaxWidth().padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showThumb) {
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
                    isLoading = model.isRetrying,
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
            val snippet = item.note.ifBlank { item.aiNotes.orEmpty() }
            if (snippet.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = snippet.replace(Regex("^#+\\s*", RegexOption.MULTILINE), ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


@Composable
private fun CardMediaHeader(
    model: LinkCardUiModel,
    platform: Platform,
    cardCorner: androidx.compose.ui.unit.Dp
) {
    val item = model.item
    val thumbAspect = LocalAppearanceConfig.current.thumbnailStyle.aspectRatio ?: (16f / 9f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(thumbAspect)
            .clip(RoundedCornerShape(topStart = cardCorner, topEnd = cardCorner))
    ) {
        LinkThumbnail(
            localThumbnailPath = item.localThumbnailPath,
            thumbnailUrl = item.thumbnailUrl,
            platform = platform,
            url = item.url.orEmpty(),
            title = item.title,
            isLoading = model.isRetrying,
            compact = model.isGridMode,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))))
        )
        if (!model.inSelectionMode) {
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(50), color = Color(0xCC0B0D14)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(platform.icon(), null, tint = platform.accentColor, modifier = Modifier.size(12.dp))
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
                if (item.hasAiContext && !item.aiNotes.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(50), color = Color(0xCC1E1B4B)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFC4B5FD), modifier = Modifier.size(11.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFEDE9FE),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
        if (model.isGridMode && model.collection != null) {
            val col = model.collection
            val colAccent = remember(col.colorHex) { parseHexColor(col.colorHex) }
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp, vertical = 7.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xB30B0D14),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(collectionIcon(col.iconName), null, tint = colAccent, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = col.name,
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
            isSelected = model.isSelected,
            inSelectionMode = model.inSelectionMode,
            isGridMode = model.isGridMode
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardBody(
    model: LinkCardUiModel,
    entryType: EntryType,
    colorTag: Color?,
    showLinkThumbnail: Boolean,
    onToggleChecklistItem: (String) -> Unit
) {
    val item = model.item
    val isGrid = model.isGridMode
    val formattedDate = remember(item.createdAt) { DateTimeFormatter.formatRelativeAndExact(item.createdAt) }
    val checklistItems = remember(item.checklistJson) { EntryJsonCodec.decodeChecklist(item.checklistJson) }
    val attachments = remember(item.attachmentPathsJson) { EntryJsonCodec.decodeAttachments(item.attachmentPathsJson) }
    val hasVerifiedAiSummary = item.hasAiContext && !item.aiNotes.isNullOrBlank()
    val hasAiNotes = hasVerifiedAiSummary
    val previewSnippet = remember(item.note) { item.note.trim() }
    val aiLines = remember(item.aiNotes, hasVerifiedAiSummary) {
        if (!hasVerifiedAiSummary) emptyList()
        else item.aiNotes.orEmpty()
            .lineSequence()
            .map { it.trim().trimStart('#', '•', '-', '*', ' ') }
            .filter { it.isNotEmpty() && !it.equals("Overview", ignoreCase = true) && !it.equals("Chapters:", ignoreCase = true) }
            .take(3)
            .toList()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isGrid) 10.dp else 14.dp)
            .padding(top = if (isGrid) 8.dp else 12.dp, bottom = 4.dp)
    ) {
        if (!isGrid || !showLinkThumbnail) {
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
                    } else if (hasAiNotes && !showLinkThumbnail) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("AI Notes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    model.collection?.let { CollectionBadge(collection = it) }
                }
                if (entryType != EntryType.LINK && (item.isPinned || model.inSelectionMode)) {
                    Icon(
                        imageVector = if (model.inSelectionMode) Icons.Rounded.CheckCircle else Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = if (model.isSelected || item.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp)
                    )
                } else if (!isGrid) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (isGrid) Spacer(modifier = Modifier.height(3.dp))
        }

        if (isGrid) {
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        Spacer(modifier = Modifier.height(if (isGrid) 5.dp else 8.dp))

        Text(
            text = item.title,
            style = if (isGrid) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            minLines = if (isGrid) 2 else 1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (isGrid) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(26.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                when {
                    entryType == EntryType.CHECKLIST && checklistItems.isNotEmpty() -> {
                        val first = checklistItems.first()
                        val checked = checklistItems.count { it.isChecked }
                        Text(
                            text = "${if (first.isChecked) "☑" else "☐"} ${first.text} ($checked/${checklistItems.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    attachments.isNotEmpty() -> {
                        Text(
                            text = "📎 ${attachments.first().displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    previewSnippet.isNotBlank() -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (item.note.isNotBlank()) Icons.AutoMirrored.Rounded.StickyNote2 else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = previewSnippet,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    else -> Spacer(modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            if (entryType == EntryType.CHECKLIST && checklistItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                val checked = checklistItems.count { it.isChecked }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    checklistItems.take(4).forEach { ci ->
                        ChecklistPreviewRow(item = ci, onToggle = { onToggleChecklistItem(ci.id) })
                    }
                    Text(
                        text = "$checked/${checklistItems.size} done",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                val first = attachments.first()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(attachmentIcon(first), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(first.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (hasVerifiedAiSummary && aiLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "AI Summary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = aiLines.first(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        aiLines.drop(1).forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun CardActionBar(
    model: LinkCardUiModel,
    entryType: EntryType,
    actions: LinkCardActions
) {
    val item = model.item
    val isGrid = model.isGridMode
    var menuExpanded by remember { mutableStateOf(false) }
    val btnSize = if (isGrid) 34.dp else 40.dp
    val iconSize = if (isGrid) 16.dp else 19.dp
    val crispTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)

    Spacer(modifier = Modifier.height(if (isGrid) 2.dp else 6.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), thickness = 0.6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isGrid) 2.dp else 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (!item.url.isNullOrBlank()) {
            IconButton(onClick = actions.onOpen, modifier = Modifier.size(btnSize)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open link", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(iconSize))
            }
            IconButton(onClick = actions.onCopyUrl, modifier = Modifier.size(btnSize)) {
                Icon(Icons.Rounded.ContentCopy, "Copy URL", tint = crispTint, modifier = Modifier.size(iconSize - 1.dp))
            }
        } else {
            IconButton(onClick = actions.onClick, modifier = Modifier.size(btnSize)) {
                Icon(Icons.Outlined.EditNote, "Open editor", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(iconSize + 1.dp))
            }
        }

        if (!model.isVaultMode) {
            IconButton(onClick = actions.onTogglePin, modifier = Modifier.size(btnSize)) {
                Icon(
                    imageVector = if (item.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (item.isPinned) "Unpin" else "Pin",
                    tint = if (item.isPinned) MaterialTheme.colorScheme.primary else crispTint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        if (entryType == EntryType.LINK) {
            val chevronAngle by animateFloatAsState(
                targetValue = if (model.isExpanded) 180f else 0f,
                animationSpec = tween(180),
                label = "extendChevron"
            )
            Surface(
                onClick = actions.onToggleExpand,
                shape = CircleShape,
                color = if (model.isExpanded) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (model.isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.size(if (isGrid) 30.dp else 34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (model.isExpanded) "Collapse options" else "Extend options",
                        tint = if (model.isExpanded) MaterialTheme.colorScheme.primary else crispTint,
                        modifier = Modifier.size(18.dp).rotate(chevronAngle)
                    )
                }
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(btnSize)) {
                Icon(Icons.Rounded.MoreVert, "More actions", tint = crispTint, modifier = Modifier.size(iconSize + 1.dp))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (model.isVaultMode) "Unhide / Move to Main" else "Move to Hidden Vault") },
                    leadingIcon = {
                        Icon(if (model.isVaultMode) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null, tint = VaultAccent)
                    },
                    onClick = {
                        menuExpanded = false
                        actions.onMoveVault()
                    }
                )
                if (isGrid && entryType == EntryType.LINK) {
                    DropdownMenuItem(
                        text = { Text(if (model.isRetrying) "Fetching..." else "Retry thumbnail") },
                        enabled = !model.isRetrying,
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                        onClick = {
                            menuExpanded = false
                            actions.onRetryFetch()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            if (isGrid) Icons.Rounded.DeleteOutline else Icons.Outlined.DeleteOutline,
                            null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        actions.onDelete()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedLinkPanel(
    model: LinkCardUiModel,
    actions: LinkCardActions
) {
    val item = model.item
    var activeTab by rememberSaveable(item.id) { mutableIntStateOf(0) } // 0 = My Note, 1 = AI Notes
    var noteDraft by rememberSaveable(item.id, item.note) { mutableStateOf(item.note) }
    var aiDraft by rememberSaveable(item.id, item.aiNotes) { mutableStateOf(item.aiNotes.orEmpty()) }
    val savedDate = remember(item.createdAt) { DateTimeFormatter.formatTimestamp(item.createdAt) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.42f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.75.dp)

        val showAiTab = (item.hasAiContext && !item.aiNotes.isNullOrBlank()) || aiDraft.isNotBlank()
        // Inline My Note | AI Summary switcher (hides AI tab if link has no real context)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = activeTab == 0 || !showAiTab,
                onClick = { activeTab = 0 },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, modifier = Modifier.size(14.dp)) },
                label = {
                    Text(
                        text = "My Note",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.height(32.dp)
            )
            if (showAiTab) {
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(14.dp)) },
                    label = {
                        Text(
                            text = "AI Summary",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.height(32.dp)
                )
            }
        }

        if (activeTab == 0 || !showAiTab) {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                placeholder = { Text("Jot a quick note inside this link...", style = MaterialTheme.typography.bodySmall) },
                minLines = 2,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodySmall,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    enabled = noteDraft != item.note,
                    shape = RoundedCornerShape(50),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    ),
                    onClick = { actions.onSaveInlineNote(noteDraft) },
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.Save, null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Save Note", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }
        } else {
            OutlinedTextField(
                value = aiDraft,
                onValueChange = { aiDraft = it },
                placeholder = { Text("Editable AI summary...", style = MaterialTheme.typography.bodySmall) },
                minLines = 3,
                maxLines = 7,
                textStyle = MaterialTheme.typography.bodySmall,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    enabled = !model.isGeneratingAi,
                    shape = RoundedCornerShape(50),
                    onClick = actions.onGenerateAiNotes,
                    modifier = Modifier.height(34.dp)
                ) {
                    if (model.isGeneratingAi) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Summarizing...", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Regenerate", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }
                if (aiDraft.trim() != item.aiNotes.orEmpty().trim()) {
                    OutlinedButton(
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                        onClick = { actions.onSaveInlineAiNotes(aiDraft) },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Save Summary", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (!item.url.isNullOrBlank()) {
            Text(
                text = item.url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = actions.onOpen)
            )
        }
        Text(
            text = "Saved $savedDate",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssistChip(
                onClick = actions.onMoveVault,
                leadingIcon = { Icon(if (model.isVaultMode) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null, tint = VaultAccent, modifier = Modifier.size(14.dp)) },
                label = { Text(if (model.isVaultMode) "Unhide" else "Vault", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(32.dp)
            )
            AssistChip(
                enabled = !model.isRetrying,
                onClick = actions.onRetryFetch,
                leadingIcon = {
                    if (model.isRetrying) CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                    else Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(14.dp))
                },
                label = { Text("Retry HD", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(32.dp)
            )
            AssistChip(
                onClick = actions.onOpenFullView,
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp)) },
                label = { Text("Full View", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(32.dp)
            )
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
    Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.16f)) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(entryType.label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChecklistPreviewRow(item: ChecklistItem, onToggle: () -> Unit) {
    val textAlpha by animateFloatAsState(targetValue = if (item.isChecked) 0.55f else 1f, label = "checkAlpha")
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
            contentDescription = null,
            tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp)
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
private fun BoxScope.CardOverlays(
    isPinned: Boolean,
    hasReminder: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    isGridMode: Boolean
) {
    if (inSelectionMode) {
        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            shape = CircleShape,
            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.5f)
        ) {
            Icon(Icons.Rounded.CheckCircle, "Selected", tint = Color.White, modifier = Modifier.padding(3.dp).size(20.dp))
        }
    }
    if ((isPinned || hasReminder) && !inSelectionMode) {
        Row(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (hasReminder) {
                Surface(shape = CircleShape, color = Color(0xCC0B0D14)) {
                    Icon(Icons.Rounded.Alarm, "Reminder set", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(5.dp).size(if (isGridMode) 12.dp else 13.dp))
                }
            }
            if (isPinned) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, shadowElevation = 2.dp) {
                    Icon(Icons.Rounded.PushPin, "Pinned", tint = Color.White, modifier = Modifier.padding(5.dp).size(if (isGridMode) 12.dp else 13.dp))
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
