package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.update.PlayUpdateState
import com.example.data.web.WebAccountSession
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SurfaceLow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementSheet(
    bookmarkCount: Int,
    historyCount: Int,
    localHistoryCount: Int,
    activeDomain: String,
    incognitoMode: Boolean,
    webSession: WebAccountSession = WebAccountSession(),
    onDismiss: () -> Unit,
    onToggleIncognito: (Boolean) -> Unit,
    onOpenWebAuth: () -> Unit,
    onLogoutAccount: () -> Unit,
    onRetrySync: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDomainSheet: () -> Unit,
    onClearAllHistory: () -> Unit,
    playUpdateState: PlayUpdateState = PlayUpdateState.Idle,
    onCheckPlayUpdate: () -> Unit = {},
    onStartPlayUpdate: () -> Unit = {},
    onCompletePlayUpdate: () -> Unit = {},
    onOpenPlayLibrary: () -> Unit = {}
) {
    var confirmClearHistory by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Tài khoản, Ẩn danh & Cập nhật",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // 1. Unified Account Card (Single Google/Web Account)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (webSession.isConnected) EmeraldSub.copy(alpha = 0.6f) else AmberPrimary.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (webSession.isConnected && webSession.avatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = webSession.avatarUrl,
                                contentDescription = webSession.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (webSession.isConnected) EmeraldContainer else AmberPrimary.copy(0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (webSession.isConnected) Icons.Rounded.Language else Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = if (webSession.isConnected) EmeraldSub else AmberPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (webSession.isConnected) {
                                    webSession.username.ifBlank { "Tài khoản hoathinh3d.si" }
                                } else {
                                    "Chưa đăng nhập tài khoản"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (webSession.isConnected) {
                                    if (incognitoMode) {
                                        "Đã kết nối • Đang tạm dừng gửi lịch sử vì bật ẩn danh"
                                    } else {
                                        "Đồng bộ 2 chiều lịch sử & theo dõi với hoathinh3d.si"
                                    }
                                } else {
                                    "Đăng nhập bằng Google (chung với web) để đồng bộ 2 chiều"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        StatusBadge(
                            text = if (webSession.isConnected) "Đã nối" else "Trên máy",
                            containerColor = if (webSession.isConnected) EmeraldContainer else AmberPrimary.copy(0.16f),
                            contentColor = if (webSession.isConnected) EmeraldSub else AmberPrimary
                        )
                    }

                    if (webSession.isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onRetrySync()
                                    onDismiss()
                                },
                                border = BorderStroke(1.dp, EmeraldSub.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_web_refresh_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, tint = EmeraldSub, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Đồng bộ ngay", color = EmeraldSub, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    onLogoutAccount()
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("sheet_account_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Đăng xuất", maxLines = 1)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenWebAuth()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sheet_connect_web_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Đăng nhập bằng Google / Web", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Interactive Incognito Mode Switch Card
            Surface(
                onClick = { onToggleIncognito(!incognitoMode) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (incognitoMode) AmberPrimary.copy(alpha = 0.75f) else GlassBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_incognito_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (incognitoMode) AmberPrimary.copy(0.2f) else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Chế độ xem ẩn danh",
                            tint = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Chế độ xem ẩn danh",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (incognitoMode) {
                                "Đang bật • Lịch sử chỉ lưu trên máy ($localHistoryCount phim), không gửi lên web"
                            } else {
                                "Bật để lưu lịch sử xem riêng trên máy, không gửi lên tài khoản web"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = incognitoMode,
                        onCheckedChange = onToggleIncognito,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = AmberPrimary
                        ),
                        modifier = Modifier.testTag("sheet_incognito_switch")
                    )
                }
            }

            // 3. Quick Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccountStatBox(
                    icon = Icons.Rounded.Bookmark,
                    label = "Theo dõi",
                    value = "$bookmarkCount phim",
                    modifier = Modifier.weight(1f)
                )
                AccountStatBox(
                    icon = Icons.Rounded.History,
                    label = if (incognitoMode) "Ẩn danh" else "Lịch sử",
                    value = "$historyCount phim",
                    modifier = Modifier.weight(1f)
                )
                AccountStatBox(
                    icon = when {
                        incognitoMode -> Icons.Rounded.VisibilityOff
                        webSession.isConnected -> Icons.Rounded.Language
                        else -> Icons.Rounded.PhoneAndroid
                    },
                    label = "Chế độ",
                    value = when {
                        incognitoMode -> "Ẩn danh"
                        webSession.isConnected -> "Web 2 chiều"
                        else -> "Trên máy"
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. Local History Backup + Quick Actions
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    AccountActionRow(
                        icon = Icons.Rounded.Download,
                        title = "Xuất file sao lưu lịch sử (.json)",
                        subtitle = "Lưu $localHistoryCount lịch sử trên máy để không mất khi cài lại app",
                        onClick = {
                            onDismiss()
                            onExportBackup()
                        },
                        testTag = "sheet_export_backup_row"
                    )
                    AccountActionRow(
                        icon = Icons.Rounded.UploadFile,
                        title = "Khôi phục lịch sử từ file (.json)",
                        subtitle = "Gộp lại lịch sử xem & theo dõi từ file đã sao lưu",
                        onClick = {
                            onDismiss()
                            onImportBackup()
                        },
                        testTag = "sheet_import_backup_row"
                    )
                    AccountActionRow(
                        icon = Icons.Rounded.Settings,
                        title = "Mở Tủ phim & Cài đặt",
                        subtitle = "Quản lý phim theo dõi, lịch sử và trình phát",
                        onClick = {
                            onDismiss()
                            onOpenLibrary()
                        },
                        testTag = "sheet_account_library_row"
                    )
                    AccountActionRow(
                        icon = Icons.Rounded.Language,
                        title = "Nguồn phim hiện tại",
                        subtitle = activeDomain,
                        onClick = {
                            onDismiss()
                            onOpenDomainSheet()
                        },
                        testTag = "sheet_account_domain_row"
                    )
                    AccountActionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        title = "Xóa toàn bộ lịch sử xem",
                        subtitle = when {
                            incognitoMode -> "Chỉ xóa lịch sử ẩn danh đang lưu trên máy"
                            webSession.isConnected -> "Xóa lịch sử xem trực tiếp trên hoathinh3d.si"
                            else -> "Xóa tiến độ lưu trên máy này"
                        },
                        tintError = true,
                        onClick = { confirmClearHistory = true },
                        testTag = "sheet_account_clear_history_row"
                    )
                }
            }

            // 5. Google Play Personal Library & In-App Update Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Phiên bản v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        val statusLabel = when (playUpdateState) {
                            is PlayUpdateState.Checking -> "Đang kiểm tra..."
                            is PlayUpdateState.Available -> "Có bản mới #${playUpdateState.availableVersionCode}"
                            is PlayUpdateState.Downloading -> "Đang tải..."
                            is PlayUpdateState.ReadyToInstall -> "Sẵn sàng cài"
                            is PlayUpdateState.UpToDate -> "Mới nhất"
                            else -> "Play Library"
                        }
                        StatusBadge(
                            text = statusLabel,
                            containerColor = AmberPrimary.copy(alpha = 0.16f),
                            contentColor = AmberPrimary
                        )
                    }
                    if (playUpdateState is PlayUpdateState.Unavailable) {
                        Text(
                            text = playUpdateState.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (playUpdateState) {
                            is PlayUpdateState.Available -> {
                                Button(
                                    onClick = onStartPlayUpdate,
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sheet_play_start_update")
                                ) {
                                    Text("Cập nhật ngay", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            is PlayUpdateState.ReadyToInstall -> {
                                Button(
                                    onClick = onCompletePlayUpdate,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSub),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sheet_play_install_update")
                                ) {
                                    Text("Khởi động lại để cài", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            else -> {
                                OutlinedButton(
                                    onClick = onCheckPlayUpdate,
                                    enabled = playUpdateState !is PlayUpdateState.Checking && playUpdateState !is PlayUpdateState.Downloading,
                                    border = BorderStroke(1.dp, GlassBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sheet_play_check_update")
                                ) {
                                    Text("Kiểm tra bản mới", maxLines = 1)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenPlayLibrary,
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sheet_open_play_library")
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Google Play", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Xóa toàn bộ lịch sử?") },
            text = {
                Text(
                    when {
                        incognitoMode -> "Thao tác này chỉ xóa toàn bộ lịch sử ẩn danh đang lưu trên máy, không ảnh hưởng lịch sử tài khoản web."
                        webSession.isConnected -> "Thao tác này sẽ xóa toàn bộ lịch sử xem trực tiếp trên tài khoản hoathinh3d.si."
                        else -> "Thao tác này sẽ xóa toàn bộ lịch sử xem đang lưu trên thiết bị này."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearHistory = false
                        onClearAllHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Xóa hết")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun AccountStatBox(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AccountActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tintError: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (tintError) MaterialTheme.colorScheme.error else AmberPrimary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (tintError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
