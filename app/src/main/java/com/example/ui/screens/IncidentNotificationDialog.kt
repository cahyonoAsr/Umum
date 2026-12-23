package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SecurityArchive
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy
import com.example.util.ArchiveFileManager

private enum class IncidentNotificationFilter {
    NEEDS_ACTION,
    UNREAD,
    ALL_INCIDENTS
}

@Composable
fun IncidentNotificationBanner(
    unreadCount: Int,
    unconfirmedCount: Int,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalAttention = maxOf(unreadCount, unconfirmedCount)
    if (totalAttention <= 0) return

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = FireCrimson.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, FireCrimson.copy(alpha = 0.38f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenNotifications)
            .testTag("admin_incident_notification_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(FireCrimson.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = FireCrimson,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Laporan Kejadian Masuk",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = FireCrimson
                )
                Text(
                    text = "$unreadCount Belum Dibaca • $unconfirmedCount Menunggu Konfirmasi Admin",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Button(
                onClick = onOpenNotifications,
                colors = ButtonDefaults.buttonColors(containerColor = FireCrimson),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("open_incident_notifications_button")
            ) {
                Text("Tinjau", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun IncidentNotificationDialog(
    incidentReports: List<SecurityArchive>,
    isBusy: Boolean,
    onMarkRead: (SecurityArchive, Boolean) -> Unit,
    onConfirm: (SecurityArchive) -> Unit,
    onOpenDetail: (SecurityArchive) -> Unit,
    onEdit: (SecurityArchive) -> Unit = {},
    onDelete: (SecurityArchive) -> Unit = {},
    onShareWhatsApp: (SecurityArchive) -> Unit = {},
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf(IncidentNotificationFilter.NEEDS_ACTION) }

    val unreadCount = remember(incidentReports) { incidentReports.count { !it.readByAdmin } }
    val unconfirmedCount = remember(incidentReports) { incidentReports.count { !it.adminConfirmed } }

    val displayedItems = remember(incidentReports, filter) {
        when (filter) {
            IncidentNotificationFilter.NEEDS_ACTION -> incidentReports.filter { !it.readByAdmin || !it.adminConfirmed }
            IncidentNotificationFilter.UNREAD -> incidentReports.filter { !it.readByAdmin }
            IncidentNotificationFilter.ALL_INCIDENTS -> incidentReports
        }
    }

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
                .widthIn(max = 620.dp)
                .padding(16.dp)
                .heightIn(max = 680.dp)
                .testTag("incident_notification_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SecurityNavy)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = Color(0xFF5EEAD4),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notifikasi Laporan Kejadian",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "$unreadCount Belum Dibaca • $unconfirmedCount Belum Dikonfirmasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF5EEAD4)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                // Filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter == IncidentNotificationFilter.NEEDS_ACTION,
                        onClick = { filter = IncidentNotificationFilter.NEEDS_ACTION },
                        label = { Text("Perlu Konfirmasi (${incidentReports.count { !it.readByAdmin || !it.adminConfirmed }})") }
                    )
                    FilterChip(
                        selected = filter == IncidentNotificationFilter.UNREAD,
                        onClick = { filter = IncidentNotificationFilter.UNREAD },
                        label = { Text("Belum Dibaca ($unreadCount)") }
                    )
                    FilterChip(
                        selected = filter == IncidentNotificationFilter.ALL_INCIDENTS,
                        onClick = { filter = IncidentNotificationFilter.ALL_INCIDENTS },
                        label = { Text("Semua (${incidentReports.size})") }
                    )
                }

                if (displayedItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Semua Laporan Sudah Ditinjau & Dikonfirmasi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tidak ada laporan kejadian yang menunggu konfirmasi pada filter ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(displayedItems, key = { it.id }) { report ->
                            IncidentNotificationCard(
                                report = report,
                                isBusy = isBusy,
                                onMarkRead = { isRead -> onMarkRead(report, isRead) },
                                onConfirm = { onConfirm(report) },
                                onOpenDetail = { onOpenDetail(report) },
                                onEdit = { onEdit(report) },
                                onDelete = { onDelete(report) },
                                onShareWhatsApp = { onShareWhatsApp(report) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}

@Composable
private fun IncidentNotificationCard(
    report: SecurityArchive,
    isBusy: Boolean,
    onMarkRead: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    val readColor = if (report.readByAdmin) MedicalTeal else FireCrimson
    val confirmColor = if (report.adminConfirmed) Color(0xFF15803D) else PatrolAmber

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!report.readByAdmin) {
                FireCrimson.copy(alpha = 0.05f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (!report.readByAdmin) {
                FireCrimson.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incident_notif_card_${report.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Read / Confirmation Status Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = readColor.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (report.readByAdmin) Icons.Filled.MarkEmailRead else Icons.Filled.MarkEmailUnread,
                            contentDescription = null,
                            tint = readColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (report.readByAdmin) "Sudah Dibaca" else "Belum Dibaca",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = readColor
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = confirmColor.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (report.adminConfirmed) Icons.Filled.DoneAll else Icons.Filled.ReportProblem,
                            contentDescription = null,
                            tint = confirmColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (report.adminConfirmed) "Sudah Dikonfirmasi" else "Menunggu Konfirmasi",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = confirmColor
                        )
                    }
                }
            }

            Text(
                text = report.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val dateLabel = ArchiveFileManager.formatIndonesianDate(report.eventDate)
            val timePart = if (report.eventTime.isNotBlank()) " • ${report.eventTime}" else ""
            val locPart = if (report.location.isNotBlank()) " • ${report.location}" else ""
            Text(
                text = "$dateLabel$timePart$locPart",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val reporterText = buildString {
                append("Pelapor: ")
                append(report.officerName.ifBlank { report.reporterEmail.ifBlank { report.updatedBy } })
                if (report.reporterUnitName.isNotBlank()) append(" (${report.reporterUnitName})")
                if (report.reporterEmail.isNotBlank()) append(" • ${report.reporterEmail}")
            }
            Text(
                text = reporterText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )

            if (report.plainDescription.isNotBlank()) {
                Text(
                    text = report.plainDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenDetail,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lihat", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { onMarkRead(!report.readByAdmin) },
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("toggle_read_button_${report.id}")
                ) {
                    Icon(
                        imageVector = if (report.readByAdmin) Icons.Filled.MarkEmailUnread else Icons.Filled.MarkEmailRead,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (report.readByAdmin) "Belum Dibaca" else "Tandai Dibaca",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (report.adminConfirmed) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF15803D).copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Terkonfirmasi",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF15803D)
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onConfirm,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("confirm_incident_button_${report.id}")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Konfirmasi", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Admin Quick Actions: Share WhatsApp, Edit, Hapus
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onShareWhatsApp,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF16A34A),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("notif_share_wa_${report.id}")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share WA", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEdit,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("notif_edit_${report.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("notif_delete_${report.id}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hapus", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}
