package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.SubcomposeAsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.PandaMascot
import com.example.ui.components.PandaMood
import com.example.ui.components.SupportIconButton
import com.example.ui.theme.JimiTokens
import com.example.util.UserIdentity
import com.example.util.UserProgress

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    progress: UserProgress,
    onUpdateName: (String) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onUpdateReminder: (Boolean) -> Unit,
    onUpdateDarkMode: (Boolean) -> Unit,
    onResetProgress: (Boolean) -> Unit,
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier,
    accountUid: String? = null,
    accountDisplayName: String? = null,
    accountFirstName: String? = null,
    accountLastName: String? = null,
    accountEmail: String? = null,
    accountPhotoUrl: String? = null,
    syncStatusText: String? = null,
    isSyncing: Boolean = false,
    onSyncNow: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    onSignIn: (() -> Unit)? = null,
    onImportGuest: (() -> Unit)? = null,
    onDeleteAccount: (() -> Unit)? = null
) {
    val resolvedEmail = accountEmail?.trim().takeUnless { it.isNullOrBlank() }
        ?: progress.email.trim().takeUnless { it.isBlank() }
    val resolvedPhotoUrl = UserIdentity.sanitizePhotoUrl(accountPhotoUrl)
        .ifBlank { UserIdentity.sanitizePhotoUrl(progress.photoUrl) }
        .ifBlank { null }
    val resolvedFirstName = accountFirstName?.trim().takeUnless { it.isNullOrBlank() }
        ?: progress.firstName.trim().takeUnless { it.isBlank() }
    val resolvedLastName = accountLastName?.trim().takeUnless { it.isNullOrBlank() }
        ?: progress.lastName.trim().takeUnless { it.isBlank() }
    val googleFullName = listOfNotNull(resolvedFirstName, resolvedLastName)
        .joinToString(" ")
        .ifBlank { accountDisplayName?.trim().orEmpty() }
    val resolvedDisplayName = when {
        progress.hasCustomName && progress.name.isNotBlank() -> progress.name.trim()
        googleFullName.isNotBlank() -> googleFullName
        else -> UserIdentity.effectiveDisplayName(progress)
    }
    val initialNameDraft = when {
        progress.hasCustomName && progress.name.isNotBlank() -> progress.name
        progress.name.isNotBlank() &&
            !UserIdentity.isLegacyDefaultName(progress.name, progress.hasCustomName) &&
            !progress.name.equals(UserIdentity.NEUTRAL_FALLBACK_NAME, ignoreCase = true) -> progress.name
        googleFullName.isNotBlank() -> googleFullName.take(UserIdentity.MAX_DISPLAY_NAME_LENGTH)
        else -> ""
    }

    var nameDraft by remember(accountUid, progress.name, progress.hasCustomName, googleFullName) {
        mutableStateOf(initialNameDraft)
    }
    var nameSavedMessage by remember(accountUid) { mutableStateOf(false) }
    var showDeleteDialog by remember(accountUid) { mutableStateOf(false) }
    var showImportDialog by remember(accountUid) { mutableStateOf(false) }
    var showResetDialog by remember(accountUid) { mutableStateOf(false) }
    var clearBookmarksOnReset by remember(accountUid) { mutableStateOf(false) }
    var resetDoneMessage by remember(accountUid) { mutableStateOf(false) }
    var reminderHint by remember(accountUid) { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onUpdateReminder(granted)
        reminderHint = if (granted) {
            "Daily reminder scheduled around 7:00 PM."
        } else {
            "System notifications permission denied. Reminder remains off."
        }
    }

    if (showDeleteDialog && onDeleteAccount != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_account_title)) },
            text = { Text(stringResource(R.string.delete_account_body)) },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDeleteAccount() }) { Text(stringResource(R.string.delete_account_title)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showImportDialog && onImportGuest != null) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.import_guest_title)) },
            text = { Text(stringResource(R.string.import_guest_body)) },
            confirmButton = {
                TextButton(onClick = { showImportDialog = false; onImportGuest() }) { Text(stringResource(R.string.import_guest_title)) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = {
                showResetDialog = false
                clearBookmarksOnReset = false
            },
            title = { Text(stringResource(R.string.reset_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.reset_dialog_body))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = clearBookmarksOnReset,
                            onCheckedChange = { clearBookmarksOnReset = it },
                            modifier = Modifier.testTag("reset_clear_bookmarks_checkbox")
                        )
                        Text(
                            text = stringResource(R.string.reset_dialog_clear_bookmarks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clear = clearBookmarksOnReset
                        showResetDialog = false
                        clearBookmarksOnReset = false
                        onResetProgress(clear)
                        resetDoneMessage = true
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_reset_button")
                ) {
                    Text(stringResource(R.string.reset_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        clearBookmarksOnReset = false
                    }
                ) {
                    Text(stringResource(R.string.reset_dialog_cancel))
                }
            }
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = JimiTokens.ScreenPadding,
                end = JimiTokens.ScreenPadding,
                top = 12.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = JimiTokens.MaxContentWidth)
                .testTag("profile_screen_list")
        ) {
            item(key = "profile_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Personalize your Jimi study space",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SupportIconButton(onClick = onOpenSupport)
                }
            }

            // Identity + Level Card
            item(key = "identity_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!resolvedPhotoUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = resolvedPhotoUrl,
                                contentDescription = "Profile photo for $resolvedDisplayName",
                                contentScale = ContentScale.Crop,
                                loading = { PandaMascot(mood = PandaMood.IDLE, size = 76.dp) },
                                error = { PandaMascot(mood = PandaMood.IDLE, size = 76.dp) },
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .testTag("profile_avatar_image")
                            )
                        } else {
                            PandaMascot(mood = PandaMood.IDLE, size = 76.dp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = resolvedDisplayName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("profile_display_name")
                            )
                            if (!resolvedEmail.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = resolvedEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("profile_account_email")
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Level: HSK 1",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "Your Name",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = {
                                nameDraft = it.take(24)
                                nameSavedMessage = false
                            },
                            singleLine = true,
                            placeholder = { Text("Your name") },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onUpdateName(nameDraft)
                                    nameSavedMessage = true
                                    focusManager.clearFocus()
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_name_input")
                        )
                        JimiPrimaryButton(
                            text = "Save",
                            onClick = {
                                onUpdateName(nameDraft)
                                nameSavedMessage = true
                                focusManager.clearFocus()
                            },
                            testTagName = "profile_save_name_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_student_identity_row")
                    ) {
                        val subtitleText = when {
                            accountUid != null && !resolvedFirstName.isNullOrBlank() && !resolvedLastName.isNullOrBlank() ->
                                "$resolvedFirstName $resolvedLastName"
                            accountUid != null -> "Google Account"
                            else -> "Guest profile · Local device"
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (accountUid != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("profile_account_status_chip")
                            ) {
                                Text(
                                    text = "ID: ${accountUid.take(8)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (nameSavedMessage) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Name saved",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Daily Goal Card
            item(key = "daily_goal_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Daily Study Goal",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose how long you want to practice each day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(10, 20, 30).forEach { minutes ->
                            val selected = progress.dailyGoalMinutes == minutes
                            Surface(
                                onClick = { onUpdateDailyGoal(minutes) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    width = if (selected) 0.dp else 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 54.dp)
                                    .testTag("goal_${minutes}_min")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$minutes min",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Preferences Card (Reminder & Dark Mode)
            item(key = "preferences_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Preferences",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Reminder toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Study Reminder",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = reminderHint ?: if (progress.reminderEnabled) {
                                    "Daily reminder around 7:00 PM."
                                } else {
                                    "Get a gentle daily nudge around 7:00 PM"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = progress.reminderEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateReminder(enable)
                                    reminderHint = if (enable) "Daily reminder scheduled around 7:00 PM." else null
                                }
                            },
                            modifier = Modifier.testTag("reminder_toggle")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Dark Mode toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dark Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Switch between light bamboo and pine dark theme",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = progress.darkMode,
                            onCheckedChange = onUpdateDarkMode,
                            modifier = Modifier.testTag("dark_mode_toggle")
                        )
                    }
                }
            }

            // Cloud Backup & Sync Card
            if (resolvedEmail != null || accountUid != null || onSyncNow != null || onSignOut != null || onSignIn != null) {
                item(key = "cloud_sync_card") {
                    JimiCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = if (isSyncing) Icons.Filled.CloudSync else Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.cloud_sync_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (accountUid != null) {
                                    Text(
                                        text = resolvedEmail ?: resolvedDisplayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (!syncStatusText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = syncStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (onSignIn != null) {
                                JimiPrimaryButton(
                                    text = stringResource(R.string.auth_sign_in),
                                    onClick = onSignIn,
                                    testTagName = "cloud_sign_in_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onSyncNow != null) {
                                JimiPrimaryButton(
                                    text = if (isSyncing) "Syncing..." else stringResource(R.string.cloud_sync_now),
                                    enabled = !isSyncing,
                                    onClick = onSyncNow,
                                    testTagName = "cloud_sync_now_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onSignOut != null) {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(JimiTokens.ButtonRadius),
                                    modifier = Modifier
                                        .heightIn(min = JimiTokens.MinTouchTarget)
                                        .testTag("cloud_sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.cloud_sign_out))
                                }
                            }
                        }
                        if (onDeleteAccount != null) {
                            TextButton(enabled = !isSyncing, onClick = { showDeleteDialog = true }) {
                                Text(stringResource(R.string.delete_account_title), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (onImportGuest != null) {
                            TextButton(onClick = { showImportDialog = true }) {
                                Text(stringResource(R.string.import_guest_title))
                            }
                        }
                    }
                }
            }

            // Reset Progress Card
            item(key = "reset_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Study Data & Privacy",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.profile_privacy_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            resetDoneMessage = false
                            showResetDialog = true
                        },
                        shape = RoundedCornerShape(JimiTokens.ButtonRadius),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = JimiTokens.MinTouchTarget)
                            .testTag("reset_progress_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.reset_dialog_confirm),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    if (resetDoneMessage) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.reset_done_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Open-Source Attributions Card
            item(key = "attributions_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.profile_attribution_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.profile_attribution_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
