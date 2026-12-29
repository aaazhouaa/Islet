# AGENTS.md — Islet 开发与重构指南

> **这份文件是给谁看的**：任何在本仓库工作的 AI 编码助手（Codex / Claude / OpenCode / Cursor 等），以及新加入的人类协作者。
> **它解决什么问题**：AI 每次都是"失忆上岗"——不知道项目现状、不知道哪里不能碰、不知道团队约定的写法。这份文件就是它的**入职手册**。
> **怎么维护**：架构或约定变了，先改这份文件，再改代码。文件末尾有变更记录。

---

## 0. 三条铁律（如果只读一段，读这里）

1. **不许破坏现有体验。** 任何改动必须满足：能编译、能装机、能回滚。不确定就问，不要"顺手优化"。
2. **新代码必须分层；旧代码按 `docs/MIGRATION_TODO.md` 逐步搬，不在旧代码上继续加深耦合。**
3. **B 站接口的字段含义不许猜。** 拿不准就看真实返回、看 `docs/` 里的对齐文档，或问人。猜错字段名的代价是线上白屏。

---

## 1. 项目是什么

- **Islet**：第三方哔哩哔哩 Android 客户端（非官方，仅学习研究）。
- **包名**：`app.islet.client`（debug 构建会自动加 `.debug` 后缀，即 `app.islet.client.debug`，两者可共存）。全部一方模块（`app`、`feature:*`、`core:*`、`infra:*`）的 Android namespace 与 Kotlin 根包均已统一到 `app.islet.client.*`；`TeakUI`、`danmaku-engine` 的第三方包名不变。
- **技术栈**：Kotlin 2.4.21 + Jetpack Compose 1.13.0-rc01 + Miuix 0.9.5-rc01（HyperOS 风格组件库）+ OkHttp + Media3/ExoPlayer + Coil。
- **系统要求**：`minSdk 33` / `compileSdk 37` / JDK 21。
- **界面语言**：简体中文，文案直接写在 Kotlin 里（**历史现状，暂不引入 `strings.xml`**，见 §5）。

### 构建命令

```bash
# Windows
gradlew.bat :app:assembleDebug
gradlew.bat :app:testDebugUnitTest
gradlew.bat :danmaku-engine:test

# Linux / macOS
./gradlew :app:assembleDebug
```

**构建前必须知道的三件事**：

1. 本项目用**本地 Miuix 源码**参与 composite build。源码固定在上游 `bc1024d78a154f5167efff262ae5ed66264c481e`（0.9.5 线，AGP 9.5.3 / Kotlin 2.4.21 / Compose 1.13.0-rc01），放在 `../miuix-src/miuix-bc1024d78a154f5167efff262ae5ed66264c481e`，或用环境变量 `MIUIX_SOURCE` 指定。也可运行 `python3 tools/setup-miuix.py` 准备 `.local/` 下的固定快照；找不到时回退到 Maven 依赖，但**版本必须对齐**（AGP 9.5.3 不能和别的 AGP 混用）。composite build 不继承主工程的 `local.properties`，快照目录需要单独的 `sdk.dir`，`setup-miuix.py` 会按 `ANDROID_HOME` / 根工程 `local.properties` 自动写入。
2. 每次构建会把时间戳写进 `BuildConfig.BUILD_STAMP` 和 `versionName`，所以**每次构建产物的版本号都不同**，这是故意的，别当 bug 修。
3. 可以用 `-Ppkg=com.example.app` 覆盖包名做实验，不加时 debug 包名是 `app.islet.client.debug`。

---

## 2. 目录地图（实测于 2026-11-30，`18d3f884`）

> 本节数字是**快照**，用于判断“这个文件现在多大、该往哪搬”，不要当永久事实。
> 改动结构后请连同日期一起更新，并同步 `docs/KOTLIN_SIZE_AUDIT.md` 的 PSI 基线。

**Gradle 模块（14 个）**：`:app`、`:core:{model,common,domain,application,navigation}`、
`:infra:{bili,storage,playback}`、`:feature:{home,video}`、`:TeakUI`、`:danmaku-engine`、`:tools:kotlin-audit`。

