package com.example.linkpad.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.preferences.AccentPalette
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.AppearancePreferences
import com.example.linkpad.data.preferences.CardStyle
import com.example.linkpad.data.preferences.CornerRoundness
import com.example.linkpad.data.preferences.GridDensity
import com.example.linkpad.data.preferences.TextSizeScale
import com.example.linkpad.data.preferences.ThemeMode
import com.example.linkpad.data.preferences.ThumbnailStyle
import com.example.linkpad.data.preferences.WorkspaceMode
import com.example.linkpad.ui.components.CrispIconButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceStudioScreen(
    appearancePreferences: AppearancePreferences,
    onBack: () -> Unit
) {
    val config by appearancePreferences.configFlow.collectAsStateWithLifecycle(initialValue = AppearanceConfig())
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        CrispIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack
                        )
                    }
                },
                title = {
                    Text(
                        text = "Appearance & Theme",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // PINNED Live Interactive Preview at the top
            LiveAppearancePreview(
                config = config,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                thickness = 0.75.dp,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Cleanly spaced customization controls
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Workspace Layout
                StudioSectionCard(title = "Workspace Layout", subtitle = "Choose how Links and Notes appear on Home") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkspaceMode.entries.forEach { mode ->
                            val selected = config.workspaceMode == mode
                            Surface(
                                onClick = { scope.launch { appearancePreferences.setWorkspaceMode(mode) } },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Theme Mode
                StudioSectionCard(title = "Theme Mode", subtitle = "Applies instantly across the whole app") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            StudioFilterChip(
                                selected = config.themeMode == mode,
                                label = if (mode == ThemeMode.AMOLED) "AMOLED Black" else mode.label,
                                onClick = { scope.launch { appearancePreferences.setThemeMode(mode) } }
                            )
                        }
                    }
                }

                // 3. Accent Palette
                StudioSectionCard(title = "Accent Palette", subtitle = "Dynamic wallpaper colors or curated accents") {
                    LazyRow(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(AccentPalette.entries) { palette ->
                            val selected = config.accentPalette == palette
                            val ringWidth by animateDpAsState(
                                targetValue = if (selected) 3.dp else 1.dp,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                                label = "swatchRing"
                            )
                            val ringColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                label = "swatchRingColor"
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .border(ringWidth, ringColor, CircleShape)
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
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = palette.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // 4. Card & Media Style
                StudioSectionCard(title = "Card & Media Style", subtitle = "Tune density, ratio, corners & text scale") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SubLabel("Card Style")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CardStyle.entries.forEach { style ->
                                StudioFilterChip(
                                    selected = config.cardStyle == style,
                                    label = style.label,
                                    onClick = { scope.launch { appearancePreferences.setCardStyle(style) } }
                                )
                            }
                        }

                        SubLabel("Thumbnail Ratio")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ThumbnailStyle.entries.forEach { style ->
                                StudioFilterChip(
                                    selected = config.thumbnailStyle == style,
                                    label = style.label,
                                    onClick = { scope.launch { appearancePreferences.setThumbnailStyle(style) } }
                                )
                            }
                        }

                        SubLabel("Corner Roundness")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CornerRoundness.entries.forEach { roundness ->
                                StudioFilterChip(
                                    selected = config.cornerRoundness == roundness,
                                    label = roundness.label,
                                    onClick = { scope.launch { appearancePreferences.setCornerRoundness(roundness) } }
                                )
                            }
                        }

                        SubLabel("Grid Columns")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GridDensity.entries.forEach { density ->
                                StudioFilterChip(
                                    selected = config.gridDensity == density,
                                    label = "${density.label} Grid",
                                    onClick = { scope.launch { appearancePreferences.setGridDensity(density) } }
                                )
                            }
                        }

                        SubLabel("Text Scale")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextSizeScale.entries.forEach { scale ->
                                StudioFilterChip(
                                    selected = config.textSizeScale == scale,
                                    label = scale.label,
                                    onClick = { scope.launch { appearancePreferences.setTextSizeScale(scale) } }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun LiveAppearancePreview(
    config: AppearanceConfig,
    modifier: Modifier = Modifier
) {
    val cardRadius = config.cornerRoundness.radius
    val cardColor = when (config.cardStyle) {
        CardStyle.FLAT -> MaterialTheme.colorScheme.background
        CardStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surface
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${config.themeMode.label} • ${config.workspaceMode.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Mini Link card
            Surface(
                shape = RoundedCornerShape(cardRadius),
                color = cardColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = if (config.cardStyle == CardStyle.ELEVATED) 4.dp else 0.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleFilled,
                            contentDescription = null,
                            tint = Color(0xFFFF0033),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "YouTube",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Crisp HD Link Card",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Updated live as you style",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Mini Note card
            Surface(
                shape = RoundedCornerShape(cardRadius),
                color = cardColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                tonalElevation = if (config.cardStyle == CardStyle.ELEVATED) 4.dp else 0.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Note",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Quick Ideas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "High-contrast readable text",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // High-contrast button preview row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {},
                shape = RoundedCornerShape((cardRadius - 2.dp).coerceAtLeast(8.dp)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Text("Primary", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = {},
                shape = RoundedCornerShape((cardRadius - 2.dp).coerceAtLeast(8.dp)),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Text("Secondary", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun StudioFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
            selectedBorderWidth = 1.4.dp
        )
    )
}

@Composable
private fun SubLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}
