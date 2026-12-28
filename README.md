# HyperOS Shade Blend Colors Controller（柔光暗度控制）

适用于 **HyperOS 4** 的现代 **LSPosed 模块**（基于 `libxposed` API 102），用于实时调节**下拉控制中心与下拉通知中心**的统一背景压暗程度，在保留原厂柔光玻璃混色质感的同时自由控制背景通透度。

> 已针对小米 17（`MiuiSystemUI 17.03.260226.r` / `MIUISystemUIPlugin 18.3.2.57.0`）测试并对齐调用链路，并完成小米平板 8 Pro（`piano` / `OS4.0.6.0.XPYCNXM`）只读校验与统一平板适配（横屏居中限宽界面、`updateBlendColors()` 归属刷新与 `forcePassBlur` 热刷新保护）。

## 当前版本特性

- **双压暗策略可选**：
  - **原厂柔光（`BIONICS_SOFT_LIGHT`，默认）**：保留 HyperOS 原厂柔光玻璃 Lab 质感，强制锁定 `mode 106` 的 Alpha 为 `0xFF`，按设定百分比平滑插值 `libhwui` Lab 亮度区间（`0%` 接近原壁纸亮度，`100%` 严格还原官方默认压暗），彻底修复直接缩放 `mode 106` Alpha 导致高百分比反而更暗的问题，并对被第三方模块改写的异常色值（`alpha < 0xFF`）自动恢复干净原厂基线；其余普通/磨砂层（`mode 21` / `mode 28` / `mode 9`）同步按比例缩放 Alpha。
  - **线性黑幕（`LINEAR_SCRIM`）**：保留饱和度层（`mode 26` / `mode 201`），移除原厂 `mode 21 / 106 / 28 / 9` 混色层，改用标准 `SrcOver`（`mode 3`）线性纯黑遮罩（`0%` 完全通透，`100%` 纯黑），不受其他柔光参数改动干扰。
