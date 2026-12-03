# 安眠监测（Sleep Monitor）

纯本地运行的安卓夜间睡眠监测 App（**单人枕边/床垫模式 · 日常好用版**），所有传感器数据与录音仅保存在手机本地，不上传任何服务器。

## 核心功能

1. **体动 + 声音双传感监测（前台服务保活）**
   - 加速度计低功耗采集床垫/枕边微震动，麦克风实时计算环境分贝，并统计夜间亮屏次数。
2. **深浅睡分期算法与睡眠报告**
   - 按 1 分钟时间窗融合体动能量、声音平稳度与夜间亮屏，结合 5 分钟滑动窗口平滑与入睡前 5 分钟生理修正，输出 **深睡 / 浅睡 / 清醒** 曲线与综合评分。
3. **打鼾 / 梦话触发式本地录音**
   - 单路 `AudioRecord` 实时监测，内置 2 秒预录环形缓冲；超过分贝阈值自动保存 WAV 片段（单晚最多 30 段防占满存储），报告页支持回放与删除。
4. **浅睡期智能闹钟**
   - 设定目标起床时间与唤醒窗口（默认提前 30 分钟），窗口内检测到浅睡或清醒即 20 秒渐强响铃；同时注册系统 `AlarmManager` 兜底闹钟确保到点必响。
5. **权限与国产手机保活自检**
   - 一键检测麦克风、通知、忽略电池优化、精确闹钟状态，内置小米/华为/OPPO/vivo 防杀后台操作指引。

---

## 如何打包成可安装的 APK？

### 方式一：不装 Android Studio，用 GitHub Actions 云端免费出包（推荐）

1. 在 GitHub 新建一个**私有仓库**（Private），把整个 `sleep-monitor` 目录上传/推送到 `main` 分支。
2. 打开仓库顶部的 **Actions** 页面，点击 **Build Android Debug APK**（推送后会自动运行，也可手动点击 **Run workflow**）。
3. 等待约 2～3 分钟编译完成，在最下方 **Artifacts** 区域下载 `sleep-monitor-debug-apk.zip`。
4. 解压得到 `app-debug.apk`，传到安卓手机上直接安装即可。

### 方式二：使用 Android Studio 本地编译

> **Windows 路径提示**：若本机安装 Android Studio 后编译时 AAPT2 报错，建议将 `sleep-monitor` 文件夹临时移动到纯英文路径（如 `D:\projects\sleep-monitor`）再打开。

1. 安装 [Android Studio](https://developer.android.com/studio)（内置 JDK 17 与 Android SDK）。
2. 用 Android Studio 打开 `sleep-monitor` 目录，等待 Gradle 自动同步完成。
3. 顶部菜单点击 **Build → Build Bundle(s) / APK(s) → Build APK(s)**。
4. 在 `app/build/outputs/apk/debug/app-debug.apk` 获取安装包，或直接连数据线点击 **Run** 安装到真机。

---

## 首次使用建议

1. 打开 App → 底部切换到 **「设置与保活」**，完成麦克风、通知、**忽略电池优化**、精确闹钟授权。
2. 按页面内的机型指引，在系统设置里将本 App 设为「允许自启动 / 无限制省电」。
3. 睡前接上充电器，点 **「开始夜间监测」**，将手机屏幕朝下放在枕头旁或床垫边缘（不要捂住底部麦克风）。
