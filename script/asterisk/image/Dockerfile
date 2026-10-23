# syntax=docker/dockerfile:1.7
# ---------- 构建阶段：编译开源 G.729 转码模块（codec_g729，基于 bcg729） ----------
# Asterisk 开源内核只带 format_g729（仅透传的容器格式），G.729<->PCM 编解码器需外树编译，
# 否则通话协商到 G.729 时 AudioSocket 等 PCM 消费方会报：
#   Unable to find a codec translation path: (slin) -> (g729)
#
# 跨平台说明：
#   1) andrius/asterisk 基础镜像本身即 multi-arch（amd64/arm64），配合 buildx --platform 即可；
#   2) codec_g729 由 bcg729（纯 C）静态链入，无架构相关汇编，跟着 builder 架构原生编译；
#   3) builder 阶段必须跑在 $TARGETPLATFORM 上——Asterisk 的 ./configure 会生成
#      架构相关的 buildopts.h/build.h，交叉编译要额外准备工具链，收益低、坑多，不推荐。
ARG ASTERISK_IMAGE=andrius/asterisk:22.11.0_debian-trixie

FROM --platform=$TARGETPLATFORM ${ASTERISK_IMAGE} AS g729-builder

# buildx 自动注入 TARGETPLATFORM / TARGETARCH / BUILDPLATFORM
ARG TARGETPLATFORM
ARG TARGETARCH
ENV DEBIAN_FRONTEND=noninteractive

RUN echo "[g729-builder] target=${TARGETPLATFORM} arch=${TARGETARCH}" && \
    apt-get update && \
    apt-get install -y --no-install-recommends build-essential cmake git curl ca-certificates pkg-config \
        libedit-dev libjansson-dev uuid-dev libxml2-dev libssl-dev libsqlite3-dev && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

RUN ASTERISK_VERSION=$(asterisk -V | awk '/^Asterisk/ {print $2; exit}') && \
    echo "Building G.729 headers against Asterisk ${ASTERISK_VERSION}" && \
    test -n "${ASTERISK_VERSION}" && \
    mkdir -p /usr/src/asterisk && \
    (curl -fsSL -o /tmp/asterisk.tar.gz "https://downloads.asterisk.org/pub/telephony/asterisk/asterisk-${ASTERISK_VERSION}.tar.gz" || \
     curl -fsSL -o /tmp/asterisk.tar.gz "https://downloads.asterisk.org/pub/telephony/asterisk/old-releases/asterisk-${ASTERISK_VERSION}.tar.gz") && \
    tar xz -f /tmp/asterisk.tar.gz -C /usr/src/asterisk --strip-components=1 && \
    rm -f /tmp/asterisk.tar.gz && \
    cd /usr/src/asterisk && \
    ./configure --quiet --without-pjproject && \
    make include/asterisk/build.h include/asterisk/buildopts.h

RUN git clone --recurse-submodules https://github.com/ioanmario/asterisk-codec-g729.git /usr/src/asterisk-codec-g729 && \
    cd /usr/src/asterisk-codec-g729 && \
    make ASTERISK_INCLUDE=/usr/src/asterisk/include install

# ---------- 运行阶段 ----------
FROM --platform=$TARGETPLATFORM ${ASTERISK_IMAGE}

ARG TARGETARCH
ENV DEBIAN_FRONTEND=noninteractive

# 安装依赖（curl 用于录音结束后将完整录音回传到 Java 服务）
RUN apt-get update && \
    apt-get install -y odbc-mariadb curl && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

# 构建阶段产出的 G.729 转码模块，启动后由 modules.conf 的 autoload=yes 自动加载
COPY --from=g729-builder /usr/lib/asterisk/modules/codec_g729.so /usr/lib/asterisk/modules/

# 将自定义配置文件复制到 /etc/asterisk/，覆盖基础镜像中的默认配置
COPY conf/ /etc/asterisk/

# 启动脚本：根据环境变量生成 /etc/odbc.ini 并动态替换配置中的占位符
COPY entrypoint.sh /entrypoint.sh
# 消除 Windows 工作区引入的 CRLF：shebang 带 \r 会导致 exec ENOENT，conf 带 \r 会引起解析怪癖
RUN chmod +x /entrypoint.sh && \
    sed -i 's/\r$//' /entrypoint.sh && \
    find /etc/asterisk -type f -not -path '*/music/*' -exec sed -i 's/\r$//' {} +

# 架构提示：Debian 变体在 amd64 上自带 Digium 二进制 codec_opus.so（转码），
# arm64 上仅含 res_format_attr_opus.so（透传，无转码）。若业务需要 Opus<->PCM 转码，
# 请在 arm64 上改用 Alpine 变体（andrius/asterisk:22-alpine，含开源 libopus）或自行编译 codec_opus。
RUN echo "Runtime arch=${TARGETARCH}; Opus transcoding only on amd64 (arm64 = passthrough)"

EXPOSE 5060/udp 5060/tcp 5038/tcp 10000-20000/udp

ENTRYPOINT ["/entrypoint.sh"]

CMD ["/usr/sbin/asterisk", "-vvvdddf", "-T", "-W", "-p"]