package com.demon.streamvault.ui.screen.settings

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GetApp
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.demon.streamvault.R
import com.demon.streamvault.data.drive.BackupFile
import com.demon.streamvault.data.settings.AppColorOption
import com.demon.streamvault.data.settings.AppLanguageManager
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.ui.viewmodel.AppThemeViewModel
import com.demon.streamvault.ui.viewmodel.BackupViewModel
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    initialSection: String = "all",
    onBack: (() -> Unit)? = null,
    backupViewModel: BackupViewModel = hiltViewModel(),
    iptvViewModel: IptvViewModel = hiltViewModel(),
    themeViewModel: AppThemeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val backupUiState by backupViewModel.uiState.collectAsState()
    val backups by backupViewModel.backups.collectAsState()
    val iptvUiState by iptvViewModel.uiState.collectAsState()
    val isLoggedIn by iptvViewModel.isLoggedIn.collectAsState(initial = false)
    val services by iptvViewModel.services.collectAsState()
    val selectedService by iptvViewModel.selectedService.collectAsState()
    val syncInProgress by iptvViewModel.syncInProgress.collectAsState()
    val selectedStats by selectedService?.let { service ->
        iptvViewModel.observeServiceStats(service.id).collectAsState(
            initial = com.demon.streamvault.data.repository.MediaRepository.ServiceStats(
                liveCategories = 0,
                movieCategories = 0,
                seriesCategories = 0,
                liveItems = 0,
                movieItems = 0,
                seriesItems = 0,
                episodeItems = 0
            )
        )
    } ?: remember { mutableStateOf<com.demon.streamvault.data.repository.MediaRepository.ServiceStats?>(null) }

    // Dialog states
    var showIptvDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showBackupAccountDialog by remember { mutableStateOf(false) }
    var showRestoreDriveDialog by remember { mutableStateOf(false) }
    var showSyncStatusDialog by remember { mutableStateOf(false) }
    var showAppColorDialog by remember { mutableStateOf(false) }
    var showCreateBackupDialog by remember { mutableStateOf(false) }

    // Restore confirmation
    var showRestoreConfirm by remember { mutableStateOf<BackupFile?>(null) }

    // IPTV dialog fields
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var serviceName by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var selectedLanguageTag by remember { mutableStateOf(AppLanguageManager.getEffectiveLanguage(context)) }

    // Google Drive sign-in client
    val googleSignInClient = remember {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope("https://www.googleapis.com/auth/drive.file"))
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Some devices/ROMs return RESULT_CANCELED even after the account picker.
        // If that happens, try the last signed-in account before showing an error.
        if (result.resultCode != Activity.RESULT_OK) {
            val last = GoogleSignIn.getLastSignedInAccount(context)
            if (last != null && !last.email.isNullOrBlank()) {
                val email = last.email!!
                val androidAccount = last.account
                if (androidAccount != null) {
                    backupViewModel.initializeDrive(androidAccount, email)
                } else {
                    backupViewModel.initializeDrive(email)
                }
            } else {
                backupViewModel.onSignInError(context.getString(R.string.error_google_sign_in_cancelled))
            }
            return@rememberLauncherForActivityResult
        }

        val data = result.data
        if (data == null) {
            val last = GoogleSignIn.getLastSignedInAccount(context)
            if (last != null && !last.email.isNullOrBlank()) {
                val email = last.email!!
                val androidAccount = last.account
                if (androidAccount != null) {
                    backupViewModel.initializeDrive(androidAccount, email)
                } else {
                    backupViewModel.initializeDrive(email)
                }
            } else {
                backupViewModel.onSignInError(context.getString(R.string.error_google_sign_in_empty))
            }
            return@rememberLauncherForActivityResult
        }

        val task = GoogleSignIn.getSignedInAccountFromIntent(data)
        handleSignInResult(task, context, backupViewModel)
    }


    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openInputStream(it)?.use { inputStream ->
                val tempFile = File.createTempFile("restore_", ".zip", context.cacheDir)
                tempFile.outputStream().use { outputStream -> inputStream.copyTo(outputStream) }
                backupViewModel.restoreFromFile(tempFile)
            }
        }
    }

    LaunchedEffect(Unit) {
        val account = GoogleSignIn.getLastSignedInAccount(context)
        if (account != null && account.email != null) {
            val androidAccount = account.account
            if (androidAccount != null) {
                backupViewModel.initializeDrive(androidAccount, account.email!!)
            } else {
                backupViewModel.initializeDrive(account.email!!)
            }
        }
    }

    // --- UI ---
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onBack?.invoke() ?: navController.popBackStack() }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(48.dp))
            }

            Spacer(modifier = Modifier.height(18.dp))

            val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

            val tiles = buildList {
                // Row 1
                add(SettingTile(stringResource(R.string.settings_tile_iptv_account)) { showIptvDialog = true })
                add(SettingTile(stringResource(R.string.settings_tile_backup)) {
                    if (backupUiState.isSignedIn) showCreateBackupDialog = true else showBackupAccountDialog = true
                })
                if (isDebuggable) {
                    add(SettingTile(stringResource(R.string.settings_tile_diagnostics)) { navController.navigate("diagnostics") })
                }

                // Row 2
                add(SettingTile(stringResource(R.string.settings_tile_backup_account)) { showBackupAccountDialog = true })
                add(SettingTile(stringResource(R.string.settings_tile_restore_drive)) { showRestoreDriveDialog = true })
                add(SettingTile(stringResource(R.string.settings_tile_app_color)) { showAppColorDialog = true })

                // Row 3
                add(SettingTile(stringResource(R.string.settings_tile_sync_status)) { showSyncStatusDialog = true })
                add(SettingTile(stringResource(R.string.settings_tile_restore_file)) { filePickerLauncher.launch("application/zip") })
                add(SettingTile(stringResource(R.string.settings_tile_app_language)) { showLanguageDialog = true })
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(tiles) { tile ->
                    SettingsButton(
                        title = tile.title,
                        onClick = tile.onClick
                    )
                }
            }

            // Loading indicator (backup or IPTV operations)
            if (backupUiState.isLoading || iptvUiState.isLoading) {
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            val err = iptvUiState.error ?: backupUiState.error
            if (err != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }

    // --- Dialogs ---

    if (showIptvDialog) {
        StylishDialog(
            title = stringResource(R.string.settings_iptv_accounts_title),
            onDismiss = { showIptvDialog = false },
            dismissButton = {
                OutlinedButton(
                    onClick = { showIptvDialog = false }
                ) { Text(stringResource(R.string.common_close)) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                            iptvViewModel.addXtreamService(
                                serverUrl = serverUrl.trim(),
                                username = username.trim(),
                                password = password,
                                name = serviceName.trim().ifBlank { context.getString(R.string.settings_xtream_service_default) }
                            )
                            password = ""
                            showPassword = false
                        }
                    },
                    enabled = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank() && !iptvUiState.isLoading
                ) { Text(if (iptvUiState.isLoading) stringResource(R.string.settings_connecting) else stringResource(R.string.settings_add_service)) }
            }
        ) {
            Text(
                text = stringResource(R.string.settings_iptv_accounts_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = serviceName,
                onValueChange = { serviceName = it },
                label = { Text(stringResource(R.string.settings_service_name)) },
                placeholder = { Text(stringResource(R.string.settings_service_name_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text(stringResource(R.string.settings_server_url)) },
                placeholder = { Text("http://example.com:8080") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(stringResource(R.string.settings_username)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.settings_password)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) stringResource(R.string.common_hide) else stringResource(R.string.common_show)
                        )
                    }
                }
            )

            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.settings_services), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            if (services.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_no_services),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    services.forEach { service ->
                        val stats by iptvViewModel.observeServiceStats(service.id).collectAsState(
                            initial = com.demon.streamvault.data.repository.MediaRepository.ServiceStats(
                                liveCategories = 0,
                                movieCategories = 0,
                                seriesCategories = 0,
                                liveItems = 0,
                                movieItems = 0,
                                seriesItems = 0,
                                episodeItems = 0
                            )
                        )
                        val statusLabel = when (service.status) {
                            ServiceStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
                            ServiceStatus.CONNECTING -> stringResource(R.string.status_connecting)
                            ServiceStatus.CONNECTED -> stringResource(R.string.status_connected)
                            ServiceStatus.ERROR -> stringResource(R.string.status_error)
                        }
                        val isConnecting = service.status == ServiceStatus.CONNECTING
                        val isConnected = service.status == ServiceStatus.CONNECTED
                        val canConnect = service.isEnabled && !isConnecting && !isConnected
                        val canDisconnect = service.isEnabled && (isConnected || service.status == ServiceStatus.ERROR)
                        val isSelected = selectedService?.id == service.id
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { iptvViewModel.setSelectedService(service.id) },
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(service.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            service.providerType,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = service.isEnabled,
                                            onCheckedChange = { iptvViewModel.setServiceEnabled(service.id, it) }
                                        )
                                        IconButton(onClick = { iptvViewModel.deleteService(service.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.common_delete))
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ServiceStatusPill(label = statusLabel, status = service.status)
                                    if (service.status == ServiceStatus.ERROR && !service.lastError.isNullOrBlank()) {
                                        Text(
                                            text = service.lastError!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(
                                        R.string.settings_service_stats_compact,
                                        stats.liveCategories,
                                        stats.liveItems,
                                        stats.movieCategories,
                                        stats.movieItems,
                                        stats.seriesCategories,
                                        stats.seriesItems
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_last_sync_value,
                                        service.lastSyncAt?.let { formatTime(it) } ?: stringResource(R.string.common_never)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { iptvViewModel.connectService(service.id) },
                                        enabled = canConnect
                                        ) { Text(stringResource(R.string.common_connect)) }
                                    TextButton(
                                        onClick = { iptvViewModel.disconnectService(service.id) },
                                        enabled = canDisconnect
                                        ) { Text(stringResource(R.string.common_disconnect)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        StylishDialog(
            title = stringResource(R.string.settings_language_title),
            onDismiss = { showLanguageDialog = false },
            dismissButton = {
                OutlinedButton(onClick = { showLanguageDialog = false }) { Text(stringResource(R.string.common_close)) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppLanguageManager.setLanguage(context, selectedLanguageTag)
                        showLanguageDialog = false
                        (context as? Activity)?.recreate()
                    },
                    enabled = true
                ) { Text(stringResource(R.string.common_apply)) }
            }
        ) {
            Text(
                text = stringResource(R.string.settings_language_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = selectedLanguageTag == "en",
                    onClick = { selectedLanguageTag = "en" },
                    label = { Text(stringResource(R.string.language_english)) }
                )
                FilterChip(
                    selected = selectedLanguageTag == "ar",
                    onClick = { selectedLanguageTag = "ar" },
                    label = { Text(stringResource(R.string.language_arabic)) }
                )
            }
        }
    }

    if (showBackupAccountDialog) {
        StylishDialog(
            title = stringResource(R.string.settings_backup_account_title),
            onDismiss = { showBackupAccountDialog = false }
        ) {
            if (backupUiState.isSignedIn) {
                Text(stringResource(R.string.settings_signed_in_as, backupUiState.accountEmail ?: ""))
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        googleSignInClient.signOut()
                        backupViewModel.signOut()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.common_sign_out)) }
            } else {
                Text(stringResource(R.string.settings_sign_in_drive))
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        // Force a clean sign-in flow. On some devices, repeated sign-in attempts
                        // can show "invisible" intermediate activities if a stale session exists.
                        googleSignInClient.signOut().addOnCompleteListener {
                            signInLauncher.launch(googleSignInClient.signInIntent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_sign_in_google)) }
            }
        }
    }

    if (showRestoreDriveDialog) {
        StylishDialog(
            title = stringResource(R.string.settings_restore_from_drive_title),
            onDismiss = { showRestoreDriveDialog = false }
        ) {
            if (!backupUiState.isSignedIn) {
                Text(stringResource(R.string.settings_sign_in_drive_first))
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        showRestoreDriveDialog = false
                        showBackupAccountDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_open_backup_account)) }
            } else {
                val latest3 = backups.take(3)
                if (latest3.isEmpty() && !backupUiState.isLoading) {
                    Text(stringResource(R.string.settings_no_backups))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        latest3.forEach { b ->
                            val isCorrupted = b.size == 0L
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isCorrupted) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = b.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = formatBackupMeta(b),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isCorrupted) {
                                            Text(
                                                text = stringResource(R.string.settings_corrupted_backup),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Button(
                                        onClick = {
                                            if (!isCorrupted) {
                                                showRestoreDriveDialog = false
                                                showRestoreConfirm = b
                                            }
                                        },
                                        enabled = !isCorrupted
                                    ) { Text(stringResource(R.string.common_restore)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSyncStatusDialog) {
        StylishDialog(
            title = stringResource(R.string.settings_sync_status_title),
            onDismiss = { showSyncStatusDialog = false }
        ) {
            val svc = selectedService
            if (svc == null) {
                Text(stringResource(R.string.settings_no_service_selected))
            } else {
                val statusLabel = when (svc.status) {
                    ServiceStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
                    ServiceStatus.CONNECTING -> stringResource(R.string.status_connecting)
                    ServiceStatus.CONNECTED -> stringResource(R.string.status_connected)
                    ServiceStatus.ERROR -> stringResource(R.string.status_error)
                }
                val stats = selectedStats
                Text(
                    text = stringResource(R.string.settings_status_value, statusLabel),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.settings_last_sync_value, svc.lastSyncAt?.let { formatTime(it) } ?: stringResource(R.string.common_never)),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!svc.lastError.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.settings_last_error_value, svc.lastError ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (stats != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_live_count, stats.liveCategories, stats.liveItems),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_movies_count, stats.movieCategories, stats.movieItems),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_series_count, stats.seriesCategories, stats.seriesItems),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_episodes_count, stats.episodeItems),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val svcId = selectedService?.id ?: return@Button
                    iptvViewModel.syncServiceNow(svcId) { result ->
                        coroutineScope.launch {
                            val msg = if (result.isSuccess) context.getString(R.string.settings_sync_completed) else
                                context.getString(
                                    R.string.settings_sync_failed,
                                    result.exceptionOrNull()?.message ?: context.getString(R.string.common_unknown_error)
                                )
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedService?.status == ServiceStatus.CONNECTED &&
                    !iptvUiState.isLoading &&
                    (selectedService?.id?.let { syncInProgress[it] == true } != true)
            ) {
                val isSyncing = selectedService?.id?.let { syncInProgress[it] == true } == true
                if (isSyncing) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(stringResource(R.string.settings_syncing))
                    }
                } else {
                    Text(stringResource(R.string.settings_sync_now))
                }
            }
        }
    }

    if (showAppColorDialog) {
        StylishDialog(
            title = stringResource(R.string.settings_app_color_title),
            onDismiss = { showAppColorDialog = false }
        ) {
            val current = themeViewModel.currentOption()
            val options = AppColorOption.entries
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { opt ->
                            ColorChoiceCard(
                                option = opt,
                                selected = opt == current,
                                onClick = {
                                    themeViewModel.setPrimary(opt)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }


    if (showCreateBackupDialog) {
        var mode by remember { mutableStateOf("random") }
        var customName by remember { mutableStateOf("") }
        StylishDialog(
            title = stringResource(R.string.settings_backup_title),
            onDismiss = { showCreateBackupDialog = false },
            dismissButton = {
                OutlinedButton(onClick = { showCreateBackupDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = mode == "random",
                    onClick = { mode = "random" },
                    label = { Text(stringResource(R.string.settings_random_name)) }
                )
                FilterChip(
                    selected = mode == "custom",
                    onClick = { mode = "custom" },
                    label = { Text(stringResource(R.string.settings_create_name)) }
                )
            }

            Spacer(Modifier.height(8.dp))

            if (mode == "random") {
                Text(
                    text = stringResource(R.string.settings_backup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        showCreateBackupDialog = false
                        backupViewModel.createBackup(null)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_create_backup)) }
            } else {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text(stringResource(R.string.common_name)) },
                    placeholder = { Text("My_Backup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (customName.isNotBlank()) {
                            showCreateBackupDialog = false
                            backupViewModel.createBackup(customName)
                        }
                    },
                    enabled = customName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.common_submit)) }
            }
        }
    }

    // Restore confirmation dialog (Drive)
    if (showRestoreConfirm != null) {
        val b = showRestoreConfirm!!
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = null },
            title = { Text(stringResource(R.string.settings_restore_backup_title)) },
            text = {
                Text(stringResource(R.string.settings_restore_backup_confirm, b.name))
            },
            confirmButton = {
                TextButton(onClick = {
                    backupViewModel.restoreBackup(b)
                    showRestoreConfirm = null
                }) { Text(stringResource(R.string.common_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // Success message w/ optional restart
    val successMessage = backupUiState.successMessage
    if (successMessage != null) {
        AlertDialog(
            onDismissRequest = { backupViewModel.clearMessages() },
            title = { Text(stringResource(R.string.common_success)) },
            text = { Text(successMessage) },
            confirmButton = {
                if (backupUiState.requiresRestart) {
                    TextButton(onClick = {
                        android.os.Process.killProcess(android.os.Process.myPid())
                        exitProcess(0)
                    }) { Text(stringResource(R.string.settings_restart_now)) }
                } else {
                    TextButton(onClick = { backupViewModel.clearMessages() }) { Text(stringResource(R.string.common_ok)) }
                }
            }
        )
    }
}

private data class SettingTile(val title: String, val onClick: () -> Unit)

@Composable
private fun SettingsButton(
    title: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun StylishDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit = {},
    dismissButton: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun ColorChoiceCard(
    option: AppColorOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier.height(54.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(18.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = option.color,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
                ) {}
                Spacer(Modifier.width(10.dp))
                Text(option.label)
            }
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null)
            }
        }
    }
}

private fun formatBackupMeta(b: BackupFile): String {
    val date = b.createdTime?.let { runCatching { Date(it) }.getOrNull() }
    val dateStr = date?.let {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(it)
    } ?: "Unknown date"
    return dateStr
}

private fun formatTime(ms: Long): String {
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
}

@Composable
private fun ServiceStatusPill(
    label: String,
    status: ServiceStatus
) {
    val (container, content, icon) = when (status) {
        ServiceStatus.CONNECTED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.Check
        )
        ServiceStatus.CONNECTING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            null
        )
        ServiceStatus.ERROR -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.Close
        )
        ServiceStatus.DISCONNECTED -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            null
        )
    }
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(50),
        tonalElevation = 0.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(text = label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun handleSignInResult(
    completedTask: Task<GoogleSignInAccount>,
    context: android.content.Context,
    viewModel: BackupViewModel
) {
    try {
        val account = completedTask.getResult(ApiException::class.java)
        if (account == null) {
            // Fallback: sometimes intent parsing fails but Play Services cached the account.
            val last = GoogleSignIn.getLastSignedInAccount(context)
            if (last != null && !last.email.isNullOrBlank()) {
                val email = last.email!!
                val androidAccount = last.account
                if (androidAccount != null) {
                    viewModel.initializeDrive(androidAccount, email)
                } else {
                    viewModel.initializeDrive(email)
                }
            } else {
                viewModel.onSignInError(context.getString(R.string.error_google_sign_in_null_account))
            }
            return
        }

        val email = account.email
        if (email.isNullOrBlank()) {
            viewModel.onSignInError(context.getString(R.string.error_google_sign_in_missing_email))
            return
        }

        val androidAccount = account.account
        if (androidAccount != null) {
            viewModel.initializeDrive(androidAccount, email)
        } else {
            viewModel.initializeDrive(email)
        }
    } catch (e: ApiException) {
        // 12501 = SIGN_IN_CANCELLED, 10 = DEVELOPER_ERROR, 7 = NETWORK_ERROR (common)
        val message = when (e.statusCode) {
            12501 -> context.getString(R.string.error_google_sign_in_cancelled)
            10 -> context.getString(R.string.error_google_sign_in_config)
            7 -> context.getString(R.string.error_google_sign_in_network)
            else -> context.getString(R.string.error_google_sign_in_code, e.statusCode)
        }

        // If Play Services cached the account, use it even if the intent reports cancelled.
        val last = GoogleSignIn.getLastSignedInAccount(context)
        if (last != null && !last.email.isNullOrBlank()) {
            val email = last.email!!
            val androidAccount = last.account
            if (androidAccount != null) {
                viewModel.initializeDrive(androidAccount, email)
            } else {
                viewModel.initializeDrive(email)
            }
        } else {
            viewModel.onSignInError(message)
        }
    }
}