| 位置 | 内容 | 状态 |
|---|---|---|
| `app/src/main/kotlin/app/islet/client/*.kt` | 25 个 Activity + `IsletApp`(39 行) + `AppGraph`(104 行) + 导航/深链入口 | 生命周期、旋转、画中画、媒体键、下载、厂商转场 |
| `.../client/presentation/` | 487 文件 / 38,900 行，23 个子域 | 新的展示落点，**新页面写这里** |
| `.../blfun/feature/` | 65 文件 / 6,218 行，15 个业务 | 已按四层组织但**尚未物理成模块**，待搬进 `feature:*` |
| `.../client/ui/` | 93 文件 / 8,309 行（`ui/*.kt` 51 个 + 子目录 42 个） | 旧代码，只出不进 |
| `.../blfun/data/` | 15 文件 / 787 行 | `BiliApi`/`SettingsStore` 已成 25/45 行转发壳，实现在 `:infra:*` |
| `.../blfun/di/AppContainer.kt` | 6 文件 / 594 行 | 进程依赖创建与初始化，`AppGraph` 委托给它 |
| `.../blfun/playback/`、`.../cast/` | 20 + 2 文件 | 原生装配、DLNA 投屏 |
| `.../top/yukonga/miuix/kmp/effect/bg/` | 背景特效（随项目内联的 miuix 片段） | 纯 UI，与业务无关 |
| `TeakUI/` | 102 文件 / 10,996 行 | 设计系统（= 目标 `:core:ui`），**已分层，勿动** |
| `danmaku-engine/` | 88 文件 / 10,877 行 | 弹幕解析/渲染，**已分层、21 个测试，勿动** |
| `core/model/`(74)、`core/common/`(8)、`core/domain/`(141) | 实体、格式化/结果类型、仓储契约与纯策略 | domain 零 Android 依赖，36 个 `*Repository` 接口 |
| `core/application/`(63)、`core/navigation/`(1) | SessionStore、PlaybackController、跨屏状态与 Route 契约 | 已接线，`navigation` 仅 23 行 |
| `infra/bili/` | 191 文件 / 13,892 行 | HTTP/签名/业务分片/mapper/仓储实现 |
| `infra/storage/`(28)、`infra/playback/`(33) | 设置与缓存、ExoPlayer/服务/会话 | 原存储格式兼容 |
| `feature/home/`(19)、`feature/video/`(151) | 两个已物理成模块的业务 | 各自 `application/` + `presentation/` |
| `tools/` | 依赖图/分层/PSI 尺寸审计、Miuix 快照准备、图标与发布脚本 | Python 3 + Node |
| `docs/` | 架构审查、对齐文档、来源说明、迁移任务卡 | |

### 现状规模（2026-11-30 实测）

- **1,733 个 Kotlin 文件 / 约 138,700 行**（含测试与 debug/release 变体）。
  分布：`presentation` 38.9k > `infra` 19.2k > `feature:*` 18.3k > `danmaku-engine` 10.9k > `TeakUI` 11.0k > `core` 9.5k > `ui` 8.3k。
- **测试类 260 个**：`infra` 70、`core` 74、`app` 65、`feature` 21、`danmaku-engine` 21、`TeakUI` 12。
  （不要再引用“`:app` 只有 7 个测试”这个旧结论。）
- **已经不再成立的三条旧描述**：`BiliApi` 3758 行 → 现 25 行转发壳；`SettingsStore` 888 行 → 现 45 行；
  `App.kt`/`IsletApp` 523 行 → 现 39 行（已拆进 `presentation/shell/`）。
- `ui/` 已不再直接调 `api.xxx()`（实测 0 处），剩余问题是大文件与跨层引用，不是网络越界。
- 全局 `object` 口径沿用 `docs/GLOBAL_OBJECT_AUDIT.md`：**7 个具名 object**（含 2 个 debug-only），
  不要把 `data object`/`companion object`/匿名对象算进这个数。
- `StateFlow` 出现在 86 个文件；`ViewModel` 仅 2 处（状态容器是 StateHolder 而不是 ViewModel，这是有意选择）。

---

## 3. 目标架构（重构完成后长这样）

完整论证见 **`docs/ARCHITECTURE_REVIEW.md`**；这里只给执行时需要的部分。

