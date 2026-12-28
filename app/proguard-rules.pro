# 业务数据层 / 领域层（Room 实体、DAO、AI/天气服务、课表解析）整体保留，避免反射与泛型签名被裁剪
-keep class com.dailycompanion.app.data.** { *; }
-keep class com.dailycompanion.app.domain.** { *; }
-keep class com.dailycompanion.app.scheduler.** { *; }

# Room 生成的数据库实现
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Health Connect 客户端内部使用反射与 protobuf，保守保留以避免 R8 裁剪运行时类
-keep class androidx.health.** { *; }
-dontwarn androidx.health.**

# WorkManager 通过反射实例化 Worker
-keep class * extends androidx.work.ListenableWorker { *; }
