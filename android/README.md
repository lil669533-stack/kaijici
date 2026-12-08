# 开机词 Android 版（预览）
此分支复用 macOS 版网页界面、120 词示例词库和间隔复习逻辑。Android WebView 通过本机文件保存进度，不启动 Ruby，不需要网络权限。发音使用手机英语 TTS 引擎；查词仅查本地词库，不提供桌面版在线释义。导入 txt/csv 与进度 JSON 备份/恢复使用系统文件选择器。电脑的个人词库和学习记录不在仓库中：可在电脑上复制 ~/Applications/开机词/data/progress.json 到手机，再在导入页面恢复；若电脑使用 deck-book.json 且进度中未包含该词库，需要另行导入词表。恢复覆盖已有手机进度。

构建：安装 JDK 17、Gradle 8.10.2、Android SDK 35，运行 `python3 android/prepare_assets.py` 后在 android 目录执行 `gradle assembleDebug`。APK 位于 android/app/build/outputs/apk/debug/app-debug.apk。此为调试签名预览包，尚需真机测试，不保证不同构建之间可直接覆盖安装，请先备份。
