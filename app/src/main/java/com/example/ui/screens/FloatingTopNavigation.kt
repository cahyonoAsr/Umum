package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber

internal data class NavTabUiItem(
    val id: String,
    val labelRes: Int,
    val icon: ImageVector,
    val badgeCount: Int? = null
)

private data class WorkspaceMenuItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun FloatingTopNavBar(
    brandTitle: String,
    activeTabLabel: String,
    isFireAlarmActive: Boolean,
    pendingSyncCount: Int,
    isMenuOpen: Boolean,
    showIncidentBell: Boolean = false,
    unreadIncidentCount: Int = 0,
    onIncidentBellClick: () -> Unit = {},
    onTitleClick: () -> Unit,
    onStatusClick: () -> Unit,
    onQuickOcrClick: () -> Unit,
    onToggleMenu: () -> Unit,
    onMeasuredHeightPx: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pillSurfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    val pillBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    val isSyncing = pendingSyncCount > 0
    val statusContainerColor = when {
        isSyncing -> PatrolAmber.copy(alpha = 0.16f)
        isFireAlarmActive -> FireCrimson.copy(alpha = 0.12f)
        else -> MedicalTeal.copy(alpha = 0.14f)
    }
    val statusContentColor = when {
        isSyncing -> PatrolAmber
        isFireAlarmActive -> FireCrimson
        else -> MedicalTeal
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasuredHeightPx(it.height) }
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = pillSurfaceColor,
            tonalElevation = 4.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, pillBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .testTag("floating_top_nav_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Brand / Active Menu Title on Left
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onTitleClick)
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = brandTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTabLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFireAlarmActive) FireCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Online / Sync Status Pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = statusContainerColor,
                    onClick = onStatusClick,
                    modifier = Modifier.testTag("floating_top_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isSyncing) Icons.Filled.CloudSync else Icons.Filled.CloudDone,
                            contentDescription = "Status Sinkronisasi",
                            tint = statusContentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSyncing) "Sinkron" else "Online",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusContentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Quick AI OCR Pill (similar to quick tool pill in reference screenshot)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    onClick = onQuickOcrClick,
                    modifier = Modifier.testTag("quick_offline_ocr_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = "AI Pembaca Teks Offline",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "OCR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Incoming Incident Notification Bell (Exclusive to saputragadel@gmail.com)
                if (showIncidentBell) {
                    IconButton(
                        onClick = onIncidentBellClick,
                        modifier = Modifier.testTag("floating_incident_bell_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Surface(
                                shape = CircleShape,
                                color = if (unreadIncidentCount > 0) {
                                    FireCrimson.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (unreadIncidentCount > 0) FireCrimson.copy(alpha = 0.45f) else pillBorderColor
                                ),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (unreadIncidentCount > 0) {
                                            Icons.Filled.NotificationsActive
                                        } else {
                                            Icons.Filled.Notifications
                                        },
                                        contentDescription = "Notifikasi Laporan Kejadian",
                                        tint = if (unreadIncidentCount > 0) {
                                            FireCrimson
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            if (unreadIncidentCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = FireCrimson,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = if (unreadIncidentCount > 99) "99+" else unreadIncidentCount.toString(),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Circular 4-Grid Bento Menu Trigger (circled in reference screenshot)
                IconButton(
                    onClick = onToggleMenu,
                    modifier = Modifier.testTag("floating_bento_menu_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isMenuOpen) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(1.dp, pillBorderColor),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.GridView,
                                contentDescription = "Buka Menu Navigasi",
                                tint = if (isMenuOpen) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FloatingBentoNavOverlay(
    visible: Boolean,
    brandTitle: String,
    roleUnitSubtitle: String,
    navItems: List<NavTabUiItem>,
    selectedTabId: String,
    isDarkMode: Boolean,
    onSelectTab: (String) -> Unit,
    onQuickOcrClick: () -> Unit,
    onDatabaseHealthClick: () -> Unit,
    onAccountClick: () -> Unit,
    onResetDefaultHome: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = visible) {
        onDismiss()
    }

    var menuSearchQuery by remember(visible) { mutableStateOf("") }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(190, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(150, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(200)) +
                    slideInVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 6 } +
                    scaleIn(
                        initialScale = 0.94f,
                        transformOrigin = TransformOrigin(0.85f, 0.0f),
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ),
                exit = fadeOut(tween(150)) +
                    slideOutVertically(tween(160)) { -it / 10 } +
                    scaleOut(
                        targetScale = 0.95f,
                        transformOrigin = TransformOrigin(0.85f, 0.0f),
                        animationSpec = tween(160)
                    )
            ) {
                val cardBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
                val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("floating_bento_menu_overlay"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Floating Top Identity Card
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = cardBg,
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MedicalTeal,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = brandTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = roleUnitSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("bento_menu_close_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = "Tutup Menu",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Main Navigation & Workspace Card (scrollable)
                    val workspaceItems = remember {
                        listOf(
                            WorkspaceMenuItem(
                                id = "ws_ocr",
                                title = "AI Pembaca Teks (Offline)",
                                icon = Icons.Filled.DocumentScanner,
                                onClick = {
                                    onDismiss()
                                    onQuickOcrClick()
                                }
                            ),
                            WorkspaceMenuItem(
                                id = "ws_db",
                                title = "Database 7 Lapis & Cache",
                                icon = Icons.Filled.Layers,
                                onClick = {
                                    onDismiss()
                                    onDatabaseHealthClick()
                                }
                            ),
                            WorkspaceMenuItem(
                                id = "ws_account",
                                title = "Akun & Pengaturan",
                                icon = Icons.Filled.AccountCircle,
                                onClick = {
                                    onDismiss()
                                    onAccountClick()
                                }
                            ),
                            WorkspaceMenuItem(
                                id = "ws_reset_home",
                                title = "Kembali ke Default Tampilan",
                                icon = Icons.Filled.Refresh,
                                onClick = {
                                    onDismiss()
                                    onResetDefaultHome()
                                }
                            )
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = cardBg,
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Search Bar Pill ("Cari menu...")
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (menuSearchQuery.isEmpty()) {
                                            Text(
                                                text = "Cari menu...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                            )
                                        }
                                        BasicTextField(
                                            value = menuSearchQuery,
                                            onValueChange = { menuSearchQuery = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("bento_menu_search_input")
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "RS",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            val q = menuSearchQuery.trim().lowercase()
                            val filteredNavItems = navItems.map { item ->
                                item to stringResource(item.labelRes)
                            }.filter { (_, label) ->
                                q.isEmpty() || label.lowercase().contains(q)
                            }
                            val filteredWorkspace = workspaceItems.filter { item ->
                                q.isEmpty() || item.title.lowercase().contains(q)
                            }

                            if (filteredNavItems.isNotEmpty()) {
                                Text(
                                    text = "UTAMA",
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 1.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                                filteredNavItems.forEach { (item, label) ->
                                    val selected = item.id == selectedTabId
                                    BentoMenuRow(
                                        title = label,
                                        icon = item.icon,
                                        selected = selected,
                                        badgeCount = item.badgeCount,
                                        onClick = {
                                            onDismiss()
                                            onSelectTab(item.id)
                                        },
                                        modifier = Modifier.testTag("bento_nav_item_${item.id.lowercase()}")
                                    )
                                }
                            }

                            if (filteredWorkspace.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "WORKSPACE",
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 1.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                                filteredWorkspace.forEach { ws ->
                                    BentoMenuRow(
                                        title = ws.title,
                                        icon = ws.icon,
                                        selected = false,
                                        badgeCount = null,
                                        onClick = ws.onClick,
                                        modifier = Modifier.testTag("bento_${ws.id}")
                                    )
                                }
                            }

                            if (filteredNavItems.isEmpty() && filteredWorkspace.isEmpty()) {
                                Text(
                                    text = "Menu tidak ditemukan untuk \"$menuSearchQuery\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    // 3. Bottom Floating Dark Mode Toggle Card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = cardBg,
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleDarkMode(!isDarkMode) }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Mode Malam",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = isDarkMode,
                                onCheckedChange = onToggleDarkMode,
                                modifier = Modifier.testTag("bento_dark_mode_switch")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoMenuRow(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            Color.Transparent
        },
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        } else {
            null
        },
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MedicalTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            when {
                selected -> {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MedicalTeal)
                    )
                }

                badgeCount != null -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = badgeCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
