package io.docvault.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.docvault.app.BuildConfig
import io.docvault.app.data.backup.BackupExportResult
import io.docvault.app.data.backup.BackupRestoreResult
import io.docvault.app.data.db.DocumentWithCategory
import io.docvault.app.data.preferences.ThemeMode
import io.docvault.app.data.preferences.UserPreferencesState
import io.docvault.app.ui.components.VaultCard
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefsState: UserPreferencesState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onScreenshotProtectionChange: (Boolean) -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenLicencesAndAbout: () -> Unit
) {
    var showThemeDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Privacy, local backups, and appearance",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SectionTitle("Appearance & Security")
            Spacer(modifier = Modifier.height(8.dp))
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsRow(
                        icon = Icons.Outlined.Palette,
                        title = "Theme",
                        subtitle = when (prefsState.themeMode) {
                            ThemeMode.SYSTEM -> "Follow System"
                            ThemeMode.LIGHT -> "Light Mode"
                            ThemeMode.DARK -> "Dark Mode"
                        },
                        onClick = { showThemeDialog = true }
                    )
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Screen Capture Protection", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Block screenshots and hide app preview in Recents",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefsState.screenshotProtectionEnabled,
                            onCheckedChange = onScreenshotProtectionChange
                        )
                    }
                }
            }
        }

        item {
            SectionTitle("Data Management")
            Spacer(modifier = Modifier.height(8.dp))
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsRow(
                        icon = Icons.Outlined.Backup,
                        title = "Backup & Restore",
                        subtitle = "Create or restore encrypted local backups",
                        onClick = onOpenBackupRestore
                    )
                    HorizontalDivider()
                    SettingsRow(
                        icon = Icons.Outlined.VerifiedUser,
                        title = "Permissions & Privacy",
                        subtitle = "Manage camera access and inspect data practices",
                        onClick = onOpenPermissions
                    )
                }
            }
        }

        item {
            SectionTitle("Trust & Transparency")
            Spacer(modifier = Modifier.height(8.dp))
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsRow(
                        icon = Icons.Outlined.Description,
                        title = "Privacy Policy",
                        subtitle = "How DocVault handles your documents locally",
                        onClick = onOpenPrivacyPolicy
                    )
                    HorizontalDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Code,
                        title = "About, Security & Open Source Licences",
                        subtitle = "Version ${BuildConfig.VERSION_NAME} • Apache-2.0",
                        onClick = onOpenLicencesAndAbout
                    )
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose Theme") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefsState.themeMode == mode,
                                onClick = {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (mode) {
                                    ThemeMode.SYSTEM -> "Follow System"
                                    ThemeMode.LIGHT -> "Light Mode"
                                    ThemeMode.DARK -> "Dark Mode"
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    allDocuments: List<DocumentWithCategory>,
    onBack: () -> Unit,
    onCreateBackup: suspend (Uri, CharArray, Set<String>?) -> BackupExportResult,
    onRestoreBackup: suspend (Uri, CharArray) -> BackupRestoreResult
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingPassphrase by remember { mutableStateOf("") }
    var pendingSelectedIds by remember { mutableStateOf<Set<String>?>(null) }
    var showCreateBackupDialog by remember { mutableStateOf(false) }
    var showSelectDocsDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && pendingPassphrase.length >= 6) {
            val pass = pendingPassphrase.toCharArray()
            pendingPassphrase = ""
            scope.launch {
                runCatching { onCreateBackup(uri, pass, pendingSelectedIds) }
                    .onSuccess { res ->
                        snackbarHostState.showSnackbar("Backed up ${res.documentCount} documents securely.")
                    }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar("Backup failed: ${err.message ?: "Unknown error"}")
                    }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restoreUri = uri
            pendingPassphrase = ""
            showRestoreDialog = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup & Restore") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "DocVault does not use cloud accounts or automatic cloud sync. " +
                            "If you lose your device or uninstall DocVault without creating a backup, your documents cannot be recovered.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    pendingSelectedIds = null
                    pendingPassphrase = ""
                    showCreateBackupDialog = true
                },
                enabled = allDocuments.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create Full Encrypted Backup (${allDocuments.size})")
            }

            OutlinedButton(
                onClick = { showSelectDocsDialog = true },
                enabled = allDocuments.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export Selected Documents")
            }

            OutlinedButton(
                onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Restore from Backup File")
            }

            Text(
                text = "Backups are encrypted with AES-256-GCM using a key derived from your passphrase (PBKDF2-HMAC-SHA256). " +
                    "You choose where to save the .docvault file.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showSelectDocsDialog) {
        var chosen by remember { mutableStateOf(setOf<String>()) }
        AlertDialog(
            onDismissRequest = { showSelectDocsDialog = false },
            title = { Text("Select Documents") },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(allDocuments, key = { it.id }) { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chosen = if (doc.id in chosen) chosen - doc.id else chosen + doc.id
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = doc.id in chosen,
                                onCheckedChange = {
                                    chosen = if (doc.id in chosen) chosen - doc.id else chosen + doc.id
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = doc.title, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSelectedIds = chosen
                        pendingPassphrase = ""
                        showSelectDocsDialog = false
                        showCreateBackupDialog = true
                    },
                    enabled = chosen.isNotEmpty()
                ) { Text("Continue (${chosen.size})") }
            },
            dismissButton = {
                TextButton(onClick = { showSelectDocsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateBackupDialog) {
        AlertDialog(
            onDismissRequest = { showCreateBackupDialog = false },
            title = { Text("Set Backup Passphrase") },
            text = {
                Column {
                    Text(
                        text = "Enter a passphrase (at least 6 characters). You will need this exact passphrase to restore your backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pendingPassphrase,
                        onValueChange = { pendingPassphrase = it },
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateBackupDialog = false
                        val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH)
                            .format(java.util.Date())
                        createBackupLauncher.launch("docvault-backup-$dateStr.docvault")
                    },
                    enabled = pendingPassphrase.length >= 6
                ) { Text("Choose Destination") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateBackupDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRestoreDialog && restoreUri != null) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Enter Backup Passphrase") },
            text = {
                OutlinedTextField(
                    value = pendingPassphrase,
                    onValueChange = { pendingPassphrase = it },
                    label = { Text("Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = restoreUri!!
                        val pass = pendingPassphrase.toCharArray()
                        pendingPassphrase = ""
                        showRestoreDialog = false
                        scope.launch {
                            runCatching { onRestoreBackup(uri, pass) }
                                .onSuccess { res ->
                                    snackbarHostState.showSnackbar(
                                        "Restored ${res.importedCount} documents (${res.skippedDuplicates} duplicates skipped)."
                                    )
                                }
                                .onFailure {
                                    snackbarHostState.showSnackbar("Restore failed: wrong passphrase or invalid file.")
                                }
                        }
                    },
                    enabled = pendingPassphrase.isNotEmpty()
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsManagementScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val cameraGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Permissions & Privacy") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Camera Permission", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (cameraGranted) "Status: Granted" else "Status: Not granted",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Used only when you tap 'Scan with Camera'. Captured photos are encrypted locally and never uploaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Photos & Storage Access", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Status: Not requested (Zero broad access)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "DocVault uses Android's system Photo Picker and Document Picker. It cannot browse your gallery or unrelated folders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Network & Internet Access", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Status: Disabled in App Manifest",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "DocVault removes the INTERNET permission at build time. The operating system prevents any network transmission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Android App Settings")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Policy") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PolicySection(
                "1. What Information DocVault Accesses",
                "DocVault only accesses the specific photos, PDFs, or camera captures that you explicitly select or scan. " +
                    "It does not collect your name, email address, phone number, device identifiers, or usage analytics."
            )
            PolicySection(
                "2. Why Permissions Are Requested",
                "Camera permission is requested only when you choose to scan a document with your camera. " +
                    "Photo and PDF imports use Android's system Photo Picker and Document Picker, which require no broad storage permissions."
            )
            PolicySection(
                "3. How Documents Are Processed",
                "All text extraction (OCR), document classification, smart naming, duplicate detection, and natural-language search run 100% locally on your device. " +
                    "Nothing is sent to external AI APIs or cloud servers."
            )
            PolicySection(
                "4. Where Documents Are Stored & Encryption",
                "Imported files and thumbnails are encrypted with AES-256-GCM using a key stored in Android Keystore, and saved in the app's private internal storage. " +
                    "Document metadata and extracted OCR text are stored in a local SQLite database (Room) on your device. " +
                    "Android Auto-Backup is explicitly disabled so the OS does not silently upload your vault."
            )
            PolicySection(
                "5. Network Transmission & Developer Access",
                "DocVault strips the Android INTERNET permission in its manifest. Neither the developer nor any third party can access, view, or transmit your documents."
            )
            PolicySection(
                "6. Deletion & Backups",
                "Deleting a document wipes its encrypted file, thumbnail, and database record from your device. " +
                    "Because there is no cloud account, uninstalling the app or losing your device without a user-created encrypted backup will permanently erase your documents."
            )
            PolicySection(
                "7. Third-Party Libraries & Open Source",
                "DocVault uses bundled Google ML Kit Text Recognition (v2, on-device Latin model) for offline OCR, AndroidX Jetpack Compose, Room, CameraX, and DataStore. " +
                    "The entire application source code is open source under the Apache-2.0 licence."
            )
        }
    }
}

@Composable
private fun PolicySection(title: String, body: String) {
    Column {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceLicencesScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About & Licences") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("DocVault v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Upload once. Find anything. Anytime.\nLicensed under the Apache License, Version 2.0.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Security Architecture", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Vault Encryption: AES-256-GCM via Android Keystore\n" +
                            "• Backup Encryption: PBKDF2-HMAC-SHA256 (210,000 iterations) + AES-256-GCM\n" +
                            "• Network Isolation: INTERNET permission removed at manifest level\n" +
                            "• Temp File Hygiene: Decrypted share/print temp files wiped after use",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text("Open Source Dependencies", style = MaterialTheme.typography.titleMedium)
            val deps = listOf(
                "Jetpack Compose, Navigation, Room, CameraX, DataStore" to "Apache-2.0 (The Android Open Source Project)",
                "Kotlin & Kotlinx Coroutines" to "Apache-2.0 (JetBrains)",
                "Google ML Kit Text Recognition (Bundled On-Device)" to "Google APIs Terms / Apache-2.0 wrapper",
                "JUnit 4" to "Eclipse Public License 1.0 (Test only)"
            )
            deps.forEach { (name, licence) ->
                VaultCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = name, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = licence,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
