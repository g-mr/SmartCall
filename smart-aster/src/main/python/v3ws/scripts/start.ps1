# =============================================================================
# Windows 启动脚本（开发机联调用）
# -----------------------------------------------------------------------------
# ⚠ 本适配层是纯 Python，Windows 可直接运行；内网 Omni 推理服务通常在 Linux，
#   本机联调可用 -Mock（无需模型），真实链路把 backend.base_url 指向内网推理服务即可。
#
# 用法（在本目录 v3ws\ 下）：
#   .\scripts\start.ps1                      # 建 venv + 装依赖 + 前台启动（读 config\adapter.yaml）
#   .\scripts\start.ps1 -Mock                # 强制 mock 后端，无 GPU 也能让 Java 侧跑通全协议
#   .\scripts\start.ps1 -Port 8090 -Workers 2
#   .\scripts\start.ps1 -InstallOnly         # 只装依赖不启动
#   .\scripts\start.ps1 -Vad webrtc
# =============================================================================

[CmdletBinding()]
param(
    [switch]$Mock,
    [switch]$InstallOnly,
    [string]$Python = "python",
    [string]$Venv = "",
    [string]$Config = "",
    [int]$Port = 0,
    [int]$Workers = 1,
    [ValidateSet("auto", "silero", "webrtc", "none")]
    [string]$Vad = "webrtc",
    [string]$PipIndexUrl = ""
)

$ErrorActionPreference = "Stop"

# 脚本目录的上一级即服务根目录（v3ws\）
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root
if (-not $Venv) { $Venv = Join-Path $Root ".venv" }
if (-not $Config) { $Config = Join-Path $Root "config\adapter.yaml" }

# Windows 中文控制台默认 GBK，中文日志会触发 UnicodeEncodeError；强制 UTF-8 输出
$env:PYTHONIOENCODING = "utf-8"
$env:PYTHONUTF8 = "1"

Write-Host "[start] 服务根目录: $Root" -ForegroundColor Cyan

# ---- 1. Python 版本闸门 ----
& $Python -c "import sys; sys.exit(0 if sys.version_info >= (3, 8) else 1)"
if ($LASTEXITCODE -ne 0) {
    throw "需要 Python >= 3.8，请检查 '$Python' 指向的解释器"
}
& $Python -V

# ---- 2. 虚拟环境 ----
$VenvPython = Join-Path $Venv "Scripts\python.exe"
if (-not (Test-Path $VenvPython)) {
    Write-Host "[start] 创建虚拟环境: $Venv"
    & $Python -m venv $Venv
    if ($LASTEXITCODE -ne 0) { throw "创建虚拟环境失败" }
}
Write-Host "[start] venv: $Venv"

# ---- 3. 依赖安装 ----
# requirements.txt 首行是 PEP 263 编码声明，中文 Windows 下缺它会 UnicodeDecodeError
$indexArgs = @()
if ($PipIndexUrl) { $indexArgs = @("--index-url", $PipIndexUrl) }

Write-Host "[start] 安装核心依赖..."
& $VenvPython -m pip install --disable-pip-version-check @indexArgs -r requirements.txt
if ($LASTEXITCODE -ne 0) { throw "核心依赖安装失败" }

function Install-Optional([string]$Label, [string[]]$Packages) {
    Write-Host "[start] 安装 $Label ..."
    & $VenvPython -m pip install --disable-pip-version-check @indexArgs @Packages
    if ($LASTEXITCODE -ne 0) { Write-Warning "$Label 安装失败，运行时将自动降级" }
}

switch ($Vad) {
    "webrtc" { Install-Optional "WebRTC VAD" @("webrtcvad-wheels>=2.0.11") }
    "silero" {
        # torch 的 CPU 轮子在专用源，混装 CUDA 版会白白多下 2GB+
        Write-Host "[start] 安装 Silero VAD(含 torch/onnxruntime, 约 1GB) ..."
        & $VenvPython -m pip install --disable-pip-version-check @indexArgs `
            "silero-vad>=5.1" "onnxruntime>=1.16" `
            --extra-index-url https://download.pytorch.org/whl/cpu
    }
    default { Write-Host "[start] 未选装 VAD 依赖，运行时回退能量门限（仅建议联调）" }
}

# ASR 无需安装任何依赖：Qwen3-Omni 端对端自带 ASR，asr.provider=omni 直接复用推理后端

Install-Optional "soxr 重采样" @("soxr>=0.3")

if ($InstallOnly) {
    Write-Host "[start] 依赖安装完成（-InstallOnly），未启动服务" -ForegroundColor Green
    return
}

# ---- 4. 启动前自检 ----
Write-Host "[start] 启动前自检..."
& $VenvPython tools\check.py --strict
if ($LASTEXITCODE -ne 0) { throw "自检未通过，请先修复上面的报错" }

# ---- 5. 启动 ----
if ($Mock) {
    # mock 后端 + 能量 VAD + 关节流：无 GPU、无额外依赖即可让 Java 侧完整跑通协议
    $env:V3WS_BACKEND__PROVIDER = "mock"
    $env:V3WS_VAD__PROVIDER = "energy"
    $env:V3WS_OUTPUT__PACING_ENABLED = "false"
    Write-Host "[start] 以 mock 后端启动（仅联调，不产生真实语音）" -ForegroundColor Yellow
}

$appArgs = @("-m", "app", "--config", $Config)
# workers>1 时 uvicorn 只能以导入串方式启动，命令行的 --port/--log-level 会被忽略，
# 因此这里不同时下发两者，而是提示改用环境变量，避免“改了端口却没生效”的难查问题
if ($Workers -gt 1) {
    if ($Port -gt 0) {
        Write-Warning "-Workers > 1 时 -Port 不生效，请改用环境变量 V3WS_SERVER__PORT=$Port"
        $env:V3WS_SERVER__PORT = "$Port"
    }
    $appArgs += @("--workers", "$Workers")
} elseif ($Port -gt 0) {
    $appArgs += @("--port", "$Port")
}

Write-Host "[start] 启动中... (Ctrl+C 停止)" -ForegroundColor Cyan
& $VenvPython @appArgs
exit $LASTEXITCODE
