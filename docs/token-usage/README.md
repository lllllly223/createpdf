# 本次优化的 Token 记录

数据来源是本机当前聊天对应的 Codex rollout JSONL 的 token_count.info.total_token_usage。没有根据聊天字数估算，也没有按代码行数估算。

- checkpoints-public.json：脱敏检查点，仅包含数字、阶段和时间。
- checkpoints.json（仅本机，不提交）：各检查点的累计计数、来源会话文件路径及日志 UTC 时间。
- stages.csv：相邻检查点之差，构成不重叠的阶段；可用 Excel 打开。
- events.jsonl：本次优化范围内的用量事件，只有数字与时间，无聊天内容、密钥或工具参数。
- completion-status.json：收尾采集器状态，complete 表示已观察到本轮结束并补齐最后一次记录；waiting/timeout 表示最终回复的用量尚未确认补齐。

起点取本次“页面与输入优化”请求之前，最后一条已经完成的用量事件。早期 App 开发的 Token 不计入本次优化。

统计口径：

1. input_tokens 包含 cached_input_tokens，不能重复相加。
2. 当前日志 total_tokens = input_tokens + output_tokens；reasoning_output_tokens 按日志作为输出明细保留，不再加到合计。
3. 阶段按检查点划分，覆盖需求检查、实现、调试、工具调用与文档整理等请求。检查点表示最后一条已完成模型请求的时间；不宣称能按每一行代码精确归因。
4. 一次请求可能重复发送长上下文，所以输入 Token 会远高于最终代码或聊天的字数。缓存命中不代表没有 Token 计数。
5. 这是日志报告的模型用量，不是订阅余额或费用；工具本身的独立计费、日志没有提供的字段不纳入。
6. 会话分叉或计数重置后应人工核对新基线，不跨分支相加。脚本固定本次来源会话，检测负差值会报错。
7. 日志末尾可能存在未刷新的记录；收尾补齐完成前，以最后检查点为准。

继续记录：在工程根目录运行 `python tools/record_tokens.py "阶段名称"`。本机路径只用于定位原始记录；对外提交前可将 checkpoints.json 中的个人目录前缀脱敏，保留原始日志文件名。

新环境第一次采集需显式指定 `python tools/record_tokens.py "阶段名称" --session "本机 rollout JSONL 路径"`，不会自动扫描其他聊天。
