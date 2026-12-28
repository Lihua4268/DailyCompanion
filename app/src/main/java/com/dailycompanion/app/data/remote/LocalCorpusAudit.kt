package com.dailycompanion.app.data.remote

/**
 * 离线语料质量审计：统计基础池 + 扩展池的模板数量、去重后数量与重复项。
 * 结果用于设置页展示，也可作为回归测试基线（重复项应为 0）。
 */
object LocalCorpusAudit {

    data class Report(
        val totalEntries: Int,
        val uniqueEntries: Int,
        val duplicateEntries: List<String>
    ) {
        val summary: String
            get() = "离线语料库：$totalEntries 条模板，去重后 $uniqueEntries 条独立句式" +
                if (duplicateEntries.isEmpty()) "（重复 0 条）" else "（重复 ${duplicateEntries.size} 条）"
    }

    fun report(): Report {
        val all = allPools().flatten()
        val seen = HashSet<String>()
        val dup = mutableListOf<String>()
        all.forEach { if (!seen.add(it)) dup.add(it) }
        return Report(
            totalEntries = all.size,
            uniqueEntries = seen.size,
            duplicateEntries = dup.distinct()
        )
    }

    fun summary(): String = report().summary

    private fun allPools(): List<List<String>> = listOf(
        mergePools(LocalBlessingData.workStartOpenings, LocalBlessingExtra.workStartOpenings),
        mergePools(LocalBlessingData.workEndOpenings, LocalBlessingExtra.workEndOpenings),
        mergePools(LocalBlessingData.manualOpenings, LocalBlessingExtra.manualOpenings),
        LocalBlessingData.morningManualOpenings,
        LocalBlessingData.noonManualOpenings,
        LocalBlessingData.afternoonManualOpenings,
        LocalBlessingData.eveningManualOpenings,
        LocalBlessingData.nightManualOpenings,
        mergePools(LocalBlessingData.endings, LocalBlessingExtra.endings),
        mergePools(LocalBlessingData.weatherRain, LocalBlessingExtra.weatherRain),
        mergePools(LocalBlessingData.weatherSnow, LocalBlessingExtra.weatherSnow),
        mergePools(LocalBlessingData.weatherClear, LocalBlessingExtra.weatherClear),
        mergePools(LocalBlessingData.weatherCloudy, LocalBlessingExtra.weatherCloudy),
        mergePools(LocalBlessingData.weatherFog, LocalBlessingExtra.weatherFog),
        LocalBlessingData.weatherGeneric,
        LocalBlessingExtra.weatherHot,
        LocalBlessingExtra.weatherCold,
        mergePools(LocalBlessingData.coffeeTips, LocalBlessingExtra.coffeeTips),
        mergePools(LocalBlessingData.coffeeOneEveningTips, LocalBlessingExtra.coffeeOneEveningTips),
        mergePools(LocalBlessingData.vigorousTips, LocalBlessingExtra.vigorousTips),
        mergePools(LocalBlessingData.sedentaryTips, LocalBlessingExtra.sedentaryTips),
        mergePools(LocalBlessingData.stepsMidTips, LocalBlessingExtra.stepsMidTips),
        mergePools(LocalBlessingData.stepsGoodTips, LocalBlessingExtra.stepsGoodTips),
        mergePools(LocalBlessingData.sleepTips, LocalBlessingExtra.sleepLowTips),
        mergePools(LocalBlessingData.sleepVeryLowTips, LocalBlessingExtra.sleepVeryLowTips),
        mergePools(LocalBlessingData.sleepGoodTips, LocalBlessingExtra.sleepGoodTips),
        mergePools(LocalBlessingData.courseMorningTips, LocalBlessingExtra.courseEarlyTips),
        mergePools(LocalBlessingData.courseSingleTips, LocalBlessingExtra.courseSingleTips),
        mergePools(LocalBlessingData.courseManyTips, LocalBlessingExtra.courseManyTips),
        mergePools(LocalBlessingData.courseDefaultTips, LocalBlessingExtra.courseDefaultTips),
        mergePools(LocalBlessingData.reminderTips, LocalBlessingExtra.reminderTips),
        mergePools(LocalBlessingData.countdownTodayTips, LocalBlessingExtra.countdownTodayTips),
        mergePools(LocalBlessingData.countdownSoonTips, LocalBlessingExtra.countdownSoonTips),
        mergePools(LocalBlessingData.countdownMidTips, LocalBlessingExtra.countdownMidTips),
        mergePools(LocalBlessingData.countdownFarTips, LocalBlessingExtra.countdownFarTips),
        mergePools(LocalBlessingData.genericTips, LocalBlessingExtra.genericTips),
        mergePools(LocalBlessingData.waterTips, LocalBlessingExtra.waterTips)
    )
}
