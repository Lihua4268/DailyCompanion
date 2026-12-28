# 时光日伴（DailyCompanion）

一个基于 Kotlin + Jetpack Compose 写的 Android 校园生活关怀与时间管理应用。数据默认全部保存在本机 SQLite（Room），可自己填入任意 OpenAI 兼容的 API Key 来生成个性化问候、周报和可执行小建议；没填 Key 或断网时，也会用内置的 1400+ 条分池语料和本地规则兜底。

当前版本：**`v2.1.0`**（`minSdk 26` / `targetSdk 35` / `compileSdk 35`）

---

## 视觉预览

v2.0 – v2.1 重构为偏 Apple HIG / Cupertino 的清爽分组卡片风格，配合 `MotionTokens` 双轨非线性物理弹簧动效，开屏融入了东南大学四牌楼校区大礼堂与门前涌泉的晨曦插画，并严格遵循「每个界面同屏不超过 2 张图片」的克制原则。

| 开屏主视觉（东南大学大礼堂） | 昼夜天气头图 · 晨光 / 暮色 |
| :---: | :---: |
| <img src="design-assets/img_splash_seu.jpg" width="210" alt="东南大学大礼堂开屏插画" /> | <img src="design-assets/img_home_day.jpg" width="320" alt="白昼晴空头图" /><br/><img src="design-assets/img_home_night.jpg" width="320" alt="夜间星月头图" /> |

| 月历 · 四季银杏梧桐 | 提醒 / 倒数日 · 晨曦沙漏 | 课表 · 阳光自习桌 | 设置 · AI 柔光极光 |
| :---: | :---: | :---: | :---: |
| <img src="design-assets/img_calendar_header.jpg" width="180" alt="月历头图" /> | <img src="design-assets/img_countdown_header.jpg" width="180" alt="倒数日头图" /> | <img src="design-assets/img_timetable_header.jpg" width="180" alt="课表头图" /> | <img src="design-assets/img_settings_aurora.jpg" width="180" alt="AI 极光头图" /> |

---

## 主要功能

- **作息定时推送与实时关怀**：自定义每天「开始工作 / 结束工作」时间与免打扰时段（支持跨午夜），到点自动聚合天气、健康、课表、随手记与倒数日发送通知；通知栏支持「换一条 / 记一笔」，首页也可点「实时推送」立即生成。
- **AI 驱动祝福 + 可执行动作**：兼容 OpenAI `/chat/completions` 接口（内置 DeepSeek、通义千问、硅基流动、OpenAI、Gemini 预设），支持配置主备双接口自动容错；API Key 经 Android Keystore 的 `AES-256-GCM` 加密保存。生成正文的同时可给出白名单动作建议（新建提醒、补记生活记录、添加倒数日），由用户确认后一键执行。
- **反馈闭环与千条离线语料**：每条祝福支持「有用 / 换一条 / 不像我」，最近 200 条反馈会在本机统计成偏好画像注入提示词；无 Key 或断网时走 1400+ 条去重分池语料与 6 种关怀状态规则（`LocalMoodAnalyzer`）。
- **天气与主动定位**：接入免 Key 的 Open-Meteo 天气与温差预报；授权定位后主动获取坐标并通过 Geocoder 反解城市名，也支持手动搜索/切换城市。
- **健康数据与睡眠分期**：接入 Android Health Connect，支持「系统自动汇总 / 华为运动健康 / 小米运动健康 / 手动录入」四源切换；支持解析深睡、浅睡、REM、清醒分期结构，并绘制近 7 天步数与睡眠趋势图。
- **连续时间轴课表与教学周**：移除固定节次，按 `07:00–21:00` 真实时长比例布局；支持开学首周周一对齐、单双周过滤、时间冲突确认、点击空白时段加课与编辑；导入接口自动识别 `.ics` / JSON / CSV。
- **月历、提醒与倒数日**：月历视图圆点汇总日程、课表与 15 项随手记（喝咖啡、剧烈运动、自定义饮水毫升数等）；提醒支持单次 / 每天 / 工作日及通知栏「稍后 10 分钟」；倒数日支持置顶与融入 AI 关怀。
- **安全护栏、撤销与备份**：内置 `SafetyGuard` 危机词识别与求助提示（12356、学校心理中心、120/110）；增删课程/记录/提醒/倒数日/祝福支持 Snackbar 撤销；支持导出/导入不含 API Key 的 JSON 全量备份。
- **Cupertino UI 与非线性物理动效**：全局采用 `#F2F2F7` 分组背景 + `0.5dp` 细描边无阴影圆角卡片、滑动胶囊分段控件与 `MotionTokens` 双轨弹簧引擎（空间位移欠阻尼回弹、颜色/透明度临界阻尼零过冲），按压缩放放在 `graphicsLayer` 绘制阶段执行，并开启 Android 14+ 预测式返回。

---

## JSON 课表导入示例

