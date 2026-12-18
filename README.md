# 字词听写 Android APP（第一版工程）

本工程将原有 HTML/JS 应用放入 Android WebView，保留原有词表管理、语文/英语听写、语速、重复次数、易错词等功能。安卓端补充：

- Android 系统 TTS：中文普通话、英文（依赖手机已安装/启用对应语音数据）
- 锁屏常亮：听写期间由 Android `FLAG_KEEP_SCREEN_ON` 保持屏幕点亮
- JSON 备份导出/导入：通过系统文件选择器保存和读取，可用微信/QQ/附近分享在家庭手机间传递
- 离线：网页资源全部打包在 APK 内，听写不需要网络

## 构建方式

1. Windows 安装 Android Studio（建议最新版稳定版）和 JDK 17。
2. 解压整个文件夹，在 Android Studio 中选择 **Open**，打开本目录。
3. 等待 Gradle 同步；如提示安装 Android SDK 35，按提示安装。
4. 菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**。
5. APK 通常位于 `app/build/outputs/apk/debug/app-debug.apk`。
6. 把 APK 发送到安卓手机，允许该来源安装应用后安装。

## 第一版已知限制 / 真机验收

- 当前是家庭设备之间手动备份迁移，不是自动云同步；每部手机各自保存数据。
- Android TTS 发音质量取决于手机的语音引擎和已下载的中文/英文语音包。若英文无法朗读，先在系统“文字转语音输出”中安装英文语音数据。
- 锁屏常亮只在听写运行期间生效；用户主动按电源键锁屏时，系统仍可能关闭屏幕，这是预期行为。这里的“屏幕常亮”指防止自动息屏，不是绕过用户手动锁屏。
- 需要在至少两种安卓手机上实测中文、英文、暂停/继续、息屏、导入和导出。
- 当前没有加入自动云同步、账号体系或应用商店发布配置。

## 数据格式

备份文件为 JSON，包含 `formatVersion`、导出时间和应用状态。导入前会提示：导入将替换本机现有词表和设置。建议家庭成员先各自导出一次备份，确认文件可恢复后再日常使用。

## 用 GitHub Actions 自动编译（推荐）

工程已附带 `.github/workflows/build-apk.yml`：

1. 把整个工程文件夹中的内容上传到你 GitHub 仓库的根目录（不要只上传 ZIP 文件）。
2. 打开仓库的 **Actions** 页面，选择 **Build Android APK**。
3. 点击 **Run workflow** 启动编译；首次也可以直接 push 到 `main` / `master` 分支触发。
4. 编译成功后，进入本次运行页面最下方的 **Artifacts**，下载 `tingxie-debug-apk`。
5. 解压后得到 `app-debug.apk`，发送到手机安装。
