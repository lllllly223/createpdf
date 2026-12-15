# PDF 制作工具 Android Demo

默认简体中文，包名 `swati4star.createpdf`，最低 Android 8.0（API 26）。在 Android Studio 打开工程根目录，同步后选择 app 运行。

## 功能与使用

- 首页卡片进入“图片转 PDF”，选择山景示例或从设备导入图片，勾选后点击“应用(n)”。
- “创建 PDF”在未选择图片时禁用。输入名称后确认，成功后自动进入文档列表。
- 点击文件名可打开、重命名或分享。查看器每次渲染一页，提供上一页、下一页。
- 底部提供首页、新建、文档导航；左上角菜单提供设置入口。
- 设置立即保存；A4 模式保持图片比例并居中。首次启动提供示例文档。

## 输入与失败处理

- 自动补全 .pdf 后缀；保留用户输入，让错误名称可继续编辑。
- 拒绝空名称、仅后缀、路径穿越、控制字符、保留名称和非法字符。
- 最终文件名限制为 180 UTF-8 字节；重名（含大小写差异）禁止覆盖。
- 最多选择 30 张图片；导入时检查实际图片格式，损坏或无权限的文件会提示。
- 生成时逐张解码、降采样，先写临时文件，成功后再移动为 PDF；失败清理临时文件。
- 生成、导入与预览在后台串行执行，处理时禁用重复提交与导航。
- 使用 ViewModel 保留旋转时的任务和页面状态；失效的图片权限会提示重新导入。
- 内置预览支持 50 MB 以内的 PDF，位图最多 1200×1600；加载失败显示可返回的错误页。

PDF 保存在应用专属 documents 目录，卸载会删除；系统分享通过 FileProvider 授权读取。设备选择器和分享面板的语言跟随系统。

## 构建与测试

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest --offline
.\gradlew.bat connectedDebugAndroidTest
```

首次构建或运行 Gradle UTP 测试可能需要联网获取依赖。已构建的测试 APK 也可通过 ADB 安装后运行：

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w swati4star.createpdf.test/androidx.test.runner.AndroidJUnitRunner
```

APK：`app/build/outputs/apk/debug/app-debug.apk`。验证说明见 `docs/optimization-verification.md`，Token 用量见 `docs/token-usage/`。

限制：尚未实现 EXIF 方向校正、批量管理及超大文档查看。输入校验和测试覆盖可复现的异常场景，不能保证任意设备、损坏文件或系统资源耗尽情况下绝无崩溃。

## 页面预览

<img src="docs/screenshots/ui-home.png" width="260" alt="中文首页" /> <img src="docs/screenshots/ui-invalid-name.png" width="260" alt="输入校验" />
