package com.dailycompanion.app.domain

/** 离线推断出的当日关怀策略。 */
enum class CareMode(val label: String) {
    TIRED("需要休息"),
    OVERCAFFEINATED("咖啡因偏多"),
    STUDY_BUSY("学习节奏紧"),
    ENERGETIC("状态在线"),
    BALANCED("状态平稳"),
    GENTLE("日常关怀")
}
