package com.example.linkpad.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.preferences.AccentPalette
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.AppearancePreferences
import com.example.linkpad.data.preferences.CardStyle
import com.example.linkpad.data.preferences.CornerRoundness
import com.example.linkpad.data.preferences.GridDensity
import com.example.linkpad.data.preferences.TextSizeScale
import com.example.linkpad.data.preferences.ThemeMode
import com.example.linkpad.data.preferences.ThumbnailStyle
import com.example.linkpad.ui.components.LinkNoteCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceStudioScreen(
    appearancePreferences: AppearancePreferences,
    onBack: () -> Unit
) {
    val config by appearancePreferences.configFlow.collectAsStateWithLifecycle(initialValue = AppearanceConfig())
    val scope = rememberCoroutineScope()

    val previewNote = remember {
        LinkNoteEntity(
            id = -1L,
            entryType = EntryType.LINK.storageKey,
            url = "https://youtube.com/watch?v=dQw4w9WgXcQ",
            title = "Live Preview: Crisp HD LinkPad Card",
            note = "Changes apply instantly across Main, Detail, Vault & Share Sheet.",
            platform = "YOUTUBE",
            isPinned = true,
            createdAt = System.currentTimeMillis() - 9 * 60_000L
        )
    }
    val previewCollection = remember {
        CollectionEntity(id = -1L, name = "Watch Later", colorHex = "#EF4444", iconName = "play")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Appearance & Theme", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Live instant card preview
            SectionLabel("Live Preview")
            LinkNoteCard(
                item = previewNote,
                collection = previewCollection,
                isRetrying = false,
                isGridMode = false,
                isSelected = false,
                inSelectionMode = false,
                isVaultMode = false,
                onClick = {},
                onLongClick = {},
                onOpen = {},
                onCopyUrl = {},
                onTogglePin = {},
                onMoveVault = {},
                onRetryFetch = {},
                onDelete = {}
            )

            // Theme Mode
            SectionLabel("Theme Mode")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.themeMode == mode,
                        onClick = { scope.launch { appearancePreferences.setThemeMode(mode) } },
                        label = { Text(mode.label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            // Accent Color Palette circular swatches with animated check ring
            SectionLabel("Accent Color")
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(AccentPalette.entries) { palette ->
                    val selected = config.accentPalette == palette
                    val ringWidth by animateDpAsState(
                        targetValue = if (selected) 3.dp else 0.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "swatchRing"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                        label = "swatchBorder"
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(ringWidth, borderColor, CircleShape)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (palette == AccentPalette.DYNAMIC) {
                                        Brush.linearGradient(
                                            listOf(Color(0xFF60A5FA), Color(0xFFA78BFA), Color(0xFF34D399))
                                        )
                                    } else {
                                        Brush.linearGradient(listOf(palette.darkPrimary, palette.lightPrimary))
                                    }
                                )
                                .clickable { scope.launch { appearancePreferences.setAccentPalette(palette) } },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                selected -> Icon(Icons.Rounded.Check, contentDescription = palette.label, tint = Color.White, modifier = Modifier.size(20.dp))
                                palette == AccentPalette.DYNAMIC -> Icon(Icons.Rounded.AutoAwesome, contentDescription = palette.label, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = palette.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            // Card Style
            SectionLabel("Card Style")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.cardStyle == style,
                        onClick = { scope.launch { appearancePreferences.setCardStyle(style) } },
                        label = { Text(style.label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            // Thumbnail Style
            SectionLabel("Thumbnail Style")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThumbnailStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.thumbnailStyle == style,
                        onClick = { scope.launch { appearancePreferences.setThumbnailStyle(style) } },
                        label = { Text(style.label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            // Corner Roundness
            SectionLabel("Corner Roundness")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CornerRoundness.entries.forEach { roundness ->
                    FilterChip(
                        selected = config.cornerRoundness == roundness,
                        onClick = { scope.launch { appearancePreferences.setCornerRoundness(roundness) } },
                        label = { Text(roundness.label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            // Text Size
            SectionLabel("Text Size")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextSizeScale.entries.forEach { scale ->
                    FilterChip(
                        selected = config.textSizeScale == scale,
                        onClick = { scope.launch { appearancePreferences.setTextSizeScale(scale) } },
                        label = { Text(scale.label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            // Grid Density
            SectionLabel("Grid Density")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GridDensity.entries.forEach { density ->
                    FilterChip(
                        selected = config.gridDensity == density,
                        onClick = { scope.launch { appearancePreferences.setGridDensity(density) } },
                        label = { Text("${density.label} Grid") },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}
