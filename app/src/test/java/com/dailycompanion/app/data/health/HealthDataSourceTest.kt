package com.dailycompanion.app.data.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthDataSourceTest {

    @Test
    fun fromKey_mapsKnownKeysAndFallsBackToAuto() {
        assertEquals(HealthDataSource.AUTO, HealthDataSource.fromKey("health_connect"))
        assertEquals(HealthDataSource.HUAWEI, HealthDataSource.fromKey("huawei"))
        assertEquals(HealthDataSource.XIAOMI, HealthDataSource.fromKey("xiaomi"))
        assertEquals(HealthDataSource.MANUAL, HealthDataSource.fromKey("manual"))
        assertEquals(HealthDataSource.AUTO, HealthDataSource.fromKey(null))
        assertEquals(HealthDataSource.AUTO, HealthDataSource.fromKey("unknown"))
        assertEquals(HealthDataSource.AUTO, HealthDataSource.fromKey(""))
    }

    @Test
    fun labelsAndPackages_matchProviderExpectations() {
        assertEquals(listOf("health_connect", "huawei", "xiaomi", "manual"), HealthDataSource.selectable.map { it.key })
        assertTrue(HealthDataSource.HUAWEI.dataOriginPackages.contains("com.huawei.health"))
        assertTrue(HealthDataSource.XIAOMI.dataOriginPackages.contains("com.xiaomi.wearable"))
        assertTrue(HealthDataSource.AUTO.dataOriginPackages.isEmpty())
        assertTrue(HealthDataSource.MANUAL.dataOriginPackages.isEmpty())
    }
}
