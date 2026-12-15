# 优化过程记录

## 需求与范围

保留原 App 的中文功能与关键 resource-id，优化首页、图片选择、文件列表和 PDF 查看页面；对文件名、图片导入、生成失败和生命周期变化进行防护。继续采集本聊天的真实 Token 用量。

## 已发现问题与处理

1. 原入口文件把所有图片一次解码为位图；改为 PdfStore 逐张解码、降采样、逐页写入及及时释放。
2. 原预览一次渲染全部页面；改为单页后台渲染，页位图最多 1200×1600。
3. 文件名仅检查斜杠；提取 FileNames，验证中文 UTF-8 长度、控制字符、路径穿越、空名、保留名称以及重名。
4. 生成直接写最终文件；改为同目录临时文件，全部生成成功后无覆盖移动，失败清理。
5. 原 Activity 线程回调可能持有销毁页面；使用 ViewModel 维持工作状态，页面在 onStop 解除监听，缩略图用页面版本过滤过期结果。
6. 旋转恢复检查发现旧代码可能将查看器重置为首页；用 ViewModel 的 activityAttached 区分旋转重建和进程恢复。
7. 界面测试发现确认监听注册在异步 OnShow 回调，立即确认会走默认关闭行为；改为 show() 后同步设置监听。保留原生控件立即点击的回归测试，没有通过等待掩盖该问题。
8. 首页截图显示浅背景上的白色状态栏文字不清晰；主题显式启用深色状态栏图标，并统一蓝色强调色。

## 验证中遇到的工具问题

- Gradle 离线执行 connectedDebugAndroidTest 时缺少 UTP host 插件；采用已经构建的测试 APK，通过 ADB 安装并运行 AndroidJUnitRunner。
- 模板 Espresso 3.5.1 在 API 37 输入注入时抛出 InputManager.getInstance 缺失错误。界面测试改为 ActivityScenario 中的原生控件回调驱动，覆盖真实 Activity、Dialog、EditText 和 ViewModel；不宣称测试了物理键盘或触屏输入注入。
- 个别提权命令的自动审批超时，按工具提示重试；没有将超时解释为代码失败。

最终测试结果见 optimization-verification.md 和 instrumentation-results.txt。用量统计见 token-usage/stages.csv，原始聊天和凭据未复制进工程。
