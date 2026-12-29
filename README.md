# 小老鼠的奶酪工坊 · CheeseWorkshop

[![GitHub Release](https://img.shields.io/github/v/release/tniany/CheeseWorkshop?label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC&color=4f8cff)](https://github.com/tniany/CheeseWorkshop/releases/latest)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3ddc84?logo=android&logoColor=white)](https://www.android.com/)
[![GitHub Stars](https://img.shields.io/github/stars/tniany/CheeseWorkshop?style=flat-square&label=Star&color=ffb21d)](https://github.com/tniany/CheeseWorkshop/stargazers)
[![GitHub Downloads](https://img.shields.io/github/downloads/tniany/CheeseWorkshop/total?style=flat-square&label=%E7%B4%AF%E8%AE%A1%E4%B8%8B%E8%BD%BD&color=3ddc84)](https://github.com/tniany/CheeseWorkshop/releases)
![UI](https://img.shields.io/badge/UI-Miuix%200.9.4%20%2B%20Compose-blue)

一款基于 **New API** 的中转站个人面板 Android 客户端，内置 **小老鼠公益站**（`https://api.tniay.top/`），界面采用 **Miuix + 液态玻璃（Liquid Glass）** 风格设计。

- **作者**：浅月 · tniay（QQ：3581738884）
- **小老鼠交流群①群**：`1092522145`
- **小老鼠交流群②群**：`232235480`

---

## ✨ 功能特性

| 模块 | 功能说明 |
| --- | --- |
| **密钥绑定与严格验真** | 只需填入访问令牌（PAT）绑定账户，自动调用用户接口验真；无效 PAT、无真实用户资料时拦截在绑定页，不允许进入主页；掉签自动退回解绑 |
| **自由挑选 Key** | 绑定后自动拉取站内令牌列表，点选任意 `sk-` Key 作为主密钥，无需手动复制粘贴；演练场同步跟随所选 Key |
| **多中转站模式** | 默认关闭，可在「设置 → 偏好设置」开启；支持添加任意 New API 中转站（公益站或付费站），保留内置小老鼠公益站不可删除；右上角小胶囊「换站」随时切换，每站独立缓存凭证、余额与模型数据 |
| **总览页** | 开启多中转站后出现「总览」Tab，汇总/单站查看累计、今日、近 7 天调用次数、7 天 Token 与账户总余额；不同币种统一折算为美元 `$` 展示 |
| **首页与个人面板** | 余额、今日消耗、累计已用、请求次数、模型消耗排行、调用日志明细；每日一言（一言 API + 本地兜底语录） |
| **点击查看完整数值** | 余额、消耗、额度等过长或带省略号的数字，点击即可弹出完整信息浮层，支持长按选择文字与一键复制 |
| **模型广场** | 小老鼠公益站支持「等级筛选（S/A/B…）+ 模型分组筛选」；其他中转站支持「模型分组筛选」，卡片展示对应分组标签 |
| **演练场** | 应用内直接对话测试模型，自动使用当前主密钥，无需手动输入 `sk-`；切换站点自动同步密钥 |
| **本地通用头像** | 支持从相册上传本地图片作为通用头像，自动裁方压缩，仅保存在本机；全页面统一生效，可随时恢复为站内同步头像 |
| **内置浏览器签到** | 内置 WebView 浏览器直接打开当前站点个人中心签到页（`/profile`），内置签到页/个人中心/控制台/令牌管理快捷跳转，保留 Cookie 登录态，支持网页内前进后退 |
| **版本检查与自动更新** | 启动自动静默检查 GitHub 最新 Release，也可在「关于」手动检查；发现新版本弹出更新弹窗展示日志，支持 App 内下载 APK（带进度条）直接安装，或跳转网页下载 |
| **国内加速下载** | 更新下载内置多个实测连通的 GitHub 加速源（自动依次尝试 + 失败回退官方直连），带 APK 文件头校验；也可手动切换指定加速源或官方直连 |

---

## 📥 下载与安装

- **最新版本（推荐）**：前往 [Releases 最新页](https://github.com/tniany/CheeseWorkshop/releases/latest) 下载 `CheeseWorkshop-vX.Y.Z.apk`
- **直接下载当前最新版**：[CheeseWorkshop-v1.6.17.apk](https://github.com/tniany/CheeseWorkshop/releases/download/v1.6.17/CheeseWorkshop-v1.6.17.apk)

### 安装说明
1. 系统要求 **Android 7.0（API 24）及以上**。
2. 正式版安装包使用固定证书签名（SHA-256 前缀 `b4c3b590…`），**可直接覆盖安装历史版本**，升级不会丢失绑定数据与设置。
3. 安装 v1.6.4 及以上版本后，后续新版本可直接在 App 内点击更新弹窗完成下载安装。

---

## 🚀 快速上手

### 1. 绑定内置小老鼠公益站
1. 首次打开 App 进入「请先配置密钥」页面，点击 **绑定访问令牌（PAT）**。
2. 输入小老鼠公益站的 **访问令牌（Access Token / PAT）**，App 会先向服务器验真，验证通过后保存。
3. 进入「是此账户吗？」二次确认页，核对用户头像、昵称、分组与余额，并在列表中挑选一把要使用的 Key。
4. 点击底部 **确认并进入主页** 即可使用。

### 2. 开启多中转站
1. 进入「我的 / 设置 → 偏好设置」，打开 **多中转站模式**。
2. 开启后底部导航出现「总览」Tab，右上角出现「换站」小按钮。
3. 在换站弹窗或站点管理中点击「添加中转站」，填写站点名称（选填）、站点地址和该站的访问令牌（PAT），验真通过即可切换使用。
4. 关闭「多中转站模式」会自动切回内置小老鼠公益站，但**不会清除**其他站已保存的凭证与缓存，重新开启即可恢复。

### 3. 常用功能入口
- **内置浏览器签到**：`总览 → 各中转站信息卡片 → 签到`（需开启「多中转站模式」显示总览 Tab；按钮就在每张站点卡片底部，点击在内置浏览器打开该站的 `/profile` 个人中心签到页，第一次在网页登录后自动保持登录态）。
- **外部浏览器打开站点**：`我的 → 外部浏览器打开…`。
- **上传本地通用头像**：`关于 → 头像设置 → 上传本地通用头像`，点「恢复站内头像」可还原。
- **手动检查更新 / 仓库地址**：`关于 → 开源仓库与更新`。

---

## 🛠 技术栈

- **语言**：Kotlin 2.4.20（JVM Toolchain 21）
- **构建**：Android Gradle Plugin 9.4.1 + Gradle 9.x
- **UI**：Jetpack Compose / Compose Multiplatform 1.12 + Miuix 0.9.4（`miuix-ui` / `miuix-preference` / `miuix-icons`）+ 液态玻璃组件
- **网络与数据**：`HttpURLConnection` + 协程（`Dispatchers.IO`）+ `org.json` 解析，SharedPreferences 持久化凭证与各站独立缓存
- **网页容器**：Android WebView（内置浏览器）
- **包名**：`com.tniany.cheese` ｜ `minSdk = 24`，`targetSdk = 37`，`compileSdk = 37`

### 目录结构（`app/src/main/java/com/tniany/cheese/`）

| 文件 | 职责 |
| --- | --- |
| `MainActivity.kt` | Activity 入口与主题设置 |
| `CheeseApp.kt` | 主界面框架、首页、我的、日志、关于页、全局弹窗与公共组件 |
| `DashboardStore.kt` | 全局状态管理、PAT 验真、站点列表与切换、数据缓存、自定义头像保存 |
| `ApiClient.kt` | New API 接口封装、站内令牌查询与完整 Key 获取、每日一言 API |
| `SiteAccount.kt` | 中转站账号模型、汇率/币种统一折算与内置站常量 |
| `OverviewPages.kt` | 总览页、站点管理页、换站弹窗与站点 PAT 绑定弹窗 |
| `ModelsPage.kt` | 模型广场、等级/分组筛选与模型详情 |
| `PlaygroundPage.kt` / `PlaygroundController.kt` | 应用内对话演练场 |
| `InAppBrowserPage.kt` | 内置浏览器（签到页与站点网页浏览） |
| `UpdateChecker.kt` | GitHub 更新检查、国内加速源下载、文件校验与安装调起 |
| `RemoteImage.kt` / `GlassBottomBar.kt` | 远程图片加载与玻璃质感底部导航 |

---

## 🔨 本地编译

### 环境要求
- **JDK 21**
- **Android SDK**：platform `android-37`、build-tools `37.0.0`
- **Gradle 9.x**（本仓库未附带 `gradlew` wrapper，请使用本机 Gradle 或在本地执行 `gradle wrapper` 生成）

### 构建步骤
1. 克隆仓库：
   ```bash
   git clone https://github.com/tniany/CheeseWorkshop.git
   cd CheeseWorkshop
   ```
2. 在根目录创建 `local.properties`，指向本机 Android SDK：
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
3. 构建 Debug 包（使用默认 debug 签名，开箱即编）：
   ```bash
   gradle :app:assembleDebug
   ```
4. 构建 Release 包：
   `app/build.gradle.kts` 中的 release 签名默认读取根目录 `cheese-release.jks`（该文件为作者私有签名文件，已通过 `.gitignore` 排除，**不在仓库中**）。自行编译 Release 时，请将你自己的 `.jks` 放到根目录并修改 `signingConfigs` 中的路径与密码，或直接改为 `signingConfig = signingConfigs.getByName("debug")`。
   ```bash
   gradle :app:assembleRelease
   ```

> 提示：由于公开仓库中不包含作者的正式签名私钥，第三方自行编译的 APK 无法直接覆盖安装官方 Release 包（签名不一致需先卸载，注意备份数据）。如需使用自动更新功能，请直接安装 Releases 中的官方安装包。

---

## 🔐 隐私与安全说明

- 访问令牌（PAT）、`sk-` 密钥与站点缓存**仅保存在本机应用私有存储中**，不会上传到任何第三方服务器。
- 所有账户与额度数据均实时请求你所绑定中转站的公开 API，请确保添加的中转站地址可信。
- 本地上传的通用头像只写入 App 私有目录，不会修改你在中转站网页端的账号头像。

## 📄 声明

本项目为小老鼠公益站的第三方个人面板客户端，与 New API 官方无隶属关系。代码公开仅供学习与技术交流使用。

## 开源致谢

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Apache-2.0）：底部液态玻璃透镜折射（Lens）、色散与内阴影实现参考。
- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）：Miuix UI 组件库、`miuix-blur` 模糊着色器及 `component/liquid` 液态玻璃底栏移植来源。
- [JetBrains/compose-multiplatform](https://github.com/JetBrains/compose-multiplatform)（Apache-2.0）：声明式 UI 框架。
