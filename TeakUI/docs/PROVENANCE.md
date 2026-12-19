# TeakUI 来源清单

更新时间：2026-12-19

这份清单按**文件**区分来源，避免把“直接移植”“同源重构”“参数参考”“自己新写”混在一起。

判定方法：

- 与 HyperPiliPlus 的 `com.aritxonly.deadliner` Kotlin 层逐文件比对；
- 去除注释和空白后计算代码相似度，再结合功能判断；
- 相似度只作辅助，不是法律结论。

## A. 直接移植 / 基本同源

这些文件和 HyperPiliPlus 的同功能文件高度一致，主要是改包名、改名、少量接口适配。

| TeakUI 文件 | HyperPiliPlus 对应文件 |
| --- | --- |
| `navigation/TeakFloatingTabMotion.kt` | `ui/navigation/FloatingTabMotion.kt` |
| `chrome/TeakProgressiveTopBar.kt` | `ui/material/glass/ProgressiveTopBarMaterial.kt`（只保留渐变/淡出结构，模糊与 backdrop 已移除） |

## B. 同源，但已经过 Teak 重构 / 改名

这些不是原样复制，功能对应，但结构或接口已经改过。

| TeakUI 文件 | HyperPiliPlus 对应文件 | 说明 |
| --- | --- | --- |
| `navigation/TeakFloatingTabBar.kt` | `MiuixFloatingTabBar.kt` | 改名、改为平色底，布局与手势保留 |

## C. Teak 自己新写 / 重新组合

这些没有可直接对应的 HyperPiliPlus 同名文件，代码是 Teak 这一层新写的。

| TeakUI 文件 | 说明 |
| --- | --- |
| `chrome/TeakPageScaffold.kt` | Teak 页面外壳、位置常量、顶栏/大标题/返回键组合 |
| `chrome/TeakPageChrome.kt` | Teak 的折叠/返回键状态与滚动跟踪 |
| `chrome/TeakTopOverlay.kt` | Teak 顶部 overlay |
| `chrome/TeakBackButton.kt` | 平面返回键 |
| `chrome/TeakManualProgress.kt` | Teak 的手动补间 |
| `chrome/TeakMotion.kt` | Teak 的全局动效开关 |
| `motion/TeakParticleFlow.kt` | 可删除标签流与粒子飘散；Compose `animateBounds` + 自绘 Canvas |
| `chrome/TeakContinuousCornerShape.kt` | Teak 连续曲率圆角 |
| `chrome/TeakPageChromeButton.kt` | Teak 页内悬浮控件与图标色工具 |
| `material/TeakSurface.kt` | Teak 平面表面、图标按钮与主按钮 |
| `modal/TeakPopup.kt` | Teak 平色菜单行、锚点与弹层宿主 |
| `settings/TeakSettings.kt` | Teak 设置页规范 |
| `navigation/TeakPagerTabs.kt` | 早期 App 内实现，后移入 TeakUI；已改为平色底 |
| `theme/TeakTheme.kt` | Teak 的主题适配层，不属于 HyperPiliPlus |

## D. Miuix

Miuix 是第三方依赖。当前 TeakUI 只使用 `MiuixTheme` / `ThemeController` 等基础组件；
`LayerBackdrop`、`textureBlur`、`progressiveTextureBlur`、`ProgressiveBlur` 已不再使用，
原玻璃渲染管线于 2026-12-19 移除。

## E. HyperIsland

**没有复制 HyperIsland 的源码进 TeakUI。** 顶栏已改为只保留渐变与淡出，不再使用模糊参数。

注意：`chrome/TeakProgressiveTopBar.kt` 的结构来自 HyperPiliPlus；`TeakPageScaffold` 的
`teakProgressiveBarBlur` 现在只是页面底色染色。

## F. Shapes（Kyant0）

[Shapes](https://github.com/Kyant0/Shapes)：通过 `io.github.kyant0:shapes:1.2.0` 使用
`com.kyant.shapes.Capsule`。调用点包括 `TeakFloatingTabBar.kt`、`TeakPagerTabs.kt`、
`TeakBatchActionBar.kt` 与 `PlayerGlyphs.kt`。

## 一句话结论

- **HyperPiliPlus**：底栏/Tab 动画、ProgressiveTopBar 结构，有直接移植，也有同源重构；
- **Miuix**：基础组件与主题，第三方依赖，没有复制源码；
- **HyperIsland**：只参考顶栏渐隐的观感，没有复制源码；
- **Shapes（Kyant0）**：`Capsule()` 胶囊形状，Apache-2.0；
- **Teak 自己**：页面外壳、顶部 overlay、设置页、PagerTabs、平面表面/弹层、主题适配层等。

## 2026-11-12 · 自有滚动视口

`chrome/TeakScrollContainer.kt`与`chrome/TeakContentWidth.kt`为本项目实现。使用Compose公开Layout/scrollable/ScrollableState，以并列留白手势区替代原centeredListWidth的祖先scrollable；没有复制第三方手势引擎。宽度规则来自本项目原ListContentWidth.kt。

### 2026-11-13 跨视频/直播共用播放绘制

`common/player/PlayerGlyphs.kt`由Islet既有FullscreenGlyphs中的PixelIcon/PlayGlyph/PauseGlyph原样迁入；PlayGlyph仅增加显式资源ID参数，仍绘制app传入的原TeakIcon.PlayerPlay。保留BitmapFactory、FilterQuality.High、暂停条尺寸/间距和内容描述；不包含业务模型、账号状态、网络或资源目录反向依赖。视频/直播都从TeakUI导入，不通过feature:video共享UI。

### ResourceGlyph

`common/icons/ResourceGlyph.kt`来自Islet原`ui/TeakIcons.kt`的通用资源图片绘制，函数体、16dp默认尺寸、着色与contentDescription语义原样；只接收资源ID，不迁入业务图标目录或导航。

### blockTouches

`common/interaction/BlockTouches.kt`来自Islet原`ui/ManualAnimation.kt`，除换行规范外函数体逐字保留。用于透明覆盖层阻挡触摸，不涉及视频、路由或业务状态。原页面调用同一实现。

### TeakActionSheet

`common/modal/TeakActionSheet.kt`来自Islet原`ui/TeakActionSheet.kt`的无业务外壳，函数体逐字保留：原MiuixBottomSheet、关闭按钮、默认标题、allowDismiss、Column滚动与padding均不变。业务动作行及资源目录仍在app/feature。

## ICON-16: Lucide / Lucide Extended (2026-11-16)

`src/main/res/drawable/hybrid_*.xml` 来源于 Lucide 和 Lucide Extended 的已审阅 SVG 快照，仅包含 Islet issue 16 预设所用的32个图形。

- Lucide: https://github.com/lucide-icons/lucide
- Lucide Extended: https://github.com/applifted/lucide-extended
- 原始 SVG 固定样本：仓库 `tools/icons/lucide-selected.json`；来源与图标映射：`docs/icon-presets/issue-16.json`。
- 许可：ISC；其中来自 Feather 的图形沿用 MIT，完整声明见 [Lucide](licenses/Lucide.txt) 与 [Lucide Extended](licenses/Lucide-Extended.txt)。
- 适配：转换为 Android VectorDrawable；线框描边2改为1.8（24视口），填充图形以中心为基准缩至92%，用于与项目 Miuix Regular 对齐。未改变图形路径或孔洞填充规则。
- 重新生成：`python3 tools/icons/generate_lucide.py`。无新增网络或图标库运行时依赖。
