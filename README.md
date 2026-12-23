<p align="center">
  <img src="./docs/icon.png" alt="魔法定位软件图标" width="128" />
</p>

<h1 align="center">魔法定位（MagicLocation）</h1>

<p align="center">基于 Android 官方“模拟位置”接口的轻量级定位模拟工具，无需 Root</p>

## 项目简介与作用

**魔法定位**（应用 ID：`com.magiclocation.app`，中文名：魔法定位）是一款 Android 平台的模拟定位应用。它通过 Android 系统开放的测试位置提供器（Mock Location / Test Provider）接口，把指定的经纬度、移动速度、行进方向和精度持续注入系统定位服务，让读取系统位置的其他应用获取到你设定的坐标。

它的主要用途包括：

- **开发与测试定位功能**：在不移动真实位置的情况下，测试地图、打卡 Demo、附近服务、距离计算、路径追踪等依赖定位的功能。
- **位置演示与交互体验**：在任意地点演示基于位置的应用界面，或用方向键模拟真实走动。
- **轨迹与平滑移动模拟**：模拟从起点到终点的连续移动过程，而不只是固定在一个坐标点。

本项目是一个普通 APK 应用，**不是 Xposed / Root 模块**，不修改系统框架或其他应用的进程，所有能力都来自 Android 公开 SDK 接口。

## 核心功能

- **两种移动模式**
  - **单点传送（JUMP）**：立即切换到目标经纬度并保持不变；运行中修改坐标可一键“传送到此位置”。
  - **平滑移动（ROUTE）**：从当前位置出发，按设定的移动时长（界面可选 5～300 秒）平滑插值移动到目标点，自动计算速度、方位角（bearing）和剩余时间；可随时点击“停在当前位置”或中途更改目标。

- **灵活的坐标输入与粘贴**
  - 手动输入纬度（-90～90）和经度（-180～180），带格式与范围校验。
  - 支持从剪贴板一键粘贴坐标，兼容中英文逗号、空格及括号包裹的“纬度, 经度”格式。
  - 支持一键复制当前坐标或完整的定位诊断信息，方便排查问题。

- **方向微调与悬浮方向键**
  - 提供东、南、西、北四个方向微调，步进距离 10～500 米可调（默认 100 米）。
  - 支持单击移动一次、长按连续移动。
  - 支持开启**悬浮方向键**（需悬浮窗/显示在其他应用上层权限），在其他应用界面上也能直接调整位置。

- **收藏坐标与内置示例地点**
  - 可将常用坐标命名收藏到本机，支持一键填入和删除，数据保存在本地 `SharedPreferences`。
  - 内置 14 个国内外地标示例（北京天安门、上海东方明珠、杭州西湖、深圳市民中心、东京站、新加坡滨海湾、纽约时代广场、巴黎埃菲尔铁塔等），开箱即用。
  - 自动记忆上次使用的位置、方向步进距离和悬浮窗开关状态。

- **多通道位置注入与自检**
  - 同时向系统 `gps`、`network`、`fused` 三个位置提供器注入模拟位置，并监听 `passive` 提供器进行交叉验证。
  - **兼容 Google 融合定位（FLP）**：当设备装有 Google Play 服务时，自动通过官方 `FusedLocationProviderClient` 公开 Mock API（200ms 间隔）同步注入；设备无 GMS 时自动跳过，不弹安装提示，仅使用系统提供器。
  - 注入的位置包含海拔、精度（2 米）、速度精度、方向精度和卫星数等完整字段，按真实流逝时间更新。

- **注入健康检查与故障自恢复**
  - 定时回读各提供器的最新位置，校验坐标一致性、时间新鲜度及 mock 属性。
  - 单个提供器异常或回读失败时，按指数退避自动重新注册恢复；所有提供器持续不可用时安全终止会话并报错。
  - 界面实时显示各通道诊断状态、已通过校验的提供器数量及异常提示。

- **稳定的后台持续运行**
  - 使用前台服务（`foregroundServiceType="location"`）+ `PARTIAL_WAKE_LOCK` 防休眠锁，在退到后台或切换应用后持续发送位置。
  - 常驻通知实时显示当前模拟坐标，支持在通知栏一键停止，也可点击通知返回应用。

- **权限检查与新手引导**
  - 自动检测精确位置权限、模拟位置应用设置、通知权限（Android 13+）和悬浮窗权限，一键跳转对应系统设置页。
  - 内置“第一次使用？”四步引导弹窗。

## 使用前提与快速上手

由于使用的是 Android 官方测试定位机制，使用前需要完成一次系统设置：

