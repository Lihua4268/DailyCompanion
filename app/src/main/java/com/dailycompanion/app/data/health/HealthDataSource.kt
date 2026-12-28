package com.dailycompanion.app.data.health

/**
 * 健康数据来源。
 * 华为运动健康 / 小米运动健康在 Android 上通过系统 Health Connect 对外共享数据，
 * 因此这里按 Health Connect 的记录来源包名（dataOrigin）过滤，只取其写入的数据；
 * 若机型/版本不支持或未开启同步，会自动降级为手动录入数据。
 */
enum class HealthDataSource(
    val key: String,
    val label: String,
    val dataOriginPackages: Set<String>
) {
    AUTO("health_connect", "系统 Health Connect", emptySet()),
    HUAWEI("huawei", "华为运动健康", setOf("com.huawei.health", "com.huawei.health.device")),
    XIAOMI("xiaomi", "小米运动健康", setOf("com.xiaomi.wearable", "com.xiaomi.hm.health")),
    MANUAL("manual", "手动录入", emptySet());

    companion object {
        val selectable: List<HealthDataSource> = listOf(AUTO, HUAWEI, XIAOMI, MANUAL)

        fun fromKey(key: String?): HealthDataSource =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}
