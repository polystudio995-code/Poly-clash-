package com.example.game.diepio

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

enum class CreatorVideoPlatform(val label: String) {
    YOUTUBE("YouTube"),
    YOUTUBE_SHORTS("Shorts"),
    INSTAGRAM_REELS("Reels");

    companion object {
        fun fromStored(value: String?): CreatorVideoPlatform =
            entries.firstOrNull { it.name == value } ?: YOUTUBE
    }
}

data class CreatorRewardMilestone(
    val id: String,
    val targetViews: Long,
    val coinReward: Int
)

val CREATOR_REWARD_MILESTONES: List<CreatorRewardMilestone> = listOf(
    CreatorRewardMilestone(id = "views_1k", targetViews = 1_000L, coinReward = 1_000),
    CreatorRewardMilestone(id = "views_10k", targetViews = 10_000L, coinReward = 5_000),
    CreatorRewardMilestone(id = "views_50k", targetViews = 50_000L, coinReward = 25_000),
    CreatorRewardMilestone(id = "views_100k", targetViews = 100_000L, coinReward = 50_000),
    CreatorRewardMilestone(id = "views_500k", targetViews = 500_000L, coinReward = 250_000)
)

enum class MilestoneStatus {
    LOCKED,
    CLAIM,
    CLAIMED
}

data class SubmittedCreatorVideo(
    val url: String,
    val platform: CreatorVideoPlatform,
    val views: Long,
    val submittedAtMs: Long
)

data class CreatorRewardsState(
    val videos: List<SubmittedCreatorVideo> = emptyList(),
    val claimedMilestoneIds: Set<String> = emptySet(),
    val totalCoinsEarned: Int = 0,
    val statusMessage: String? = null,
    val isError: Boolean = false
) {
    val totalViews: Long
        get() = videos.sumOf { it.views }

    fun statusFor(milestone: CreatorRewardMilestone): MilestoneStatus = when {
        milestone.id in claimedMilestoneIds -> MilestoneStatus.CLAIMED
        totalViews >= milestone.targetViews -> MilestoneStatus.CLAIM
        else -> MilestoneStatus.LOCKED
    }
}

object CreatorVideoValidator {
    fun detectPlatform(rawUrl: String): CreatorVideoPlatform? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank() || trimmed.length > 512) return null
        if (trimmed.any { it.isISOControl() || it.isWhitespace() }) return null
        val url = trimmed.lowercase()
        val normalized = when {
            url.startsWith("https://") -> url
            url.startsWith("http://") -> "https://" + url.removePrefix("http://")
            url.contains("://") -> return null
            else -> "https://$url"
        }
        val authority = normalized
            .removePrefix("https://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
        // Block userinfo spoofing like youtube.com@evil.example
        if (authority.contains("@")) return null
        val host = authority
            .substringBefore(":")
            .removePrefix("www.")
            .removePrefix("m.")

        return when {
            host == "youtube.com" || host == "youtu.be" || host == "studio.youtube.com" -> {
                if (normalized.contains("/shorts/")) CreatorVideoPlatform.YOUTUBE_SHORTS
                else CreatorVideoPlatform.YOUTUBE
            }
            host == "instagram.com" && (normalized.contains("/reel/") || normalized.contains("/reels/")) -> {
                CreatorVideoPlatform.INSTAGRAM_REELS
            }
            else -> null
        }
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().filterNot { it.isISOControl() }.take(512)
        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> "https://$trimmed"
        }
    }

    fun initialSimulatedViews(normalizedUrl: String, existingVideoCount: Int): Long {
        val hash = abs(normalizedUrl.lowercase().hashCode())
        val base = 1_150L + (hash % 4_850L)
        val bonus = (existingVideoCount.coerceAtMost(8) * 650L)
        return base + bonus
    }

    fun simulatedRefreshBoost(videoUrl: String, currentViews: Long): Long {
        val hash = abs((videoUrl + currentViews.toString()).hashCode())
        val gain = 850L + (hash % 4_500L)
        return (currentViews + gain).coerceAtMost(2_000_000L)
    }
}

object CreatorRewardsStorage {
    const val PREFS_KEY = "creator_rewards_state_json"

    fun encode(state: CreatorRewardsState): String {
        val root = JSONObject()
        val videosArray = JSONArray()
        for (v in state.videos) {
            val obj = JSONObject()
            obj.put("url", v.url)
            obj.put("platform", v.platform.name)
            obj.put("views", v.views)
            obj.put("submittedAtMs", v.submittedAtMs)
            videosArray.put(obj)
        }
        val claimedArray = JSONArray()
        for (id in state.claimedMilestoneIds) {
            claimedArray.put(id)
        }
        root.put("videos", videosArray)
        root.put("claimedIds", claimedArray)
        root.put("totalCoinsEarned", state.totalCoinsEarned)
        return root.toString()
    }

    fun decode(raw: String?): CreatorRewardsState {
        if (raw.isNullOrBlank()) return CreatorRewardsState()
        return runCatching {
            val root = JSONObject(raw)
            val videos = mutableListOf<SubmittedCreatorVideo>()
            val videosArray = root.optJSONArray("videos")
            if (videosArray != null) {
                for (i in 0 until videosArray.length()) {
                    val obj = videosArray.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isEmpty()) continue
                    videos.add(
                        SubmittedCreatorVideo(
                            url = url,
                            platform = CreatorVideoPlatform.fromStored(obj.optString("platform")),
                            views = obj.optLong("views", 0L).coerceAtLeast(0L),
                            submittedAtMs = obj.optLong("submittedAtMs", 0L)
                        )
                    )
                }
            }
            val claimedIds = mutableSetOf<String>()
            val claimedArray = root.optJSONArray("claimedIds")
            if (claimedArray != null) {
                for (i in 0 until claimedArray.length()) {
                    val id = claimedArray.optString(i).trim()
                    if (id.isNotEmpty()) claimedIds.add(id)
                }
            }
            val totalEarned = root.optInt("totalCoinsEarned", 0).coerceAtLeast(0)
            CreatorRewardsState(
                videos = videos,
                claimedMilestoneIds = claimedIds,
                totalCoinsEarned = totalEarned
            )
        }.getOrElse { CreatorRewardsState() }
    }
}
