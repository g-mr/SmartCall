# 首句延迟基准

这层测首句最关键的两段：

1. ASR 收尾：用户说完 → final sentence
2. TTS 首包：请求 → 第一段音频

测试音频约 4 秒，流式 ASR 按 20ms 帧发送；TTS 使用流式合成。SIP 接入另测。

## 结果（20 次，2 次预热）

| 指标 | p50 | p95 |
|---|---:|---:|
| ASR 收尾 | 250ms | 313ms |
| TTS 首包 | 537ms | 602ms |
| 三段相加（SIP + ASR + TTS） | 约 0.80s | 约 0.93s |

三段相加 = SIP 接入 + ASR 收尾 + TTS 首包，走预生成首句 / 并行 TTS 路径。

## 复现

```powershell
$env:DASHSCOPE_API_KEY = "..."
python benchmark/ai/measure_first_sentence.py --runs 20 --warmup 2
```

输出：

- `first-sentence-results.csv`
- `first-sentence-summary.json`
- `fixture-question.wav`

API Key 只从环境变量读取，不写入结果文件。

## 对应文章

https://qidiangk.com/resources/sip-benchmark-100-calls
