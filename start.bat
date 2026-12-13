@echo off
chcp 65001 >nul
title Get Jobs - 工作无忧
setlocal

REM ===== JDK21 环境 =====
set "JAVA_HOME=D:\jdk-21.0.12.1+1"
set "PATH=%JAVA_HOME%\bin;D:\apache-maven-3.9.9\bin;%PATH%"
cd /d D:\get_jobs

REM ===== 前置检查 =====
if not exist "db\getjobs.db" (
    echo [错误] 缺少数据库文件 db\getjobs.db
    echo        请从 Release 下载 getjobs.db.template 后重命名为 getjobs.db
    pause
    exit /b 1
)
if not exist "build\libs\get_jobs-2.0.1.jar" (
    echo [错误] 缺少 jar 包 build\libs\get_jobs-2.0.1.jar
    echo        请先运行 build.bat 构建
    pause
    exit /b 1
)

echo.
echo ============================================
echo   Get Jobs 启动中...
echo   管理页面: http://127.0.0.1:9527
echo   首次启动会自动弹出 Chrome 并引导登录各平台
echo   关闭本窗口即停止服务
echo ============================================
echo.

set "JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=%SystemRoot%\Temp"
java -jar build\libs\get_jobs-2.0.1.jar
pause