```
:app                   组装壳：路由表 + AppContainer(依赖注入) + 启动逻辑
feature:*              按业务切：home / video / dynamic / message / search /
                       space / library / live / settings / onboarding
                      每个内部四层：presentation → application → (domain)
core:model             实体与值对象（纯 Kotlin）
core:domain            仓储接口 + 纯业务策略（纯 Kotlin，无 Android/网络/JSON）
core:application       跨屏状态：Session、PlaybackController、DownloadQueue
core:navigation        路由契约（feature 之间不互相依赖）
core:common            结果类型、错误、日志、格式化
core:ui                = 现有 `:TeakUI` 模块的**目标称呼**；不重命名、不新建
infra:bili             HTTP、签名、Cookie、各业务 Api 分片、dto、mapper
infra:storage          设置(DataStore)、播放进度、下载缓存
infra:playback         ExoPlayer 适配、后台播放 Service、媒体通知、画中画
```

### 依赖规则（违反即打回）

| 规则 | 说明 |
|---|---|
| `presentation` **只能**依赖 `application` 与 `core:ui` | 不许出现 `api.xxx()`、不许 `import okhttp/org.json` |
| `application` **只能**依赖 `domain` 与 `core:model` | 不许出现 Compose 的 `@Composable` |
| `domain` **零依赖** | 不许出现 `import android.*` / `okhttp3` / `org.json` / `coil` |
| `infra` 实现 `domain` 的接口 | 只被 `:app` 在启动时装配，`feature` 看不见实现 |
| `feature` 之间禁止互相 `import` | 跨 feature 走 `core:navigation` 契约或 `core:application` 状态 |
| 完成标准 | 单文件 ≤ 400 行，单函数 ≤ 80 行，单函数参数 ≤ 12 个 |

> **模块名对照**：上图是**目标**模块名。当前已存在的物理模块见 §2：`core:*` 与 `infra:*` 已全部落地，
> `feature:*` 只落了 `home` 与 `video`，其余 15 个业务仍在 `app/.../feature/` 包里，按 `docs/MIGRATION_TODO.md` 的 P5 逐步搬。
> `:core:ui` 指的就是现在的 `:TeakUI`（**不要新建第二个 UI 模块**）。

### 迁移期的"双轨制"

新旧代码会并存一段时间，按下面办：

1. **新功能一律写在新位置**（feature/core/infra），不写进 `BiliApi` 和巨型 Composable。
2. **搬旧代码只做"搬迁"**：不改行为、不改逻辑、不顺手重命名。要改行为，另开一个任务。
3. **搬完就删旧文件**，不留 `XxxOld.kt` / 注释掉的副本 / 双写。
4. **一个 PR 只做一件事**，PR 描述里写任务编号（如 `P1-03`）。

---

## 4. 代码约定（从现有代码提炼，不是凭空规定）

| 项 | 约定 |
|---|---|
| 缩进 / 风格 | 4 空格；`kotlin.code.style=official`；项目**没有** ktlint/detekt 配置，别引入 |
| 注释 | **中文**，解释"为什么这么做"，不解释"这行在干嘛" |
| 可见性 | 模块内部优先 `internal`，只有跨模块契约才 `public` |
| Composable 命名 | 大写驼峰（`VideoGridCard`）；`@Composable` 只出现在 presentation 层 |
| 状态 | 新代码用**不可变 `UiState` + `StateFlow`**；`mutableStateOf` 只允许出现在 StateHolder 内部 |
| 错误处理 | 旧代码大量 `runCatching{}.getOrNull()`（历史写法，允许保留）；**新代码用显式 `Result<T, AppError>` 或领域错误类型** |
| 日志 | 用 `data/LogCollector.kt`（仅 debug 生效，内存 3000 行、文件 2MB 上限）；**禁止 `println`** |
| 依赖 | 版本锁在 `gradle/libs.versions.toml`；**新增依赖必须在 PR 里写明理由与替代方案评估** |
| 文案 | 中文硬编码（现状）。不要"顺手"迁移到 `strings.xml`，那是独立任务 |
| 网络 | 不要在主线程；`BiliApi` 内部已 `withContext(Dispatchers.IO)`，新代码沿用这个边界 |
| 线程 | 不要自己 `Thread{}`（少数历史代码除外）；用 coroutines |

---

## 5. 常见任务手册

### 5.1 新增一个 B 站接口

