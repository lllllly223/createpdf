# 页面与输入优化验证

## 构建结果

`gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest --offline`：通过。

最终应用已安装到 Medium Phone / API 37 模拟器。通过 `adb shell am instrument -w swati4star.createpdf.test/androidx.test.runner.AndroidJUnitRunner` 运行结果为 `OK (6 tests)`，原始输出保存于 instrumentation-results.txt。

## 有效覆盖范围

- FileNamesTest：6 项新增 JVM 测试，覆盖中英文名、后缀大小写、空白、路径穿越、控制字符、系统保留名称、UTF-8 长度限制、目录边界。
- PdfStoreTest：4 项新增设备测试，覆盖两页真实 PDF、同名禁止覆盖、重命名与缺失源文件、损坏图片导致中途失败后的清理、空选择和超过 30 张限制。
- InputFlowTest：1 项新增真实 Activity 流程测试，在主线程驱动原生 View 回调，验证未选择图片时禁用创建、无效名称后可继续编辑、快速确认、重复创建请求被忽略、成功生成、打开单页 PDF、Activity 重建后保持查看器及重命名。
- 原有模板测试：1 项 JVM 加法测试、1 项设备包名测试，也通过。它们不作为新增业务覆盖证据。

测试首次发现异步 OnShow 注册确认按钮导致快速提交仅关闭弹窗，已修复后通过相同回归流程。测试仅删除自己创建的 UUID 命名文件，保留已有文档。

## 视觉检查

测试生成首页、非法文件名弹窗和 PDF 预览截图，最终版本保存于 screenshots/。首页为蓝白卡片与底部导航，弹窗保留错误输入并允许修正；预览为单页展示。

## 尚未验证的边界

- 没有在真机、所有 Android 版本及第三方图片提供器上完整验证。
- 未模拟系统级磁盘耗尽、进程被强杀或原生 PDF 引擎崩溃；异常捕获不能保证所有系统级故障都不发生。
- 分享异常有捕获，但没有自动化向第三方应用实际发送文档。
- 当前图片尚未实现 EXIF 方向校正；预览限制为 50 MB、每次生成最多 30 张。
- UI 测试使用原生控件事件，未覆盖系统键盘和实际触屏输入注入。

上述结果支持已覆盖输入与业务场景的稳定性，不代表任意输入、任意设备条件下绝对不会崩溃。
