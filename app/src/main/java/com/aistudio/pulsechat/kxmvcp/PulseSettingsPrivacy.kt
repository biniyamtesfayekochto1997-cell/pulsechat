package com.aistudio.pulsechat.kxmvcp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

enum class LastSeenAudience(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    CONTACTS("contacts", "Chats & Contacts"),
    NOBODY("nobody", "Nobody")
}

enum class ForwardedMessagesAudience(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    CONTACTS("contacts", "Chats & Contacts"),
    NOBODY("nobody", "Nobody")
}

enum class ProfileMediaAudience(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    CONTACTS("contacts", "Chats & Contacts")
}

enum class AutoDeleteOption(val seconds: Long, val label: String) {
    OFF(0L, "Off"),
    HOURS_24(86_400L, "24 hours"),
    DAYS_7(604_800L, "7 days"),
    DAYS_30(2_592_000L, "30 days")
}

enum class PasscodeLockTiming(val wireValue: String, val label: String) {
    IMMEDIATELY("immediately", "Immediately"),
    MIN_1("1m", "After 1 min"),
    MIN_5("5m", "After 5 min")
}

data class PulsePrivacySettingsState(
    val lastSeenAudience: LastSeenAudience = LastSeenAudience.EVERYBODY,
    val lastSeenAlwaysAllowUids: List<String> = emptyList(),
    val lastSeenNeverAllowUids: List<String> = emptyList(),
    val forwardedMessagesAudience: ForwardedMessagesAudience = ForwardedMessagesAudience.EVERYBODY,
    val profilePhotoBioAudience: ProfileMediaAudience = ProfileMediaAudience.EVERYBODY,
    val autoDeleteOption: AutoDeleteOption = AutoDeleteOption.OFF,
    val passcodeEnabled: Boolean = false,
    val passcodeValue: String = "",
    val passcodeLockTiming: PasscodeLockTiming = PasscodeLockTiming.IMMEDIATELY,
    val twoFactorEnabled: Boolean = false,
    val twoFactorCode: String = "",
    val readReceiptsEnabled: Boolean = true,
    val allowGroupChannelInvites: Boolean = true
)