1. 先用真实请求确认路径、参数、返回字段（别猜）。
2. 落点：`infra:bili` 下对应分片（`VideoApi` / `CommentApi` / …）。
3. 写 `dto`（只描述 JSON 结构）+ `mapper`（转成 `core:model` 的实体）。
4. 在 `core:domain` 的仓储接口上加方法；实现放 `infra:bili`。
5. 补 mapper 单测：拿一段**真实返回的 JSON 字符串**当固定样本。
6. 迁移期如果 UI 还要走旧的 `BiliApi`，就加一个薄转发，**不要复制逻辑**。

### 5.2 新增一个页面

1. 建 `feature:<名字>`，内部 `presentation/` + `application/`。
2. 路由写在 `core:navigation` 的契约里，`Activity`/导航壳只负责传参。
3. 页面入参**必须显式**，不许写进 `AppGraph.pendingXxx`（迁移期旧页面除外）。
4. 首屏状态要有三种：加载中 / 空 / 出错（现有页面的通病是只有"加载中"和"空白"）。

### 5.3 新增一个设置项

1. 落点：`core:domain` 的 `SettingsRepository` 分组接口（外观 / 播放 / 弹幕 / 消息 / 通用）。
2. 存储实现放 `infra:storage`；**不要**往 888 行的 `SettingsStore` 里再加字段。
3. 默认值必须写在一个地方（不要在 UI 里散落 `?: 80`）。
4. 涉及播放器/弹幕的，要在设置页和实际生效处都验证一遍。

### 5.4 改播放器行为

1. 先读 `ui/VideoCollapse.kt` 里的纯函数（那是全项目少有的、已抽出来的决策逻辑，照着写）。
2. 播放器的三个敏感点：**旋转、画中画、后台播放**。改任意一个，另两个必须回归验证。
3. 后台播放的入口在 `ui/BackgroundPlayback.kt` + `BackgroundPlaybackService.kt` + `MediaPlayback.kt`，三处状态要一致。
4. 自动暂停/恢复的逻辑有单测（`app/src/test/.../VideoExitOwnershipTest.kt` 等），别绕过。

### 5.5 改弹幕渲染

`danmaku-engine` 里已有清晰分层（`parser` / `engine` / `render` / `control`），**按它的接口扩展，不要在 `app` 里写渲染逻辑**。改动必须补测试——它是全项目测试最全的模块，别拉低水位。

---

## 6. 已知坑（真实踩过 / 代码里写死的约束）

| 坑 | 说明 |
|---|---|
| Miuix 版本锁 | composite build 不能混 AGP 版本，升级 Miuix 要同时对齐 AGP / Kotlin / Compose |
| 主界面限帧 | `MainActivity` 按设置把窗口钉在固定刷新率（默认 120Hz，可选 60/自适应；自适应 = 0）。底栏玻璃每帧要录整屏，**别删这段**，否则会掉帧 |
| `BUILD_STAMP` | 每次构建都变，导致 `versionName` 变化。是特性，不是 bug |
| debug 包名 | 自动加 `.debug` 后缀（`app.islet.client` → `app.islet.client.debug`）；`-Ppkg=` 会覆盖并**取消**该后缀 |
| `minSdk 33` | 不要加降级兼容代码；也不要用 34+ 才有的 API 而不做版本判断 |
| `FreezeWatchdog` | 只在 debug 启动（`AppGraph.init`）。别在 release 打开 |
| `LogCollector` | release 不初始化、不写文件；只有 debug 有崩溃记录 |
| 大量 `remember` 状态 | 屏幕旋转/进程回收会丢；现有 `*Memory` 单例是补丁。新代码不要再加这种补丁 |
| `AppGraph.pendingXxx` | 隐式传参，少写一行就打开空白页。新代码禁止使用 |
| R8 fullMode | `android.enableR8.fullMode=true`；反射/序列化相关改动要在 release 构建下验证 |
| 浮层玻璃自采样 | 画在播放器/录制层之上的浮层（如全屏评论面板）若继续读 Activity 根部的 `LayerBackdrop`，`RenderNode` 会形成「底片里包含采样方」的自引用，`prepareTreeImpl` 递归到栈溢出直接 SIGSEGV。当前解法是面板内 `LocalTeakBackdrop provides null`（玻璃退化为平面底）；更好的解法是把浮层挂到 `layerBackdrop` 录制层之外 |
| 画中画期间不要排除主任务 | `AppTask.setExcludeFromRecents(true)` 只给任务根 Intent 打 `FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS`，而 `RecentTasks#isInVisibleRange` 只保留「最近可见」的排除任务。如果把主任务也摘掉，小窗里主任务在桌面之下且全部页面已停止，切到别的 App 时 `trimInactiveRecentTasks()` 会把它裁掉，`ActivityTaskSupervisor#onRecentTaskRemoved` 随即 `removeTaskById` 销毁主任务，`Task#removeActivities` 里的 `clearPinnedTaskIfNeed()` 再把画中画根任务一起移除——小窗和 App 一起消失。只能排除画中画自己的任务（且带 `CATEGORY_LAUNCHER` 的主任务必须跳过）；主任务卡片本身是正常最近任务项 |
| 小窗期间不要结束同任务其它页面 | 想让小窗任务进 pinned（从而不进最近任务）必须让任务里只剩视频页；把首页等页面结束后，展开小窗按返回时下面已无页面，只能新建 `MainActivity`（带开屏动画，tab/滚动与导航栈全丢），用户看到的就是「重启软件」。PiliPlus 能兼得是因为整个 App 只有一个 Activity；Islet 的多 Activity 结构下「无卡片」与「返回时界面保留」不能兼得，2026-12-19 的「小窗即应用」尝试已回退 |
| 测试稀疏 | 不再成立：当前 260 个测试类（`infra` 70 / `core` 74 / `app` 65 / `feature` 21 / `danmaku-engine` 21 / `TeakUI` 12）。真正的风险变成**装机行为验收**：大量 P1–P4 任务只做了“局部验证”，见 `docs/REFACTOR_COMPLETION_AUDIT.md` |

