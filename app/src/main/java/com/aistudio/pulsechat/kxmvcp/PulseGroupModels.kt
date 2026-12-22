package com.aistudio.pulsechat.kxmvcp

import kotlin.math.roundToInt

enum class PulseGroupVisibility(val wireValue: String, val label: String) {
    PRIVATE_CIRCLE("private", "Private Circle"),
    OPEN_GROUP("public", "Open Group");

    companion object {
        fun fromWire(value: String?): PulseGroupVisibility {
            return entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
                ?: PRIVATE_CIRCLE
        }
    }
}

enum class PulseHistoryMode(val wireValue: String, val label: String) {
    HIDDEN("hidden", "Hidden for New Members"),
    VISIBLE("visible", "Visible to New Members");

    companion object {
        fun fromWire(value: String?): PulseHistoryMode {
            return entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
                ?: HIDDEN
        }
    }
}

enum class PulseGroupRole(val wireValue: String, val badgeLabel: String) {
    FOUNDER("founder", "Founder"),
    CO_ADMIN("co_admin", "Co-Admin"),
    MODERATOR("moderator", "Moderator"),
    MEMBER("member", "Member");

    companion object {
        fun fromWire(value: String?): PulseGroupRole {
            return entries.firstOrNull {
                it.wireValue.equals(value, ignoreCase = true) ||
                    it.badgeLabel.equals(value, ignoreCase = true)
            } ?: MEMBER
        }
    }
}

enum class PulseAnalyticsRange(val wireValue: String, val label: String) {
    DAYS_7("7d", "7 Days"),
    DAYS_30("30d", "30 Days")
}

data class PulseGroupMemberItem(
    val uid: String,
    val displayName: String,
    val handleOrStatus: String = "",
    val role: PulseGroupRole = PulseGroupRole.MEMBER,
    val isOnline: Boolean = false,
    val messagesSent: Int = 0,
    val joinedVia: String = ""
) {
    val isAdminOrMod: Boolean
        get() = role == PulseGroupRole.FOUNDER ||
            role == PulseGroupRole.CO_ADMIN ||
            role == PulseGroupRole.MODERATOR

    val subtitleText: String
        get() {
            val base = if (isOnline) "online" else handleOrStatus.ifBlank { "member" }
            return if (joinedVia.isNotBlank()) "$base • via $joinedVia" else base
        }
}

data class PulseGroupDashboardMetrics(
    val totalTexts: Int = 0,
    val previousPeriodTexts: Int = 0,
    val activeParticipants: Int = 0,
    val previousActiveParticipants: Int = 0,
    val mediaAndLinksCount: Int = 0,
    val previousMediaAndLinksCount: Int = 0,
    val dailyTextBuckets: List<Int> = emptyList()
) {
    val textChangePercent: Int
        get() = computePercentChange(totalTexts, previousPeriodTexts)

    val activeParticipantsChangePercent: Int
        get() = computePercentChange(activeParticipants, previousActiveParticipants)

    val mediaChangePercent: Int
        get() = computePercentChange(mediaAndLinksCount, previousMediaAndLinksCount)

    fun participationRatePercent(totalMembers: Int): Int {
        val safeMembers = totalMembers.coerceAtLeast(1)
        val ratio = (activeParticipants.toFloat() / safeMembers.toFloat()).coerceIn(0f, 1f)
        return (ratio * 100f).roundToInt()
    }

    companion object {
        fun computePercentChange(current: Int, previous: Int): Int {
            if (previous <= 0) return if (current > 0) 100 else 0
            return (((current - previous).toDouble() / previous.toDouble()) * 100.0).roundToInt()
        }
    }
}

data class PulseGroupInfoState(
    val groupId: String,
    val title: String,
    val description: String = "",
    val photoUrl: String = "",
    val joinCode: String = "",
    val visibility: PulseGroupVisibility = PulseGroupVisibility.PRIVATE_CIRCLE,
    val historyMode: PulseHistoryMode = PulseHistoryMode.HIDDEN,
    val threadsEnabled: Boolean = false,
    val reactionsModeLabel: String = "All",
    val welcomeMessageEnabled: Boolean = false,
    val allowedPermissionsCount: Int = 14,
    val totalPermissionsCount: Int = 15,
    val activeInviteLinksCount: Int = 1,
    val adminsCount: Int = 1,
    val membersCount: Int = 1,
    val linkedHubName: String? = null,
    val isMuted: Boolean = false,
    val autoDeleteOption: AutoDeleteOption = AutoDeleteOption.OFF,
    val members: List<PulseGroupMemberItem> = emptyList(),
    val metrics7d: PulseGroupDashboardMetrics = PulseGroupDashboardMetrics(),
    val metrics30d: PulseGroupDashboardMetrics = PulseGroupDashboardMetrics()
) {
    fun toFirestoreMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any>(
            "title" to title.trim(),
            "description" to description.trim(),
            "photoUrl" to photoUrl.trim(),
            "joinCode" to joinCode.trim(),
            "visibility" to visibility.wireValue,
            "historyMode" to historyMode.wireValue,
            "threadsEnabled" to threadsEnabled,
            "reactionsModeLabel" to reactionsModeLabel,
            "welcomeMessageEnabled" to welcomeMessageEnabled,
            "allowedPermissionsCount" to allowedPermissionsCount,
            "totalPermissionsCount" to totalPermissionsCount,
            "activeInviteLinksCount" to activeInviteLinksCount,
            "adminsCount" to adminsCount,
            "membersCount" to membersCount,
            "isMuted" to isMuted,
            "autoDeleteSeconds" to autoDeleteOption.seconds
        )
        if (!linkedHubName.isNullOrBlank()) {
            base["linkedHubName"] = linkedHubName.trim()
        }
        return base
    }
}