@Composable
fun PulseSettingsPrivacyDialog(
    db: FirebaseFirestore,
    auth: FirebaseAuth,
    currentUid: String,
    initialSettings: PulsePrivacySettingsState,
    onSettingsUpdated: (PulsePrivacySettingsState) -> Unit,
    onOpenBlockedUsers: () -> Unit = {},
    onAccountDeleted: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Account, 1 = Privacy & Lock

    // Account: Change Email & Password
    val currentEmail by remember { mutableStateOf(auth.currentUser?.email.orEmpty()) }
    var newEmailInput by remember { mutableStateOf("") }
    var emailConfirmPassword by remember { mutableStateOf("") }

    var oldPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmNewPasswordInput by remember { mutableStateOf("") }

    // Strong Permanent Account Deletion (Password + Email Verification + Passcode/2FA)
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var deleteAccountEmailConfirm by remember { mutableStateOf("") }
    var deleteAccountPassword by remember { mutableStateOf("") }
    var deleteAccountPasscodeInput by remember { mutableStateOf("") }
    var deleteAccountTwoFactorInput by remember { mutableStateOf("") }
    var deleteEmailVerificationSent by remember { mutableStateOf(false) }
    var deleteFinalPhraseInput by remember { mutableStateOf("") }

    // Privacy & Security: Passcode (with confirmation & forgot-passcode reset), Auto-Delete, Last Seen & Exceptions, Forwarded/Profile visibility
    var lastSeenAudience by remember { mutableStateOf(initialSettings.lastSeenAudience) }
    var lastSeenAlwaysAllowInput by remember {
        mutableStateOf(initialSettings.lastSeenAlwaysAllowUids.joinToString(", "))
    }
    var lastSeenNeverAllowInput by remember {
        mutableStateOf(initialSettings.lastSeenNeverAllowUids.joinToString(", "))
    }
    var forwardedAudience by remember { mutableStateOf(initialSettings.forwardedMessagesAudience) }
    var profileMediaAudience by remember { mutableStateOf(initialSettings.profilePhotoBioAudience) }
    var autoDeleteOption by remember { mutableStateOf(initialSettings.autoDeleteOption) }

    var passcodeEnabled by remember { mutableStateOf(initialSettings.passcodeEnabled) }
    var passcodeInput by remember { mutableStateOf(initialSettings.passcodeValue) }
    var confirmPasscodeInput by remember { mutableStateOf(initialSettings.passcodeValue) }
    var passcodeTiming by remember { mutableStateOf(initialSettings.passcodeLockTiming) }
    var showForgotPasscodeDialog by remember { mutableStateOf(false) }
    var forgotPasscodeAccountPassword by remember { mutableStateOf("") }

    var readReceipts by remember { mutableStateOf(initialSettings.readReceiptsEnabled) }
    var groupInvites by remember { mutableStateOf(initialSettings.allowGroupChannelInvites) }

    var statusText by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val effectivePasscodeEnabled = passcodeEnabled || initialSettings.passcodeEnabled
    val effectivePasscodeValue = passcodeInput.ifBlank { initialSettings.passcodeValue }
    val effectiveTwoFactorEnabled = initialSettings.twoFactorEnabled && initialSettings.twoFactorCode.isNotBlank()

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Settings & Privacy") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; statusText = null },
                        label = { Text("Account") }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; statusText = null },
                        label = { Text("Privacy & Lock") }
                    )
                }

                if (selectedTab == 0) {
                    Text("Change Email", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (currentEmail.isNotBlank()) {
                        Text(
                            "Current: $currentEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = newEmailInput,
                        onValueChange = { newEmailInput = it },
                        label = { Text("New Email") },
                        singleLine = true,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = emailConfirmPassword,
                        onValueChange = { emailConfirmPassword = it },
                        label = { Text("Current Password (to verify)") },
                        singleLine = true,
                        enabled = !isBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            val user = auth.currentUser
                            val oldEmail = user?.email.orEmpty().trim()
                            val targetEmail = newEmailInput.trim()
                            val curPwd = emailConfirmPassword
                            if (user == null || oldEmail.isBlank()) {
                                isError = true
                                statusText = "No signed-in user found."
                                return@OutlinedButton
                            }
                            if (targetEmail.isBlank() || !targetEmail.contains("@")) {
                                isError = true
                                statusText = "Enter a valid new email address."
                                return@OutlinedButton
                            }
                            if (curPwd.isBlank()) {
                                isError = true
                                statusText = "Enter your current password to confirm."
                                return@OutlinedButton
                            }
                            isBusy = true
                            statusText = null
                            val cred = EmailAuthProvider.getCredential(oldEmail, curPwd)
                            user.reauthenticate(cred)
                                .addOnSuccessListener {
                                    user.verifyBeforeUpdateEmail(targetEmail)
                                        .addOnSuccessListener {
                                            isBusy = false
                                            isError = false
                                            statusText = "Verification link sent to $targetEmail. Confirm it in your inbox; old email record cleared from Firestore."
                                            if (currentUid.isNotBlank()) {
                                                db.collection("users").document(currentUid).set(
                                                    mapOf(
                                                        "email" to FieldValue.delete(),
                                                        "previousEmail" to oldEmail,
                                                        "pendingEmail" to targetEmail,
                                                        "updatedAt" to FieldValue.serverTimestamp()
                                                    ),
                                                    SetOptions.merge()
                                                )
                                            }
                                            newEmailInput = ""
                                            emailConfirmPassword = ""
                                        }
                                        .addOnFailureListener { e ->
                                            isBusy = false
                                            isError = true
                                            statusText = e.localizedMessage ?: "Failed to send email update link."
                                        }
                                }
                                .addOnFailureListener { e ->
                                    isBusy = false
                                    isError = true
                                    statusText = e.localizedMessage ?: "Current password verification failed."
                                }
                        }
                    ) {
                        Text("Send Verification & Update Email")
                    }

                    HorizontalDivider()

                    Text("Change Password", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = oldPasswordInput,
                        onValueChange = { oldPasswordInput = it },
                        label = { Text("Current Password") },
                        singleLine = true,
                        enabled = !isBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = { newPasswordInput = it },
                        label = { Text("New Password (6+ chars)") },
                        singleLine = true,
                        enabled = !isBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmNewPasswordInput,
                        onValueChange = { confirmNewPasswordInput = it },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        enabled = !isBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            val user = auth.currentUser
                            val emailForAuth = user?.email.orEmpty().trim()
                            if (user == null || emailForAuth.isBlank()) {
                                isError = true
                                statusText = "No signed-in user found."
                                return@OutlinedButton
                            }
                            if (oldPasswordInput.isBlank() || newPasswordInput.length < 6) {
                                isError = true
                                statusText = "Enter current password and a new password (6+ chars)."
                                return@OutlinedButton
                            }
                            if (newPasswordInput != confirmNewPasswordInput) {
                                isError = true
                                statusText = "New passwords do not match."
                                return@OutlinedButton
                            }
                            isBusy = true
                            statusText = null
                            val cred = EmailAuthProvider.getCredential(emailForAuth, oldPasswordInput)
                            user.reauthenticate(cred)
                                .addOnSuccessListener {
                                    user.updatePassword(newPasswordInput)
                                        .addOnSuccessListener {
                                            isBusy = false
                                            isError = false
                                            statusText = "Password updated successfully."
                                            oldPasswordInput = ""
                                            newPasswordInput = ""
                                            confirmNewPasswordInput = ""
                                            if (currentUid.isNotBlank()) {
                                                db.collection("users").document(currentUid)
                                                    .collection("securityAlerts").add(
                                                        mapOf(
                                                            "title" to "Password Changed",
                                                            "detail" to "Your account password was updated.",
                                                            "timestampMillis" to System.currentTimeMillis(),
                                                            "suspicious" to false
                                                        )
                                                    )
                                            }
                                        }
                                        .addOnFailureListener { e ->
                                            isBusy = false
                                            isError = true
                                            statusText = e.localizedMessage ?: "Failed to update password."
                                        }
                                }
                                .addOnFailureListener { e ->
                                    isBusy = false
                                    isError = true
                                    statusText = e.localizedMessage ?: "Current password is incorrect."
                                }
                        }
                    ) {
                        Text("Update Password")
                    }

                    HorizontalDivider()

                    Text(
                        "Danger Zone",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Requires password, email confirmation/verification link, and Passcode or 2FA code before permanent deletion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            deleteAccountEmailConfirm = ""
                            deleteAccountPassword = ""
                            deleteAccountPasscodeInput = ""
                            deleteAccountTwoFactorInput = ""
                            deleteEmailVerificationSent = false
                            deleteFinalPhraseInput = ""
                            showDeleteAccountConfirm = true
                        }
                    ) {
                        Text("Delete Account Permanently")
                    }
                } else {
                    Text("Passcode Lock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable App Passcode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = passcodeEnabled, onCheckedChange = { passcodeEnabled = it })
                    }
                    if (passcodeEnabled) {
                        OutlinedTextField(
                            value = passcodeInput,
                            onValueChange = { passcodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("4–6 Digit Passcode") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmPasscodeInput,
                            onValueChange = { confirmPasscodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("Confirm Passcode") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PasscodeLockTiming.entries.forEach { timing ->
                                FilterChip(
                                    selected = passcodeTiming == timing,
                                    onClick = { passcodeTiming = timing },
                                    label = { Text(timing.label) }
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                forgotPasscodeAccountPassword = ""
                                showForgotPasscodeDialog = true
                            }
                        ) {
                            Text("Forgot Passcode? Reset with Account Password")
                        }
                    }

                    HorizontalDivider()

                    Text("Auto-Delete Timer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutoDeleteOption.entries.take(2).forEach { opt ->
                            FilterChip(
                                selected = autoDeleteOption == opt,
                                onClick = { autoDeleteOption = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutoDeleteOption.entries.drop(2).forEach { opt ->
                            FilterChip(
                                selected = autoDeleteOption == opt,
                                onClick = { autoDeleteOption = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }

                    HorizontalDivider()

                    Text("Last Seen & Online", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LastSeenAudience.entries.forEach { aud ->
                            FilterChip(
                                selected = lastSeenAudience == aud,
                                onClick = { lastSeenAudience = aud },
                                label = { Text(aud.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = lastSeenAlwaysAllowInput,
                        onValueChange = { lastSeenAlwaysAllowInput = it },
                        label = { Text("Always Share With (UIDs, comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lastSeenNeverAllowInput,
                        onValueChange = { lastSeenNeverAllowInput = it },
                        label = { Text("Never Share With (UIDs, comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    Text("Forwarded Messages Visibility", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ForwardedMessagesAudience.entries.forEach { aud ->
                            FilterChip(
                                selected = forwardedAudience == aud,
                                onClick = { forwardedAudience = aud },
                                label = { Text(aud.label) }
                            )
                        }
                    }

                    Text("Profile Photo & Bio Visibility", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileMediaAudience.entries.forEach { aud ->
                            FilterChip(
                                selected = profileMediaAudience == aud,
                                onClick = { profileMediaAudience = aud },
                                label = { Text(aud.label) }
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Read Receipts (Seen)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = readReceipts, onCheckedChange = { readReceipts = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Group & Channel Invites", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = groupInvites, onCheckedChange = { groupInvites = it })
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenBlockedUsers()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Manage Blocked Users")
                    }

                    Button(
                        onClick = {
                            if (passcodeEnabled) {
                                if (passcodeInput.length < 4) {
                                    isError = true
                                    statusText = "Passcode must be 4 to 6 digits."
                                    return@Button
                                }
                                if (passcodeInput != confirmPasscodeInput) {
                                    isError = true
                                    statusText = "Passcode and confirmation do not match."
                                    return@Button
                                }
                            }
                            val cleanCode = if (passcodeEnabled) passcodeInput.trim() else ""
                            val alwaysAllowList = lastSeenAlwaysAllowInput
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                            val neverAllowList = lastSeenNeverAllowInput
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()

                            val updatedState = PulsePrivacySettingsState(
                                lastSeenAudience = lastSeenAudience,
                                lastSeenAlwaysAllowUids = alwaysAllowList,
                                lastSeenNeverAllowUids = neverAllowList,
                                forwardedMessagesAudience = forwardedAudience,
                                profilePhotoBioAudience = profileMediaAudience,
                                autoDeleteOption = autoDeleteOption,
                                passcodeEnabled = passcodeEnabled,
                                passcodeValue = cleanCode,
                                passcodeLockTiming = passcodeTiming,
                                twoFactorEnabled = initialSettings.twoFactorEnabled,
                                twoFactorCode = initialSettings.twoFactorCode,
                                readReceiptsEnabled = readReceipts,
                                allowGroupChannelInvites = groupInvites
                            )
                            onSettingsUpdated(updatedState)
                            if (currentUid.isNotBlank()) {
                                db.collection("users").document(currentUid).set(
                                    mapOf(
                                        "lastSeenAudience" to lastSeenAudience.wireValue,
                                        "lastSeenAlwaysAllowUids" to alwaysAllowList,
                                        "lastSeenNeverAllowUids" to neverAllowList,
                                        "forwardedMessagesAudience" to forwardedAudience.wireValue,
                                        "profilePhotoBioAudience" to profileMediaAudience.wireValue,
                                        "autoDeleteSeconds" to autoDeleteOption.seconds,
                                        "passcodeEnabled" to passcodeEnabled,
                                        "passcodeValue" to cleanCode,
                                        "passcodeLockTiming" to passcodeTiming.wireValue,
                                        "readReceiptsEnabled" to readReceipts,
                                        "allowGroupChannelInvites" to groupInvites,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    ),
                                    SetOptions.merge()
                                )
                            }
                            isError = false
                            statusText = "Privacy & lock settings saved."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Privacy Settings")
                    }
                }

                statusText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) { Text("Close") }
        }
    )

    if (showForgotPasscodeDialog) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showForgotPasscodeDialog = false },
            title = { Text("Reset Passcode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Verify your account password to disable or clear your passcode lock.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = forgotPasscodeAccountPassword,
                        onValueChange = { forgotPasscodeAccountPassword = it },
                        label = { Text("Account Password") },
                        singleLine = true,
                        enabled = !isBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val user = auth.currentUser
                        val emailStr = user?.email.orEmpty().trim()
                        if (user == null || emailStr.isBlank()) {
                            isError = true
                            statusText = "No signed-in user found."
                            showForgotPasscodeDialog = false
                            return@Button
                        }
                        if (forgotPasscodeAccountPassword.isBlank()) {
                            isError = true
                            statusText = "Enter your account password."
                            return@Button
                        }
                        isBusy = true
                        val cred = EmailAuthProvider.getCredential(emailStr, forgotPasscodeAccountPassword)
                        user.reauthenticate(cred)
                            .addOnSuccessListener {
                                isBusy = false
                                passcodeEnabled = false
                                passcodeInput = ""
                                confirmPasscodeInput = ""
                                showForgotPasscodeDialog = false
                                if (currentUid.isNotBlank()) {
                                    db.collection("users").document(currentUid).set(
                                        mapOf(
                                            "passcodeEnabled" to false,
                                            "passcodeValue" to "",
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        ),
                                        SetOptions.merge()
                                    )
                                }
                                isError = false
                                statusText = "Passcode cleared after account password verification."
                            }
                            .addOnFailureListener { e ->
                                isBusy = false
                                showForgotPasscodeDialog = false
                                isError = true
                                statusText = e.localizedMessage ?: "Account password verification failed."
                            }
                    }
                ) {
                    Text("Verify & Clear")
                }
            },
            dismissButton = {
                TextButton(enabled = !isBusy, onClick = { showForgotPasscodeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showDeleteAccountConfirm = false },
            title = { Text("Strict Account Deletion Verification", color = MaterialTheme.colorScheme.error) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Permanent deletion cannot be undone. Complete all required security checks below:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = deleteAccountEmailConfirm,
                        onValueChange = { deleteAccountEmailConfirm = it },
                        label = { Text("Confirm Account Email") },
                        singleLine = true,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deleteAccountPassword,
                        onValueChange = { deleteAccountPassword = it },
                        label = { Text("Current Password") },
                        singleLine = true,
                        enabled = !isBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            val user = auth.currentUser
                            val accountEmail = user?.email.orEmpty().trim()
                            val typedEmail = deleteAccountEmailConfirm.trim()
                            val pwdStr = deleteAccountPassword
                            if (user == null || accountEmail.isBlank()) {
                                isError = true
                                statusText = "No signed-in account found."
                                return@OutlinedButton
                            }
                            if (!typedEmail.equals(accountEmail, ignoreCase = true)) {
                                isError = true
                                statusText = "Entered email does not match your account email."
                                return@OutlinedButton
                            }
                            if (pwdStr.isBlank()) {
                                isError = true
                                statusText = "Enter your current password first."
                                return@OutlinedButton
                            }
                            isBusy = true
                            val cred = EmailAuthProvider.getCredential(accountEmail, pwdStr)
                            user.reauthenticate(cred)
                                .addOnSuccessListener {
                                    user.sendEmailVerification()
                                        .addOnSuccessListener {
                                            isBusy = false
                                            deleteEmailVerificationSent = true
                                            isError = false
                                            statusText = "Verification email sent to $accountEmail. Open it, verify, and complete the checks below."
                                        }
                                        .addOnFailureListener { e ->
                                            isBusy = false
                                            isError = true
                                            statusText = e.localizedMessage ?: "Failed to send verification email."
                                        }
                                }
                                .addOnFailureListener { e ->
                                    isBusy = false
                                    isError = true
                                    statusText = e.localizedMessage ?: "Password verification failed."
                                }
                        }
                    ) {
                        Text(if (deleteEmailVerificationSent) "Resend Verification Email" else "Send Verification Email")
                    }

                    if (deleteEmailVerificationSent) {
                        Text(
                            "Verification email sent. Confirm the link in your inbox, then tap Confirm Delete.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (effectivePasscodeEnabled) {
                        OutlinedTextField(
                            value = deleteAccountPasscodeInput,
                            onValueChange = { deleteAccountPasscodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("App Passcode (Required)") },
                            singleLine = true,
                            enabled = !isBusy,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (effectiveTwoFactorEnabled) {
                        OutlinedTextField(
                            value = deleteAccountTwoFactorInput,
                            onValueChange = { deleteAccountTwoFactorInput = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("2FA Security Code (Required)") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!effectivePasscodeEnabled && !effectiveTwoFactorEnabled) {
                        Text(
                            "Note: Neither Passcode nor 2FA is currently active on this account; enable Passcode or 2FA first for stronger protection, or type DELETE below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = deleteFinalPhraseInput,
                        onValueChange = { deleteFinalPhraseInput = it.trim() },
                        label = { Text("Type DELETE to confirm") },
                        singleLine = true,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val user = auth.currentUser
                        val emailStr = user?.email.orEmpty().trim()
                        val typedEmail = deleteAccountEmailConfirm.trim()
                        val pwdStr = deleteAccountPassword

                        if (user == null || emailStr.isBlank()) {
                            isError = true
                            statusText = "No signed-in account found."
                            showDeleteAccountConfirm = false
                            return@Button
                        }
                        if (!typedEmail.equals(emailStr, ignoreCase = true)) {
                            isError = true
                            statusText = "Confirm your exact account email address."
                            return@Button
                        }
                        if (pwdStr.isBlank()) {
                            isError = true
                            statusText = "Enter your current password."
                            return@Button
                        }
                        if (!deleteEmailVerificationSent) {
                            isError = true
                            statusText = "Send and confirm the email verification first."
                            return@Button
                        }
                        if (effectivePasscodeEnabled && deleteAccountPasscodeInput.trim() != effectivePasscodeValue.trim()) {
                            isError = true
                            statusText = "Invalid App Passcode."
                            return@Button
                        }
                        if (effectiveTwoFactorEnabled && deleteAccountTwoFactorInput.trim() != initialSettings.twoFactorCode.trim()) {
                            isError = true
                            statusText = "Invalid 2FA Security Code."
                            return@Button
                        }
                        if (!effectivePasscodeEnabled && !effectiveTwoFactorEnabled) {
                            isError = true
                            statusText = "Passcode or 2FA must be enabled before permanently deleting this account."
                            return@Button
                        }
                        if (!deleteFinalPhraseInput.equals("DELETE", ignoreCase = false)) {
                            isError = true
                            statusText = "Type DELETE in capital letters to confirm."
                            return@Button
                        }

                        isBusy = true
                        statusText = null
                        val cred = EmailAuthProvider.getCredential(emailStr, pwdStr)
                        user.reauthenticate(cred)
                            .addOnSuccessListener {
                                user.reload().addOnCompleteListener {
                                    if (!user.isEmailVerified) {
                                        isBusy = false
                                        isError = true
                                        statusText = "Please verify your email in your inbox first, then try again."
                                        return@addOnCompleteListener
                                    }
                                    val targetUid = currentUid.ifBlank { user.uid }
                                    val userDoc = db.collection("users").document(targetUid)
                                    userDoc.collection("sessions").get().addOnCompleteListener { sessSnap ->
                                        val batch = db.batch()
                                        sessSnap.result?.documents?.forEach { batch.delete(it.reference) }
                                        userDoc.collection("securityAlerts").get().addOnCompleteListener { alertSnap ->
                                            alertSnap.result?.documents?.forEach { batch.delete(it.reference) }
                                            batch.delete(userDoc)
                                            batch.commit().addOnCompleteListener {
                                                user.delete()
                                                    .addOnSuccessListener {
                                                        isBusy = false
                                                        showDeleteAccountConfirm = false
                                                        onDismiss()
                                                        onAccountDeleted()
                                                    }
                                                    .addOnFailureListener { e ->
                                                        isBusy = false
                                                        showDeleteAccountConfirm = false
                                                        isError = true
                                                        statusText = e.localizedMessage ?: "Failed to delete auth account."
                                                    }
                                            }
                                        }
                                    }
                                }
                            }
                            .addOnFailureListener { e ->
                                isBusy = false
                                isError = true
                                statusText = e.localizedMessage ?: "Password verification failed."
                            }
                    }
                ) {
                    Text("Confirm Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = { showDeleteAccountConfirm = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun PasscodeLockScreenDialog(
    expectedPasscode: String,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    var entry by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("Pulse Passcode Lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter your passcode to unlock Pulse.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = entry,
                    onValueChange = {
                        entry = it.filter { ch -> ch.isDigit() }.take(6)
                        errorMsg = null
                    },
                    label = { Text("Passcode") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (entry.trim() == expectedPasscode.trim()) {
                    onUnlocked()
                } else {
                    errorMsg = "Incorrect passcode."
                }
            }) { Text("Unlock") }
        },
        dismissButton = {
            TextButton(onClick = onSignOut) { Text("Sign Out") }
        }
    )
}
