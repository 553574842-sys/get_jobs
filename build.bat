@echo off
chcp 65001 >nul
title Get Jobs - 构建
setlocal

REM ===== JDK21 环境 =====
set "JAVA_HOME=D:\jdk-21.0.12.1+1"
set "PATH=%JAVA_HOME%\bin;D:\apache-maven-3.9.9\bin;%PATH%"
cd /d D:\get_jobs

echo 开始构建（clean bootJar + patchright driver）...
call gradlew.bat clean bootJar installPatchrightDriver
if errorlevel 1 (
    echo.
    echo [失败] 构建失败，请检查上方日志。
    pause
    exit /b 1
)
echo.
echo [成功] 构建产物: build\libs\get_jobs-2.0.1.jar
pause
