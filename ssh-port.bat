@echo off
chcp 65001 > nul
title SSH 端口转发脚本，中间件部署在云服务器上运行，springboot在本地运行开发
:: ==========================================
:: 1. 基础配置区域
:: ==========================================
set SERVER_IP=115.190.230.175
set USERNAME=wuyong
:: 如果您的密钥不在默认位置，请取消下面一行的注释并修改路径
:: set SSH_KEY=C:\path\to\your\private_key
:: ==========================================
:: 2. 端口映射列表 (注释必须单独一行，不能跟在 set 后面)
:: ==========================================
set PORT_MAPPINGS=
REM MySQL
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 3306:localhost:3306
REM Redis
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 6379:localhost:6379
REM Elasticsearch
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 9200:localhost:9200
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 9300:localhost:9300
REM RabbitMQ
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 5672:localhost:5672
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 15672:localhost:15672
REM MinIO
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 9000:localhost:9000
set PORT_MAPPINGS=%PORT_MAPPINGS% -L 9001:localhost:9001
:: ==========================================
:: 3. 密钥检测与命令构建
:: ==========================================
set SSH_CMD=ssh
REM 如果用户手动指定了密钥路径
if defined SSH_KEY (
    if exist "%SSH_KEY%" (
        echo [信息] 使用手动指定的密钥: %SSH_KEY%
        set SSH_CMD=ssh -i "%SSH_KEY%"
        goto :start_ssh
    )
)
REM 如果未手动指定，尝试读取默认路径
set DEFAULT_KEY=C:\Users\37252\.ssh\id_rsa
if exist "%DEFAULT_KEY%" (
    echo [信息] 检测到默认 SSH 密钥，使用密钥认证...
    set SSH_CMD=ssh -i "%DEFAULT_KEY%"
    goto :start_ssh
)
REM 都没找到
echo [警告] 未检测到 SSH 私钥文件！
echo [警告] 将使用**密码认证**，请准备好密码。
echo [提示] 如需使用密钥，请在脚本中修改 set SSH_KEY=...
echo.
:: ==========================================
:: 4. 启动
:: ==========================================
:start_ssh
echo ----------------------------------------
echo     SSH 隧道启动中...
echo     目标: %USERNAME%@%SERVER_IP%
echo ----------------------------------------
echo.
echo 按 Ctrl+C 停止代理
echo.
%SSH_CMD% %PORT_MAPPINGS% %USERNAME%@%SERVER_IP% -N
echo.
echo [信息] 隧道已断开
pause