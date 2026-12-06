package com.alhaq.amniquest.data.game

import kotlinx.serialization.Serializable

@Serializable
enum class Achievements(val xp:Int, val message: String) {
    THE_EARLY_FEW(1000,"For the people using AmniQuest from day 1")
}