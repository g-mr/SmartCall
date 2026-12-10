# SmartCall SIP Benchmark

这是 SmartCall 的公开基准：SIP 接入层，以及首句延迟的关键两段。

范围仅限 SIP 信令，不包含 ASR、LLM、TTS 和 RTP 媒体。

## 1. 结果（2026-12-10）

环境：

| 项 | 值 |
|---|---|
| Asterisk | 22，容器 |
| 信令 | SIP/UDP 5060 |
| 编解码 | ulaw |
| 被测分机 | `3001@user-sim`，Answer + Wait + Playback |
| 压测工具 | SIPp `ctaloi/sipp:latest` |
| 网络 | SIPp 容器 → `host.docker.internal:5060` |
| 主机 | Docker Desktop / Windows |

结果：

| 总通话 | 发起速率 | 最大并发 | 成功 | 失败 | INVITE→200 |
|---:|---:|---:|---:|---:|---:|
| 20 | 5 cps | 6 | 20 | 0 | 12ms |
| 50 | 10 cps | 20 | 50 | 0 | 11ms |
| 100 | 20 cps | 30 | 100 | 0 | 10ms |

`INVITE→200` 是 SIP 建立延迟。

## 2. 首句关键两段（2026-12-10）

20 次实测，2 次预热：

| 指标 | p50 | p95 |
|---|---:|---:|
| ASR 收尾 | 250ms | 313ms |
| TTS 首包 | 537ms | 602ms |
| 三段相加（SIP + ASR + TTS） | 约 0.80s | 约 0.93s |

三段相加 = SIP 接入 + ASR 收尾 + TTS 首包，走预生成首句 / 并行 TTS 路径。

真实电话实测 AI 响应基本在 1 秒左右。

复现脚本：`ai/measure_first_sentence.py`。

## 3. 复现

### 2.1 Asterisk 测试端点

仅用于本地基准，不要放进生产配置：

```ini
[sipp]
type=endpoint
transport=transport-udp
context=user-sim
disallow=all
allow=ulaw
aors=sipp-aor
callerid=SIPp <sipp>
direct_media=no

[sipp-aor]
type=aor
max_contacts=1
```

追加到 Asterisk 的 `/etc/asterisk/pjsip.conf`，然后：

```bash
asterisk -rx "pjsip reload"
```

要求被测 Asterisk 已有 `user-sim` context 的 `3001`：

```ini
[user-sim]
exten => 3001,1,Answer()
 same => n,Wait(1)
 same => n,Playback(beep)
 same => n,Hangup()
```

### 2.2 运行

```powershell
.\sip\run-sip-baseline.ps1 -Calls 100 -Rate 20 -Concurrent 30 -HoldMs 1000
```

原始命令：

```bash
docker run --rm --add-host=host.docker.internal:host-gateway \
  ctaloi/sipp host.docker.internal:5060 \
  -sn uac -s 3001 -m 100 -r 20 -l 30 -d 1000
```

## 4. 结果文件

- `sip/results.csv`
- `sip/run-sip-baseline.ps1`
- `sip/asterisk-sipp-endpoint.conf`
- `ai/first-sentence-results.csv`
- `ai/first-sentence-summary.json`

## 5. 适用边界

SIP 数据来自本地 Docker 环境，用测试分机和 SIPp；首句数据来自流式 ASR 和 TTS 组件测试。生产线路、RTP 丢包、抖动和并发需要单独验证。

完整文章：https://qidiangk.com/resources/sip-benchmark-100-calls