---

## 7. 测试与验证

```bash
gradlew.bat :danmaku-engine:test          # 快，先跑这个
gradlew.bat :app:testDebugUnitTest        # app 逻辑测试
gradlew.bat :app:assembleDebug            # 最终必须过
```

**硬要求**：

- `core:domain` 及任何纯逻辑的新增/修改，**必须**有纯 JVM 测试（不启模拟器、不联网）。
- 覆盖不到的 UI 改动，在 PR 里贴**手动验证清单**。视频相关至少验证：进入播放 → 切清晰度 → 切分P → 全屏旋转 → 画中画 → 后台播放 → 退出 → 重新进入恢复进度。
- 不许为了让测试过而改测试的断言（除非原断言本身就是错的，且 PR 里说明）。

---

## 8. 文档索引

| 文件 | 内容 |
|---|---|
| `docs/ARCHITECTURE_REVIEW.md` | 现状审查、新旧架构对比图、文件去向表、验收标准 |
| `docs/REFACTOR_COMPLETION_AUDIT.md` | P0–P5 逐任务的实现/验收现状（**判断“到底做完没有”看这份**） |
| `docs/CHANGELOG_ARCH.md` | 架构检查点与验证结论归档（原 §10，按时间倒序） |
| `docs/KOTLIN_SIZE_AUDIT.md` | Kotlin PSI完整尺寸基线、实际超标清单与严格任务 |
| `docs/MIGRATION_TODO.md` | 可领取的迁移任务清单（编号、前置、验收） |
| `docs/DEADLINER_GLASS_SYNC.md` | 玻璃材质与 Deadliner 的同步约定 |
| `docs/HYPERPILI_DYNAMIC_ALIGNMENT.md` | 动态页与上游实现的对齐说明 |
| `docs/HYPERPILI_MESSAGE_ALIGNMENT.md` | 消息页与上游实现的对齐说明 |
| `TeakUI/docs/PAGE_CHROME_SPEC.md` | 页面骨架规范 |
| `TeakUI/docs/PROVENANCE.md` | 组件来源与许可 |
| `README.md` | 面向用户的介绍与构建说明 |

---

## 9. 给 AI 助手的工作流程（建议照做）

1. **先读**：本文件 → `docs/ARCHITECTURE_REVIEW.md` 的"六个病灶" → 当前任务编号在 `docs/MIGRATION_TODO.md` 里的条目。
2. **再定位**：用搜索找真实调用点，不要凭文件名猜。
3. **小步改**：一次只做任务卡上写的事；扩大的部分记下来，另开任务。
4. **自检**：对着 §3 的依赖规则表和 §3 的完成标准（行数/参数）检查一遍。
5. **报告**：说明改了什么、为什么、怎么验证的、有什么没做。