```json
[
  {
    "name": "人工智能导论",
    "dayOfWeek": 2,
    "startTime": "10:00",
    "endTime": "11:40",
    "location": "信息楼 305",
    "teacher": "王教授",
    "weekStart": 1,
    "weekEnd": 16,
    "weekType": "ALL"
  }
]
```

CSV 支持 `课程名,星期,开始时间,结束时间,地点,教师,起始周,结束周,单双周`（后三列可选）。

---

## 本地构建与签名

环境要求：**JDK 17** + **Android SDK 35**（`build-tools;35.0.0`），Gradle `8.10.2` / AGP `8.7.2` / Kotlin `2.0.21`。

```bash
git clone https://github.com/Lihua4268/DailyCompanion.git
cd DailyCompanion

./gradlew testDebugUnitTest   # 纯 JVM 单元测试
./gradlew assembleDebug       # 构建测试包
./gradlew assembleRelease     # 构建正式包（开启 R8 混淆与资源压缩）
```

> Release 签名文件 `keystore/release.p12` 和 `keystore.properties` 已写入 `.gitignore`，不会提交到仓库。没有配置时 `assembleRelease` 会产出未签名 APK。如需自行签名，可生成一个 keystore 并在根目录新建 `keystore.properties`（字段：`storeFile`、`storePassword`、`keyAlias`、`keyPassword`、`storeType=PKCS12`）：
>
> ```bash
> keytool -genkeypair -v -keystore keystore/release.p12 -storetype PKCS12 \
>   -alias dailycompanion -keyalg RSA -keysize 2048 -validity 10950
> ```

---

## 自动化测试与 CI

`app/src/test/java/` 下共 **13 个测试类、72 个纯 JVM 用例**（无需模拟器），包含：

| 测试类 | 用例数 | 覆盖内容 |
| --- | :---: | --- |
| `MotionTokensTest` | 4 | 空间欠阻尼弹簧区间、特效临界阻尼（`1.0f`）、刚度阶梯、三阶贝塞尔端点与单调性 |
| `TeachingCalendarTest` | 6 | 开学日归一到周一、教学周计算、单/双周过滤、时间轴裁剪、课程冲突检测 |
| `TimetableImporterTest` | 9 | JSON / CSV / ICS 自动识别与解析、RRULE 展开去重、非法输入拒绝 |
| `AiActionCodecTest` | 5 | 动作 JSON 编解码、白名单、字段校验、去重与数量上限 |
| `LocalBlessingTest` | 11 | 离线组合器多样性、换一条必不同、上下文注入、六种关怀状态、语料审计 |
| `AiBlessingServiceTest` | 7 | 无 Key 兜底与本地动作、严格模式、模型返回解析、接口地址归一化 |
| `LocalActionSuggesterTest` | 6 | 睡眠不足 / 咖啡过量 / 久坐 / 临近倒数日动作建议与去重 |
| `DatabaseMigrationTest` | 3 | 真实 SQLite（`sqlite-jdbc`）执行 `v1 → v2 → v3 → v4` 迁移校验 |
| `WeeklyInsightsTest` | 5 | 本周窗口过滤、步数 / 睡眠 / 分期均值与周报提示词 |
| `PreferenceProfileTest` | 6 | 风格得分排序、长期画像摘要与反馈记忆规则 |
| `SafetyGuardTest` | 3 | 中英文危机词识别、日常文本不误报、求助文案校验 |
| `QuietHoursTest` | 5 | 同日与跨午夜免打扰、边界时刻与异常解析 |
| `HealthDataSourceTest` | 2 | 健康数据源映射与华为 / 小米 `dataOrigin` 包名 |

一键本地 CI：

```bash
# macOS / Linux / Git Bash
./scripts/ci-local.sh

# Windows PowerShell
powershell -ExecutionPolicy Bypass -File scripts\ci-local.ps1
```

GitHub Actions 工作流位于 `.github/workflows/android-ci.yml`，在 `ubuntu-latest` 上自动执行 `testDebugUnitTest` → `assembleDebug` → `assembleRelease` 并上传测试报告与 APK 产物。

> **Windows 中文路径提示**：`gradle.properties` 中的 `org.gradle.jvmargs` 不要加 `-Dfile.encoding=UTF-8`，否则中文 Windows 下 Gradle 测试 worker 的 classpath `@argfile`（UTF-8）与 Java 启动器（GBK）编码不一致，会触发 `ClassNotFoundException`。

---

## 更新日志与声明

- 完整版本演进记录（`v1.1.0 – v2.1.0`）：[时光日伴-更新日志-v2.1.0.md](时光日伴-更新日志-v2.1.0.md)（另有 Word 排版版 `时光日伴-更新日志-v2.1.0.docx`）。
- 边界声明：本应用为校园生活关怀与时间管理工具，不提供医疗诊断、心理治疗或用药建议；AI 生成内容仅供参考。
- 联系开发者：`lihua4268@outlook.com`
- 开源协议：[MIT License](LICENSE)
