package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.local.AppAccentColor
import com.example.data.local.AppVisualStyle
import com.example.data.local.ThemeMode
import com.example.security.BiometricHelper
import com.example.ui.components.DrivePermissionsDialog
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.theme.ArzipkuMotionSpecs
import com.example.ui.theme.ArzipkuStyleTokens
import com.example.ui.theme.ArzipkuStyledCard
import com.example.ui.theme.LocalAppVisualStyle
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.RotatingSyncIcon
import com.example.ui.theme.clayInnerDepth
import com.example.ui.theme.clayPuffShadow
import com.example.ui.theme.neoBrutalistShadow
import com.example.ui.theme.tactilePressMotion
import com.example.ui.viewmodel.DriveSharingUiState
import com.example.ui.viewmodel.VaultUiState
import com.example.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: VaultUiState,
    sharingState: DriveSharingUiState,
    bottomPadding: Dp,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentColor: (AppAccentColor) -> Unit,
    onSetVisualStyle: (AppVisualStyle) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onSetPreferBiometric: (Boolean) -> Unit,
    onSetupPin: (String) -> Unit,
    onSetBlockScreenshots: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onReauthorizeDrive: (FragmentActivity) -> Unit,
    onLoadFolderPermissions: () -> Unit,
    onShareFolderGmail: (String, String) -> Unit,
    onRevokeFolderPermission: (String) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onSignOut: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val prefs = uiState.preferences

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showFolderShareDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackup(uri)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Account Card
        item {
            ArzipkuStyledCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(18.dp)
                ) {
                    if (!prefs.userPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = prefs.userPhotoUrl,
                            contentDescription = "Foto profil Google",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Akun Google",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = prefs.userName ?: "Pengguna Google",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = prefs.userEmail ?: "Terhubung ke Google Drive",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = if (uiState.needsDriveReauth) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.needsDriveReauth) {
                                        Icons.Rounded.WarningAmber
                                    } else {
                                        Icons.Rounded.VerifiedUser
                                    },
                                    contentDescription = null,
                                    tint = if (uiState.needsDriveReauth) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (uiState.needsDriveReauth) {
                                        "Izin Drive perlu verifikasi ulang"
                                    } else {
                                        "Izin Drive terbatas (drive.file) aktif"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.needsDriveReauth) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Security Card
        item {
            ArzipkuStyledCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .padding(18.dp)
                        .animateContentSize()
                ) {
                    Text("Keamanan Brankas", style = MaterialTheme.typography.titleLarge)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Lock,
                        title = "Kunci Aplikasi (App Lock)",
                        subtitle = "Minta biometrik atau PIN saat membuka Arzipku",
                        checked = prefs.appLockEnabled,
                        testTag = "settings_applock_switch",
                        onCheckedChange = { enable ->
                            if (enable) {
                                val canBio = activity != null && BiometricHelper.canAuthenticate(activity)
                                if (!canBio && !prefs.hasPinConfigured) {
                                    showPinSetupDialog = true
                                } else {
                                    onSetAppLockEnabled(true)
                                }
                            } else {
                                onSetAppLockEnabled(false)
                            }
                        }
                    )

                    AnimatedVisibility(
                        visible = prefs.appLockEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SettingsSwitchRow(
                                icon = Icons.Rounded.Fingerprint,
                                title = "Gunakan Biometrik",
                                subtitle = "Sidik jari atau wajah untuk membuka cepat",
                                checked = prefs.preferBiometric,
                                testTag = "settings_biometric_switch",
                                onCheckedChange = onSetPreferBiometric
                            )

                            OutlinedButton(
                                onClick = { showPinSetupDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("setup_pin_button")
                            ) {
                                Icon(Icons.Rounded.Pin, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (prefs.hasPinConfigured) "Ubah PIN 6 Digit" else "Atur PIN 6 Digit")
                            }
                        }
                    }

                    SettingsSwitchRow(
                        icon = Icons.Rounded.ScreenshotMonitor,
                        title = "Blokir Tangkapan Layar",
                        subtitle = "Aktifkan FLAG_SECURE pada layar detail dokumen",
                        checked = prefs.blockScreenshots,
                        testTag = "settings_flag_secure_switch",
                        onCheckedChange = onSetBlockScreenshots
                    )
                }
            }
        }

        // Theme Card
        item {
            ArzipkuStyledCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Tema Tampilan", style = MaterialTheme.typography.titleLarge)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Style,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Gaya Desain",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppVisualStyle.entries.forEach { styleOption ->
                            VisualStyleOptionCard(
                                styleOption = styleOption,
                                selected = prefs.visualStyle == styleOption,
                                onClick = { onSetVisualStyle(styleOption) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Mode Kecerahan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Warna Tema",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppAccentColor.entries.forEach { accent ->
                            val selected = prefs.accentColor == accent
                            val swatchColor = if (accent == AppAccentColor.DYNAMIC) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                Color(accent.previewHex)
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onSetAccentColor(accent) },
                                leadingIcon = {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .border(
                                                width = if (selected) 2.dp else 0.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color.Black,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        } else if (accent == AppAccentColor.DYNAMIC) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                },
                                label = { Text(accent.label) },
                                modifier = Modifier.testTag("accent_color_${accent.name}")
                            )
                        }
                    }
                }
            }
        }

        // Sync & Backup Card
        item {
            ArzipkuStyledCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Text("Sinkronisasi & Cadangan", style = MaterialTheme.typography.titleLarge)
                    val syncTime = if (prefs.lastSyncMillis > 0L) {
                        "Sinkron terakhir: ${Formatters.formatDateTime(prefs.lastSyncMillis)}"
                    } else {
                        "Belum ada sinkronisasi pada sesi ini"
                    }
                    Text(
                        text = syncTime,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (uiState.needsDriveReauth) {
                        Button(
                            onClick = {
                                if (activity != null) {
                                    onReauthorizeDrive(activity)
                                } else {
                                    onShowMessage("Tidak dapat membuka halaman izin dari layar ini.")
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_reauthorize_drive_button")
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifikasi Ulang Izin Google Drive")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (activity != null) {
                                    onReauthorizeDrive(activity)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_reauthorize_drive_button")
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Periksa / Perbarui Izin Google Drive")
                        }
                    }
                    OutlinedButton(
                        onClick = onSyncNow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_sync_now_button")
                    ) {
                        RotatingSyncIcon(
                            isSyncing = uiState.isSyncing,
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (uiState.isSyncing) "Menyinkronkan Google Drive..." else "Sinkronkan Google Drive Sekarang")
                    }
                    OutlinedButton(
                        onClick = {
                            onLoadFolderPermissions()
                            showFolderShareDialog = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_share_folder_button")
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan Folder Brankas ke Gmail Keluarga")
                    }
                    OutlinedButton(
                        onClick = {
                            exportBackupLauncher.launch("arzipku_cadangan_${System.currentTimeMillis()}.json")
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ekspor Cadangan Indeks (JSON)")
                    }
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_privacy_button")
                    ) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kebijakan Privasi & Izin Akses")
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = { showSignOutDialog = true },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(54.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Keluar Akun Google")
            }
        }

        // App Footer Credit
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp)
                    .testTag("settings_footer_credit")
            ) {
                Text(
                    text = "Arzipku v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "App desain by Erwan N P",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showPinSetupDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Atur PIN 6 Digit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("PIN baru (6 digit)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Konfirmasi PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pinInput.length != 6 -> error = "PIN harus 6 digit angka."
                            pinInput != confirmPin -> error = "Konfirmasi PIN tidak cocok."
                            else -> {
                                onSetupPin(pinInput)
                                showPinSetupDialog = false
                            }
                        }
                    }
                ) {
                    Text("Simpan PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showSignOutDialog) {
        var wipeLocal by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Keluar dari Arzipku?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dokumen yang sudah tersinkron di Google Drive Anda tetap aman di Drive pribadi Anda.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = wipeLocal, onCheckedChange = { wipeLocal = it })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hapus cache lokal terenkripsi dari perangkat ini")
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showSignOutDialog = false
                        onSignOut(wipeLocal)
                    }
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showFolderShareDialog) {
        DrivePermissionsDialog(
            title = "Brankas Keluarga (Drive)",
            subtitle = "Semua dokumen di folder Arzipku Vault Google Drive akan dapat diakses oleh Gmail yang ditambahkan.",
            sharingState = sharingState,
            onDismiss = { showFolderShareDialog = false },
            onShareEmail = onShareFolderGmail,
            onRevokePermission = onRevokeFolderPermission
        )
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun VisualStyleOptionCard(
    styleOption: AppVisualStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val activeStyle = LocalAppVisualStyle.current
    val cardShape = RoundedCornerShape(ArzipkuStyleTokens.smallCornerRadius(activeStyle))
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        },
        animationSpec = ArzipkuMotionSpecs.ColorTween,
        label = "styleCardBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
        },
        animationSpec = ArzipkuMotionSpecs.ColorTween,
        label = "styleCardBg"
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = ArzipkuMotionSpecs.QuickSpring,
        label = "styleCardScale"
    )

    Surface(
        shape = cardShape,
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .tactilePressMotion(isPressed = isPressed, style = activeStyle, neoShiftDp = 1.5f)
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .testTag("visual_style_${styleOption.name}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            // Live miniature preview of the style
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                when (styleOption) {
                    AppVisualStyle.MATERIAL -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(34.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
                                )
                            }
                        }
                    }
                    AppVisualStyle.NEO_BRUTALISM -> {
                        val ink = ArzipkuStyleTokens.neoBorderColor(isDark)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(36.dp)
                                .neoBrutalistShadow(
                                    cornerRadius = 4.dp,
                                    shadowColor = ink,
                                    offset = 3.dp
                                )
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (isDark) Color(0xFF282834) else Color(0xFFFFE566),
                                border = BorderStroke(2.dp, ink),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .border(1.dp, ink)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .background(ink)
                                    )
                                }
                            }
                        }
                    }
                    AppVisualStyle.CLAYMORPHISM -> {
                        val clayBg = if (isDark) Color(0xFF2A3245) else Color(0xFFF3F7FD)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(38.dp)
                                .clayPuffShadow(cornerRadius = 16.dp, isDark = isDark)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = clayBg,
                                border = BorderStroke(
                                    1.dp,
                                    ArzipkuStyleTokens.clayInnerHighlight(isDark).copy(
                                        alpha = if (isDark) 0.2f else 0.9f
                                    )
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clayInnerDepth(cornerRadius = 16.dp, isDark = isDark)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = styleOption.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = styleOption.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

