#!/bin/bash
set -e

# -------------------------------------------------------
# 1. 生成 odbc.ini（如果缺失或为空）
# -------------------------------------------------------
if [ ! -s /etc/odbc.ini ]; then
    echo "Warning: /etc/odbc.ini is missing or empty. Generating from environment variables..."
    cat > /etc/odbc.ini <<EOF
[asterisk-connector]
Description = MySQL connection to 'asterisk' database
Driver = ${DB_DRIVER:-MariaDB Unicode}
Database = ${DB_DATABASE:-asterisk}
Server = ${DB_HOST:-127.0.0.1}
Port = ${DB_PORT:-3306}
UserName = ${DB_USERNAME:-asterisk}
Password = ${DB_PASSWORD:-asterisk}
Option = ${DB_OPTION:-3}
Charset = ${DB_CHARSET:-utf8}
EOF
fi

# -------------------------------------------------------
# 2. 替换 res_odbc.conf 中的占位符
# -------------------------------------------------------
if [ -f /etc/asterisk/res_odbc.conf ]; then
    if mountpoint -q /etc/asterisk/res_odbc.conf 2>/dev/null; then
        echo "SKIP: res_odbc.conf is bind-mounted, no changes made."
    else
        export DB_USERNAME_VALUE="${DB_USERNAME:-root}"
        export DB_PASSWORD_VALUE="${DB_PASSWORD:-123456}"
        perl -pi -e 's/\{\{DB_USERNAME\}\}/$ENV{DB_USERNAME_VALUE}/g' /etc/asterisk/res_odbc.conf
        perl -pi -e 's/\{\{DB_PASSWORD\}\}/$ENV{DB_PASSWORD_VALUE}/g' /etc/asterisk/res_odbc.conf
        echo "res_odbc.conf: username and password replaced."
    fi
fi

# -------------------------------------------------------
# 3. 配置 pjsip.conf 外网地址
# -------------------------------------------------------
if [ -f /etc/asterisk/pjsip.conf ]; then
    if mountpoint -q /etc/asterisk/pjsip.conf 2>/dev/null; then
        echo "SKIP: pjsip.conf is bind-mounted, no changes made."
    else
        if [ -n "$EXTERNAL_ADDRESS" ]; then
            export EXTERNAL_ADDRESS_VALUE="$EXTERNAL_ADDRESS"
            perl -0pi -e 's/^;\{\{EXTERNAL_ADDRESS\}\}/"external_media_address=" . $ENV{EXTERNAL_ADDRESS_VALUE} . "\nexternal_signaling_address=" . $ENV{EXTERNAL_ADDRESS_VALUE}/me' /etc/asterisk/pjsip.conf
            echo "pjsip.conf: external addresses set to ${EXTERNAL_ADDRESS}"
        else
            perl -0pi -e 's/^;\{\{EXTERNAL_ADDRESS\}\}.*\n//m' /etc/asterisk/pjsip.conf
            echo "pjsip.conf: EXTERNAL_ADDRESS not set, placeholder removed."
        fi
    fi
fi

# -------------------------------------------------------
# 4. 替换 extensions.conf 中的 AGI 地址
# -------------------------------------------------------
if [ -f /etc/asterisk/extensions.conf ]; then
    if mountpoint -q /etc/asterisk/extensions.conf 2>/dev/null; then
        echo "SKIP: extensions.conf is bind-mounted, no changes made."
    else
        export AGI_HOST_VALUE="${AGI_HOST:-smartaster}"
        perl -pi -e 's/\{\{AGI_HOST\}\}/$ENV{AGI_HOST_VALUE}/g' /etc/asterisk/extensions.conf
        echo "extensions.conf: AGI host set to ${AGI_HOST:-smartaster}"
    fi
fi

# -------------------------------------------------------
# 5. 其他固定操作
# -------------------------------------------------------
# 避免重复添加 hosts 记录
if ! grep -q "127.0.0.1 $(hostname)" /etc/hosts 2>/dev/null; then
    echo "127.0.0.1 $(hostname)" >> /etc/hosts
fi

exec "$@"