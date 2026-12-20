# 轻清空间 · SpaceCleaner

**A lightweight, ad-free Android storage cleaner that works offline.**

**0.99 MB** · 零广告 · 离线运行 · 无需 Root · Android 8.0–16

轻清空间是一款用 Kotlin、Jetpack Compose 和 Material 3 开发的开源 Android 存储清理工具。你可以从存储健康仪表盘找到占空间最多的目录，在删除前打开文件、核对原目录，或只清理重复副本。

**[下载 v1.1.0 签名 APK](https://github.com/zhangyule0/SpaceCleaner/releases/download/v1.1.0/SpaceCleaner-v1.1.0-release.apk)**　·　[所有版本与更新记录](https://github.com/zhangyule0/SpaceCleaner/releases)

## 第一次清理

1. 在手机上安装 `SpaceCleaner-v1.1.0-release.apk`，按系统提示授予存储访问权限，开始扫描。
2. 先看首页的可用空间和清理分类。想找大视频，可以在「大文件」里选 ≥ 500 MB，再筛选「视频」。
3. 点击文件名，用手机上的应用打开预览。点击右侧定位按钮，进入「空间 → 目录占比」，列表会自动滚动到原文件并高亮。路径栏还可调用系统文件管理器打开当前目录。
4. 核对勾选项和预计释放空间，再确认删除。

> [!WARNING]
> 文件删除后不会进入回收站。请先备份重要资料，尤其要核对下载文件、聊天附件和仍需保留的安装包。

## 能清理什么

首页仪表盘展示已用空间、剩余容量和存储健康状态。扫描结果分成五类，可以展开逐项调整。

| 类别 | 识别规则 | 默认勾选 |
| --- | --- | :---: |
| 临时缓存与日志 | 相册 `.thumbdata` 缩略图缓存、临时文件、日志及缓存目录中的文件 | 是 |
| 残留安装包 | 识别 APK 等安装文件，对可解析的 APK 比对已安装版本 | 是 |
| 空文件夹 | 跳过系统标准目录，删除前再次检查目录是否为空 | 是 |
| 社交与媒体缓存 | 微信、QQ、短视频等应用公开目录中的缓存和接收文件 | 否 |
| 陈旧下载文件 | 下载目录中至少 30 天未修改、大小至少 1 MB 的文件 | 否 |

### 找出空间花在哪里

- **超大文件雷达**按体积从大到小排列，支持 10、50、100、500 MB 四档阈值，可按视频、压缩包、安装包、图片等类型筛选。
- **三级 SHA-256 去重**先按字节数分组，再对文件头、中、尾采样，最后对候选文件计算完整 SHA-256。批量选择冗余副本时，优先保留 `DCIM/Camera` 原图、截图或文档目录中的文件，同等条件下保留修改时间最早的一份。
- **目录占比分析**提供类似 TreeSize 的逐层下钻视图。v1.1.0 支持点击文件直接预览、一键回到原目录并高亮，以及从路径栏跳转到系统文件管理器。若手机没有对应的预览应用，会自动定位到原目录。
- **应用缓存助手**通过 `StorageStatsManager` 统计应用占用，可跳转至系统应用详情页手动清理缓存。

### 防误删与权限

自动垃圾分类会排除 `EnMicroMsg.db` 等聊天数据库、`.db-wal` 日志和 `.nomedia` 标记。空目录清理会保护 `Android`、`DCIM` 等核心目录，且不会递归删除非空文件夹。手动选择大文件或重复文件时仍需核对内容。

应用未声明联网权限，扫描和去重均在本机完成。打开预览时，所选文件会交给手机上的对应应用读取。

| 权限 | 用途 |
| --- | --- |
| 存储访问（Android 11 起为「所有文件访问权限」） | 扫描和清理系统允许访问的共享存储。部分应用私有目录仍受系统限制 |
| 查询已安装应用 | 比对安装包版本，并列出应用占用 |
| 使用情况访问权限（可选） | 读取各应用缓存和数据大小。不授权也能扫描共享文件 |

## 从源码构建

准备 JDK 17、Android SDK Platform 36 和 Build Tools 36.0.0。设置 `JAVA_HOME` 与 `ANDROID_HOME`，或在本地 `local.properties` 中设置 `sdk.dir` 指向 SDK。仓库自带 Gradle 9.1.0 Wrapper，首次构建需要联网下载依赖。

```sh
git clone https://github.com/zhangyule0/SpaceCleaner.git
cd SpaceCleaner
./gradlew testDebugUnitTest assembleDebug assembleRelease --no-daemon
```

Windows PowerShell 下将最后一行换为

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
```

调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。未配置签名时，Release 产物为 `app/build/outputs/apk/release/app-release-unsigned.apk`，需签名后才能安装。

### 可选的 Release 签名

使用自己的密钥库，在项目根目录新建 `keystore.properties`，将下列占位值替换为实际值。密钥库路径可使用绝对路径或相对项目根目录的路径，Windows 建议使用正斜杠。

```properties
storeFile=/path/to/your-signing-key.jks
storePassword=<store-password>
keyAlias=<key-alias>
keyPassword=<key-password>
```

也可设置环境变量 `KEYSTORE_FILE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。每项优先读取本地文件，缺失或为空时再读取对应环境变量。四项齐全且密钥库文件存在时，构建会生成 `app/build/outputs/apk/release/app-release.apk`。

请妥善保管密钥和密码，勿将它们提交到仓库。自行签名的 APK 无法直接覆盖安装签名不同的官方版本。

## 许可证

[MIT License](LICENSE) © 2026 zhangyule0
