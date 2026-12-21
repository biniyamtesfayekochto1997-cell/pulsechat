package com.aistudio.pulsechat.kxmvcp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

internal data class DeduplicatedBlockedItem(
    val canonicalKey: String,
    val displayLabel: String,
    val allMatchingEntries: List<String>,
    val resolvedUid: String
)

internal fun deduplicateBlockedEntries(
    rawEntries: Collection<String>,
    knownUsers: List<TelegramProfileInfo>
): List<DeduplicatedBlockedItem> {
    val grouped = linkedMapOf<String, MutableList<String>>()
    val uidByGroup = mutableMapOf<String, String>()
    val labelByGroup = mutableMapOf<String, String>()

    rawEntries.map { it.trim() }.filter { it.isNotEmpty() }.forEach { entry ->
        val matchedUser = knownUsers.firstOrNull { u ->
            u.uid.equals(entry, ignoreCase = true) ||
                u.username.equals(entry, ignoreCase = true) ||
                u.displayName.equals(entry, ignoreCase = true) ||
                (normalizeUserKey(u.username).isNotBlank() && normalizeUserKey(u.username) == normalizeUserKey(entry))
        }
        val groupKey = when {
            matchedUser != null && matchedUser.uid.isNotBlank() -> "uid:${matchedUser.uid}"
            else -> "raw:${normalizeUserKey(entry).ifBlank { entry.lowercase() }}"
        }
        val list = grouped.getOrPut(groupKey) { mutableListOf() }
        if (!list.contains(entry)) list.add(entry)

        if (matchedUser != null) {
            uidByGroup[groupKey] = matchedUser.uid
            val namePart = matchedUser.displayName.ifBlank { matchedUser.username }.ifBlank { entry }
            val handlePart = matchedUser.username.takeIf { it.isNotBlank() }
            labelByGroup[groupKey] = if (handlePart != null && !namePart.contains(handlePart, ignoreCase = true)) {
                "$namePart ($handlePart)"
            } else {
                namePart
            }
        } else if (!labelByGroup.containsKey(groupKey)) {
            labelByGroup[groupKey] = entry
        }
    }

    return grouped.map { (groupKey, entries) ->
        DeduplicatedBlockedItem(
            canonicalKey = groupKey,
            displayLabel = labelByGroup[groupKey] ?: entries.first(),
            allMatchingEntries = entries,
            resolvedUid = uidByGroup[groupKey].orEmpty()
        )
    }
}

internal fun syncDmBlockStateInFirestore(
    db: FirebaseFirestore,
    currentUserId: String,
    targetUid: String,
    currentUserName: String,
    blockNow: Boolean
) {
    if (currentUserId.isBlank() || targetUid.isBlank() || currentUserId == targetUid) return
    val dmId = dmRoomIdForPair(currentUserId, targetUid)
    val updates = if (blockNow) {
        mapOf(
            "blockedByUid" to currentUserId,
            "blockedByName" to currentUserName,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    } else {
        mapOf(
            "blockedByUid" to "",
            "blockedByName" to "",
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
    db.collection("rooms").document(dmId).set(updates, SetOptions.merge())
}

@Composable
internal fun PulseBlockedUsersDialog(
    blockedEntries: List<String>,
    knownUsers: List<TelegramProfileInfo>,
    onUnblockEntries: (entriesToRemove: List<String>, resolvedUid: String) -> Unit,
    onDismiss: () -> Unit
) {
    val items = remember(blockedEntries, knownUsers) {
        deduplicateBlockedEntries(blockedEntries, knownUsers)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Blocked Users (${items.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (items.isEmpty()) {
                Text(
                    text = "No blocked users.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.canonicalKey }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.displayLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onUnblockEntries(item.allMatchingEntries, item.resolvedUid) },
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text("Unblock", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
internal fun PeerOptionCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