---

## 10. 变更记录

**历史检查点已归档到 [`docs/CHANGELOG_ARCH.md`](docs/CHANGELOG_ARCH.md)**（原 §10 全部内容，按时间倒序）。

新增检查点请写进 `docs/CHANGELOG_ARCH.md` 顶部，并在下面这张表里追加一行链接，不要把正文堆回本文件。

| 日期 | 变更 | 位置 |
|---|---|---|
| 2026-12-29 | 楼中楼预览补齐到 2 条、去掉每页 5 条补拉上限并先出列表再回填；回复 ≤ 2 时隐藏「共 N 条回复 / 收起」；进入楼中楼卡顿修复 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-29 | 楼中楼预览缺失时补拉第一页回复（主评论接口偶发返回空 `replies`） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-29 | 图片查看器长按菜单只在图片上弹出，锚点换算回手指屏幕坐标；楼中楼预览回复长按锚点改到手指处 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-29 | 图片查看器：双击放大只挂在图片上，空白区域单击立即关闭（不再等双击超时） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-29 | 封面预览取消入场/退场动画（`PhotoViewerRequest.animate = false`），评论区图片保持原动画 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-29 | 版本升级 1.1.8（本地 tag，versionCode 10108） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-29 | 封面图片查看器长按菜单只在多图时显示「保存全部图片」、只对评论/动态图片显示「举报」 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 长按视频封面改为评论区图片查看器并补齐全部视频入口 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 修复评论选图返回后编辑面板自动关闭（pickerOwner 在暂停期被清掉导致 IME 冷却不生效）+ 展开面板补图片缩略图；对齐 PiliPlus：评论图片多选（最多 9 张，缩略图条可逐张移除）、发送时才上传并合并 pictures 数组、楼中楼回复不带图、上传文件名带扩展名、选图前先失焦 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 版本升级 1.1.7（本地 tag，versionCode 10107） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 修复推荐跳转返回旧页后不自动续播（onResume 提前消费 pendingResume，续播统一交给 ON_RESUME 的 resumeDecoding 之后；多级返回时 pauseAll 不再清掉已挂起页面的 pendingResume；续播撤销改按本页 ended 复核） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 正文表情对齐 PiliPlus：动态/图文解析 `rich_text_nodes` 表情；表情占位固定 20dp × size；私信 `e_infos.size` 传入渲染 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 推荐视频跳转恢复旧页暂停（厂商转场不再旁路 onClick）；toast 统一入口新提示顶掉旧提示不再排队；评论图片上传改用 upload_bfs 并输出 pictures 数组 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 短信验证码登录对齐 PiliPlus 参数/请求头/设备 buvid，修复「获取验证码」报「请使用其他方式注册或登录」；极验支持 v3/v4 与真实 passport origin 注入 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-28 | 推荐视频跳转起播报「解码失败/画质切换失败/播放失败」：解码/解析失败先原地重试一次；旧页不可见时停播放器释放解码器，返回时按原位重新 prepare | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-20 | 长按点赞中途松手不再触发点赞；三图标蓄力进度环统一主题色 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-20 | 恢复 `f5bb30fc` 删除的玻璃/高级材质管线（保留首页横滑逐帧跟手、视频页 Tab 常显、点赞三连等后续改动） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 版本升级 1.1.6（本地 tag，versionCode 10106） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 长按点赞改为三图标蓄力进度；一键三连改用服务端 triple 接口，修复部分失效 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 全屏推荐跳转保持全屏，全屏/半屏随跳转链回写 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 视频页顶部 Tab（简介/评论 + 发弹幕）常显；首页顶部分段恢复跟手、快连滑不再被打断 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 楼中楼统一输入框 / 输入文字淡入淡出 / 开始页播放设置 / 直播弹幕字号独立（上游 1.0.8） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 移除半屏 720P 清晰度上限与双播放器接力（上游 1.0.8） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 动态评论通知跳转楼层（上游 1.0.8） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 楼中楼展开时输入框玻璃采样展开页（上游 1.0.8） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 宽屏底栏唱片与搜索键（上游 1.0.8） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 播放设置收口：退出视频 / 后台播放 / 自动画中画（上游 1.0.8） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 色彩风格新增「自定义主题色」（自绘取色盘 + 深色加深派生） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 深色模式亮色文字降至 69% + 详情页标题展开简介 + 刷新分割线 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-11 | 初版：现状盘点、目标分层、依赖规则、约定、已知坑 | 本文件 |
| 2026-11-11 ~ 2026-11-30 | 全部迁移检查点（P0–P5 施工过程记录） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 品牌重命名（`com.blfun` / Islet）与捐赠页下线 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 「退出视频页后继续播放」默认关闭（仅新安装，未跑测试与构建） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 弹幕画面防挡/显示区域/屏蔽词与自动连播默认值调整（仅新安装） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 移除播放结束覆盖层（含遮罩） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 播放器互动栏重组：图标缩小 30%、下载/稍后再看/小窗播放改由互动栏与右上角直达 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 全屏快捷按钮独立开关、顶栏两行按列对齐、顶栏图标尺寸统一 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 详情页移除更多面板的「不感兴趣」重复入口、点踩回执改文案 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 弹幕「固定」默认开启（仅新安装） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-11-30 | 「弹幕计数」默认关闭（仅新安装） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-01 | 「进度条常显」默认改为永久显示（仅新安装） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-02 | 修复深色模式下应用内跳转的首帧闪白；首帧窗口背景与系统栏明暗统一收口到 `IsletActivity` | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-02 | 「全屏显示互动按钮」默认改为关闭（仅新安装） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-02 | 下拉小电视显隐跟随阈值 + 「上次浏览到这里」12.5sp 加粗斜体、上下间距加大 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-02 | 全屏快捷操作顺序（小窗/听视频/稍后再看/投屏）+ 缩小不暂停 + 取消收藏弹出列表 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-04 | 下拉刷新图标淡入起点 55% → 10%（首页阈值 50dp 下出现过晚） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-04 | 全部一方模块包名/namespace 收敛到 `app.islet.client.*`，源码目录同步移动 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-08 | 长视频地址过期自动续播：403 改为读取 cause 的 HTTP 状态码 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-10 | 播放状态覆盖层分阶段显示（加载/缓冲/失败原因 + 重试） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-18 | 空降助手切换社区服务端 + 小窗播放摘出最近任务 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-18 | 「我的」头图支持本地更换 + 关于页开发者/贡献者两列排布 + 关于页群组文案与帮助中心入口调整 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-18 | 移除小窗期间对最近任务的改动：不再排除任何任务，避免主任务被裁剪后连带移除小窗 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-18 | 搜索结果筛选按钮左移对齐返回键 + 版本 1.1.3 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-18 | 删除自绘一镜到底（对齐上游 bdFun 1.2.3）：非厂商系统统一用系统默认转场 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 首页搜索改为独立 SearchActivity（删除 shell 内搜索层与整页翻页进度） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 玻璃关闭时不再录制整页 backdrop，Miuix 原生玻璃跟随材质开关 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 合集当前集改用 cid + bvid 定位（多 P 集/稍后再看不再误报第一集）；详情加载失败不再无限转圈；多 P 集按合集位置排入选集顺序；连播目标不可见时 toast 后停住 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 「我的」页移除头图，内容上移到设置按钮下方 20dp | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 播完不再跳来源列表：不循环时任何视频播完就停住（单 P 与最后一 P 一样），跨视频连播仅保留给列表循环 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 回退「小窗即应用」：小窗期间最近任务恢复显示应用卡片 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 楼中楼「查看对话」进层定位到目标回复并闪灰 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 站内链接路由扩容（动态/搜索/收藏夹/关系页/评论定位/裸 av）与专栏原生页 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 课程 PUGV 原生页：课时详情/播放/评论 type=33（M3） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 空间合集原生页与原生投票页（M6 + M5 投票） | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 删除玻璃/高级材质管线与 Miuix 玻璃弹层；首页横滑改落页同步、interactive 接分段 pager | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
| 2026-12-19 | 动态页横滑改落页回写、去掉漏给内层分段的 1.7 倍 touchSlop；视频页状态栏图标跟随实际底色 | [CHANGELOG_ARCH.md](docs/CHANGELOG_ARCH.md) |
