package com.aistudio.pulsechat.kxmvcp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
    val autoDeleteOption: AutoDeleteOption = AutoDeleteOption.OFF,
    val passcodeEnabled: Boolean = false,
    val passcodeValue: String = "",
    val passcodeLockTiming: PasscodeLockTiming = PasscodeLockTiming.IMMEDIATELY,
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
    onAccountDeleted: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Account, 1 = Privacy & Lock

    // Account: Change Email & Password
    var currentEmail by remember { mutableStateOf(auth.currentUser?.email.orEmpty()) }
    var newEmailInput by remember { mutableStateOf("") }
    var emailConfirmPassword by remember { mutableStateOf("") }

    var oldPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmNewPasswordInput by remember { mutableStateOf("") }

    // Permanent Account Deletion
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var deleteAccountPassword by remember { mutableStateOf("") }

    // Privacy & Security: Passcode, Auto-Delete, Last Seen, Extras
    var lastSeenAudience by remember { mutableStateOf(initialSettings.lastSeenAudience) }
    var autoDeleteOption by remember { mutableStateOf(initialSettings.autoDeleteOption) }
    var passcodeEnabled by remember { mutableStateOf(initialSettings.passcodeEnabled) }
    var passcodeInput by remember { mutableStateOf(initialSettings.passcodeValue) }
    var passcodeTiming by remember { mutableStateOf(initialSettings.passcodeLockTiming) }
    var readReceipts by remember { mutableStateOf(initialSettings.readReceiptsEnabled) }
    var groupInvites by remember { mutableStateOf(initialSettings.allowGroupChannelInvites) }

    var statusText by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                            if (user == null || user.email.isNullOrBlank()) {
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
                            val cred = EmailAuthProvider.getCredential(user.email!!, oldPasswordInput)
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
                        "Permanently deletes your account, profile record, sessions, and authentication access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            deleteAccountPassword = ""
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PasscodeLockTiming.entries.forEach { timing ->
                                FilterChip(
                                    selected = passcodeTiming == timing,
                                    onClick = { passcodeTiming = timing },
                                    label = { Text(timing.label) }
                                )
                            }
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

                    Button(
                        onClick = {
                            if (passcodeEnabled && passcodeInput.length < 4) {
                                isError = true
                                statusText = "Passcode must be 4 to 6 digits."
                                return@Button
                            }
                            val cleanCode = if (passcodeEnabled) passcodeInput.trim() else ""
                            val updatedState = PulsePrivacySettingsState(
                                lastSeenAudience = lastSeenAudience,
                                autoDeleteOption = autoDeleteOption,
                                passcodeEnabled = passcodeEnabled,
                                passcodeValue = cleanCode,
                                passcodeLockTiming = passcodeTiming,
                                readReceiptsEnabled = readReceipts,
                                allowGroupChannelInvites = groupInvites
                            )
                            onSettingsUpdated(updatedState)
                            if (currentUid.isNotBlank()) {
                                db.collection("users").document(currentUid).set(
                                    mapOf(
                                        "lastSeenAudience" to lastSeenAudience.wireValue,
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
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showDeleteAccountConfirm = false },
            title = { Text("Permanently Delete Account?", color = MaterialTheme.colorScheme.error) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This action cannot be undone. Enter your current password to permanently delete your account and remove your profile data.",
                        style = MaterialTheme.typography.bodyMedium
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
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val user = auth.currentUser
                        val emailStr = user?.email.orEmpty().trim()
                        val pwdStr = deleteAccountPassword
                        if (user == null || emailStr.isBlank()) {
                            isError = true
                            statusText = "No signed-in account found."
                            showDeleteAccountConfirm = false
                            return@Button
                        }
                        if (pwdStr.isBlank()) {
                            isError = true
                            statusText = "Enter your current password to delete the account."
                            return@Button
                        }
                        isBusy = true
                        statusText = null
                        val cred = EmailAuthProvider.getCredential(emailStr, pwdStr)
                        user.reauthenticate(cred)
                            .addOnSuccessListener {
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
