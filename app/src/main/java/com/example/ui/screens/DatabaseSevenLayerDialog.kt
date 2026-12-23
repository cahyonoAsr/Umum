package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.SevenLayerHealthReport
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.SecurityNavy
import com.example.util.ArchiveFileManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DatabaseSevenLayerDialog(
    report: SevenLayerHealthReport,
    pendingSyncCount: Int,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onCleanCache: () -> Unit,
    onDismiss: () -> Unit
) {
    val lastSyncLabel = if (report.l3LastSyncMs > 0L) {
        SimpleDateFormat("dd MMM, HH:mm:ss", Locale.forLanguageTag("id-ID")).format(Date(report.l3LastSyncMs))
    } else {
        "Menunggu sinkronisasi pertama"
    }
    val dbSizeLabel = ArchiveFileManager.formatFileSize(report.l2DbSizeBytes).ifBlank { "< 1 KB" }
    val mediaSizeLabel = ArchiveFileManager.formatFileSize(report.l5MediaCacheBytes).ifBlank { "0 KB" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(16.dp)
                .heightIn(max = 680.dp)
                .testTag("seven_layer_db_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(SecurityNavy, Color(0xFF1E3A5F), MedicalTeal)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mesin Database 7 Lapis",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Arsitektur Lokal-Utama • Cepat, Ringan & Stabil",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                    }
                }

                // Scrollable 7 Layers List
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LayerStatusCard(
                        layerNumber = 1,
                        title = "Memori Cepat L1 (RAM Hot Cache)",
                        detail = "${report.l1RamEntries} entri siap tampil • ${report.l1RamHits}x akses instan (<1 md)",
                        icon = Icons.Filled.Memory,
                        accent = MedicalTeal
                    )
                    LayerStatusCard(
                        layerNumber = 2,
                        title = "Database SQLite Lokal (Room + WAL)",
                        detail = "${report.l2TotalRows} rekaman terindeks (SOP ${report.l2PocketBookRows}, Alarm ${report.l2FireAlarmRows}, Arsip ${report.l2ArchiveRows}, TTD ${report.l2SignatureRows}, Unit ${report.l2UnitRows}) • $dbSizeLabel",
                        icon = Icons.Filled.Storage,
                        accent = SecurityNavy
                    )
                    LayerStatusCard(
                        layerNumber = 3,
                        title = "Checkpoint & Metadata (DataStore)",
                        detail = "Sinkron: $lastSyncLabel • ${report.l3TotalSyncEvents} siklus${if (report.l3LastSyncedModule.isNotBlank()) " (${report.l3LastSyncedModule})" else ""}",
                        icon = Icons.Filled.Speed,
                        accent = Color(0xFF0284C7)
                    )
                    LayerStatusCard(
                        layerNumber = 4,
                        title = "Jurnal Transaksi (Write-Ahead Log)",
                        detail = "${pendingSyncCount.coerceAtLeast(report.l4PendingTransactions)} tertunda • ${report.l4CompletedTransactions} transaksi tercatat aman",
                        icon = Icons.Filled.SyncAlt,
                        accent = Color(0xFF7C3AED)
                    )
                    LayerStatusCard(
                        layerNumber = 5,
                        title = "Cache Media Disk Atomik (LRU 120 MB)",
                        detail = "${report.l5CachedMediaFiles} foto/dokumen asli lokal • $mediaSizeLabel terpakai",
                        icon = Icons.Filled.SdStorage,
                        accent = Color(0xFFD97706)
                    )
                    LayerStatusCard(
                        layerNumber = 6,
                        title = "Cache Persisten SDK Offline (100 MB)",
                        detail = if (report.l6PersistentCacheConfigured) {
                            "Aktif • Baca & antre mutasi tetap jalan tanpa sinyal"
                        } else {
                            "Mode standar aktif"
                        },
                        icon = Icons.Filled.OfflinePin,
                        accent = Color(0xFF059669)
                    )
                    LayerStatusCard(
                        layerNumber = 7,
                        title = "Sinkron Cloud Real-Time & Keamanan",
                        detail = "Terhubung ke Cloud RSMPP • Aturan isolasi unit & integritas aktif",
                        icon = Icons.Filled.CloudDone,
                        accent = MedicalTeal
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("seven_layer_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Perbarui")
                    }
                    Button(
                        onClick = onCleanCache,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = SecurityNavy),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("seven_layer_clean_cache_button")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bersihkan Cache")
                    }
                }
            }
        }
    }
}

@Composable
private fun LayerStatusCard(
    layerNumber: Int,
    title: String,
    detail: String,
    icon: ImageVector,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "L$layerNumber",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
