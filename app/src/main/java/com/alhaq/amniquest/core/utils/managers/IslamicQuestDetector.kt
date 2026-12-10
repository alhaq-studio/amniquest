package com.alhaq.amniquest.core.utils.managers

import com.alhaq.amniquest.data.CommonQuestInfo

object IslamicQuestDetector {
    private val islamicKeywords = listOf(
        "fajr",
        "dhuhr",
        "asr",
        "maghrib",
        "isha",
        "tahajjud",
        "jumuah",
        "jumu'ah",
        "quran",
        "qur'an",
        "adhkar",
        "muhasabah",
        "shukr",
        "salah",
        "dhikr",
        "istighfar"
    )

    fun isIslamicQuest(quest: CommonQuestInfo): Boolean {
        val text = "${quest.title} ${quest.instructions}".lowercase()
        return islamicKeywords.any { keyword -> text.contains(keyword) }
    }

    fun hasActiveIslamicQuest(quests: Collection<CommonQuestInfo>): Boolean {
        return quests.any { !it.is_destroyed && isIslamicQuest(it) }
    }
}