1. **开启开发者选项**：在系统「设置 → 关于手机」中连续点击「版本号」，直到提示已开启开发者模式。
2. **设为模拟位置应用**：进入系统「设置 → 系统/开发者选项 → 选择模拟位置信息应用」（部分机型在「开发者选项 → 调试」下），选择 **魔法定位**。
3. **授予必要权限**：允许应用的「精确位置」权限；如需在后台显示悬浮方向键，还需授予「显示在其他应用上层（悬浮窗）」权限；Android 13 及以上建议允许通知权限以便查看常驻状态。
4. **开始模拟定位**：输入目标经纬度（或从示例地点、收藏夹选择），选择「单点传送」或「平滑移动」，点击底部按钮启动。
   - 若模拟运行中其他应用仍显示真实位置，请先确认手机系统定位开关已开启，并检查该应用是否只读取自己缓存的位置或做了防模拟校验。

## 技术栈与环境要求

| 项目 | 说明 |
| --- | --- |
| 开发语言 | Kotlin 2.2.10 |
| 构建工具 | Android Gradle Plugin 9.4.1、Gradle Wrapper、JDK 17+（Daemon 按 `gradle-daemon-jvm.properties` 配置 JDK 25 工具链） |
| UI 框架 | Jetpack Compose（Material 3，Compose BOM `2026.09.00`） |
| 架构模式 | 单 Activity + MVVM（`ViewModel` + `StateFlow` / `SharedFlow`）+ 前台 `Service` |
| 定位相关库 | Android `LocationManager` Test Provider API、Google Play Services Location `21.4.0` |
| 本地存储 | `SharedPreferences`（JSON 序列化收藏列表） |
| 系统要求 | Android 8.0 及以上（`minSdk 26`，`targetSdk 37`，`compileSdk 37`） |

## 构建与测试

1. 准备 Android SDK 37，并在项目根目录的 `local.properties` 中配置 `sdk.dir`（或设置环境变量 `ANDROID_HOME`）。
2. 构建 Debug 包：

   ```bash
   ./gradlew :app:assembleDebug
   ```

   生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`（包名为 `com.magiclocation.app.debug`）。

3. 安装到已连接的设备：

   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

4. 运行单元测试（覆盖多提供器注入会话、故障重试和降级逻辑）：

   ```bash
   ./gradlew :app:testDebugUnitTest
   ```

5. 构建正式版 Release：

   ```bash
   ./gradlew :app:assembleRelease
   ```

   正式对外发布建议在 Android Studio 中通过 **Build → Generate Signed Bundle / APK** 配置签名文件。本地签名密钥文件（如根目录的 `key.jks`）已在 `.gitignore` 中忽略，不会被提交到仓库。

## 项目结构

```text
app/src/main/java/com/magiclocation/app/
├── MainActivity.kt                  # 应用入口，权限申请与系统设置跳转
├── MainViewModel.kt                 # 界面状态、收藏与模拟控制的状态管理
├── data/
│   ├── DemoLocations.kt             # 内置示例地标坐标
│   └── LocationRepository.kt        # 上次位置、步进、悬浮窗开关与收藏持久化
├── location/
│   ├── MagicLocationService.kt      # 前台服务：定时注入、路线插值、通知与悬浮窗调度
│   ├── AndroidMockLocationEngine.kt # 系统 gps/network/fused 提供器注入与回读校验
│   ├── MockProviderSession.kt       # 提供器健康检查、重试退避与降级判定
│   ├── GoogleMockLocationBridge.kt  # Google Play Services FusedLocationProvider 兼容桥接
│   └── AppPermissions.kt            # 权限与模拟位置应用状态检查
├── model/
│   ├── GeoPoint.kt                  # 经纬度封装、球面距离/方位角/插值计算与模式枚举
│   └── LocationSessionState.kt      # 会话状态与收藏数据模型
├── overlay/
│   └── JoystickOverlayController.kt # 系统悬浮窗方向键控制
└── ui/
    ├── MagicLocationApp.kt          # 主框架、底部导航、收藏弹窗与使用引导
    ├── LocationScreen.kt            # 定位主页：坐标输入、模式选择、状态与方向控制
    ├── BookmarkScreen.kt            # 收藏夹与示例地点列表
    └── components/                  # 方向盘等复用 Compose 组件
```

## 注意事项与边界说明

- **保留系统模拟标记**：通过本应用注入的位置会带有 Android 系统的 `isFromMockProvider()`（模拟位置）标记，本项目不会隐藏或篡改该标记。
- **不保证绕过第三方检测**：部分应用（尤其是考勤、金融或带终端风控的应用）会主动检查 mock 标记、多通道一致性或服务端风控，本项目不承诺能在这类场景中生效，仅供学习、开发与合规测试使用。
- **停止后的位置缓存**：停止模拟后，测试提供器会被注销，但其他应用或系统缓存的上一次位置可能短暂残留，需等待应用重新获取真实定位或重启定位服务后刷新。