- **统一背景暗度调节与实时预览**：提供统一滑块、快捷预设（`0% 全透`、`15%`、`20% 默认`、`30%`、`50%`、`80%`，以及随策略切换的 `100% 原厂` / `100% 纯黑`）与策略感知的实时预览，同步控制下拉控制中心、通知中心及合二为一背景。
- **Miuix 原生质感界面**：基于 [`miuix-kotlin-multiplatform`](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）构建，支持平板居中限宽布局与深浅色主题，页面内展示模块状态、策略与暗度调节、只读诊断、「关于模块」与项目主页入口，以及开源组件「引用」与许可信息。
- **零重启实时热生效**：通过 `libxposed` API 102 `RemotePreferences` 跨进程实时同步配置，切换策略或拖动滑块即可生效；关闭「启用背景压暗调节」开关可立即还原系统默认压暗效果。

## 使用与作用域

1. **环境要求**：Android 13+（`minSdk = 33`），以及支持 **`libxposed` API 102** 的现代 LSPosed 框架（如 JingMatrix LSPosed 等）。
2. **启用作用域**（声明位于 `app/src/main/resources/META-INF/xposed/`）：
   - **`com.android.systemui`（核心必选）**：下拉控制中心、通知中心及合二为一面板的全屏背景混色与窗口模糊控制器均位于系统界面进程中。
   - **`miui.systemui.plugin`（补充作用域）**：控制中心内部的瓷贴卡片与组件插件资源位于该包内；模块将其纳入声明用于作用域完整识别与兼容（若应用内提示作用域未完整启用，可直接点击「向 LSPosed 申请所需作用域」或在管理器中手动勾选）。
3. **开始使用**：激活模块并勾选作用域后（首次启用建议重启系统界面或设备），打开「柔光暗度控制」即可实时调节。

## Hook 目标与原理

1. **`com.miui.systemui.shade.blur.ShadeBlendBlurControllerImpl`**（兼容回退 `ShadeBlendBlurController` / `ShadeBlurController#start()`）
   - 在 `start()`、`updateBlendColors()` 与 `$BlendBackground.applyBlendColors()` 处精准识别 `notificationPanelBackground`、`controlCenterBackground` 与 `shadeWindowBackground` 三个背景 View 归属，并拦截 `com.miui.systemui.util.MiBlurCompat.setMiBackgroundBlendColors(View, int[], float)`。
   - **策略执行机制**：
     - **`BIONICS_SOFT_LIGHT`（原厂柔光）**：针对 `libhwui` 中 `mode 106` 着色器 `mix(child, labColor(background, r, g), a)` 的语义，锁定其 Alpha 通道为 `0xFF`（避免透明 `child` 被混向纯黑），将 Lab 亮度参数 `(m, n)` 从 `0%` 时的恒等映射 `#FF00FF00` 线性插值至 `100%` 时的原厂目标 `#FF0D8000`（如 `50%` 为 `#FF07C000`）；若检测到输入色值 Alpha `< 0xFF`（例如被其他模块篡改），则自动回退到干净原厂目标后再插值。同时按百分比等比缩放 `mode 21`、`mode 28`、`mode 9` 等其余层的 Alpha。
     - **`LINEAR_SCRIM`（线性黑幕）**：仅保留 `mode 26` / `mode 201` 饱和度层，移除 `mode 21 / 106 / 28 / 9` 层，并在末尾追加 `[blackScrimColor, 3 (SrcOver)]` 实现 `0%` 全透到 `100%` 纯黑的线性黑幕。
   - 通过 `module.deoptimize(...)` 对控制器与协程回调做去优化，保留 `forcePassBlur` 热刷新保护，并在 `applyBlendColors()` 返回后补充回放，防止 ART 内联绕过 Hook。
2. **`com.miui.systemui.shade.blur.ShadeWindowBlurControllerImpl`**
   - 覆盖 `windowBackground` 的 `View.setBackgroundColor(int)` 与 `applyMiSelfBlurEffect(List, float)`，并按当前策略同步生效：`BIONICS_SOFT_LIGHT` 按百分比等比缩放原厂窗口暗度（保留原厂 RGB 与最大 Alpha），`LINEAR_SCRIM` 则使用 `0%–100%` 纯黑遮罩，避免回退路径残留系统默认黑幕。

> **兼容性提示**：请勿同时启用其他修改 SystemUI 下拉面板模糊或混色的 Xposed 模块（例如 HyperLight 的下拉模糊/混色相关开关）。多个模块同时 Hook `ShadeBlendBlurControllerImpl` 或改写 `mode 106` 参数，可能导致边缘模糊镜像异常、亮度叠加错乱或策略冲突。

> 说明：另一个系统资源 `window_background_blend_colors_bionics` 主要由 `BlurUtilsExt` 与 `ModalWindowManager`（如长按通知弹出模态菜单等窗口模糊场景）读取，不属于下拉控制中心/通知中心主面板背景链路。

## 只读状态验证（不对设备做任何写入）

激活模块并在 LSPosed 勾选作用域后，可通过以下命令只读查看 `ShadeBlendBlurControllerImpl` 的注入状态与当前实际应用的配方（也可在模块内一键复制）：

```bash
adb shell dumpsys activity service com.android.systemui/.SystemUIService ShadeBlendBlurControllerImpl
```

## 构建与 CI

- **构建工具链**：JDK 17、Gradle 8.13、AGP 8.13.2、Kotlin 2.3.20、`compileSdk = 37`（`platforms;android-37.0`，因 `io.github.libxposed:service:102.0.0` 元数据要求 `minCompileSdk=37`；`minSdk = 33`、`targetSdk = 35`）。
- **本地构建命令**：
  ```bash
  ./gradlew testDebugUnitTest assembleDebug assembleRelease
  ```
- **GitHub Actions**：工作流位于 `.github/workflows/build.yml`，推送至 `main` 分支或推送 `v*` 标签后自动执行单元测试并构建签名 Release APK（标签推送将自动发布对应版本的 GitHub Release，产物包含 Debug 与已签名 R8 压缩 Release APK）。

## 引用与开源许可

- **[miuix-kotlin-multiplatform](https://github.com/compose-miuix-ui/miuix)**（`top.yukonga.miuix.kmp`）— Apache License 2.0
- **[libxposed API & Service](https://github.com/libxposed/api)**（`io.github.libxposed` API 102）— Apache License 2.0
