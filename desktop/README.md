# Get Jobs 桌面版

双击本目录的 **GetJobs.exe**。管理界面在独立窗口内显示，后端自动启动，不显示命令窗口。

- 本机版通过旁边的 `GetJobs.local.json` 沿用原项目的数据目录，数据库、配置、登录态和图片简历继续使用原位置。
- 桌面后端默认使用本机端口 19527。检测到该端口已有 Get Jobs 服务时直接连接；关闭窗口不会终止该已有服务。
- 桌面版自行启动的服务会在关闭窗口时退出，避免后台残留。正在进行的投递也会停止。
- 招聘平台自动化仍使用本机 Chrome，需要保留 Chrome 安装。
- 软件目录必须整体保留。需要移动时一起移动整个 `GetJobs` 文件夹，或为 exe 创建桌面快捷方式。
- 在其他电脑使用时，移除 `GetJobs.local.json`，首次启动会在 `%APPDATA%\GetJobs\data` 创建空配置和数据库。发布包的空库仅含表结构与平台字典，不包含个人配置、Cookie 或投递记录。

当前 Windows 目录包含 Java 21、Node 驱动和研究服务的 Python 运行环境。打开软件会一起启动工作台与研究服务。运行日志保存在数据目录的 `research` 文件夹，生成参考使用本机 Codex 登录。

## 企业查询

企业候选来自 Companies House 清洗名录。将 `companies-house-export` 放入应用数据目录，或将环境变量 `GETJOBS_COMPANY_DIRECTORY` 指向该目录。首次搜索读取 `output_uk` 的三份全英 CSV 以及同目录中存在的 `uk_no_accounts_filed.csv`，并生成可重建的 SQLite 索引。后续查询复用索引，CSV 更新后重新生成。服务端可直接读取[预建 SQLite 索引](DEPLOY-web.md)。

页面按注册城市、成立日期、岗位标签、申报业务和 JD 返回匹配结果，每次最多显示前 100 家。世界 500 强及按员工数分档的筛选使用已核实的补充资料，申报分类可用于结果排序。

## 从源码构建

准备 JDK 21、Node.js 和现有前端依赖，在项目根目录执行 `powershell -ExecutionPolicy Bypass -File build-desktop.ps1`。
首次构建需要联网下载 Electron。输出为 `desktop/release/GetJobs/GetJobs.exe`。

在 Windows 源码目录运行 `./start-web.ps1` 可启动本地网页。入口使用当前项目构建出的后端和页面，以及 `desktop/research` 中的企业与岗位资料。默认访问 `http://127.0.0.1:8787`，从首页的「实习经历参考」进入；已保存的参考仍在数据目录中。

源码检查：`npm --prefix desktop test`。桌面层禁用 Node 集成，启用上下文隔离和沙箱，仅在本机回环地址提供页面与 API 转发。

应用遵循仓库的 PolyForm Noncommercial 1.0.0 授权。Electron/Chromium 的许可证位于目录内的 LICENSE 与 LICENSES.chromium.html；Java 的第三方许可证位于 resources/backend/runtime/legal。

## 简历工作台

「自由编辑 PDF」可打开原稿，选择并拖动文字、线条和图片，修改文字、字体、字号、颜色和尺寸。支持框选、多选对齐、逐字拆分、撤销重做、本机暂存恢复及导出编辑版。在「排版与交付」点击「自由微调 PDF」，可直接带入当前生成的简历。

编辑阶段在本机处理 PDF，保留原文件。扫描文字需要先进行 OCR；PDF 中的原稿组合当前按整体移动、缩放。编辑器不会自动重排对象。暂存保存在数据目录的 `resume-pdf-editor` 文件夹；引擎及字体授权说明随界面文件放在 `resources/ui/pdf-editor`。

侧栏「求职材料 → 简历工作台」支持导入和保存母版、选择已有 Boss 岗位、诊断差距、逐条确认修改、保存岗位版本与导出 PDF。「检查 PDF 分页」生成与导出相同排版的 PDF，并显示实际页数。

涉及新增岗位词语或职责增强的建议，需要先勾选事实核实再接受。正文与岗位描述会发送给「环境配置」中设置的模型；空配置需要先填写。双栏 PDF、Word 表格和文本框的提取顺序需核对，扫描版 PDF 需要先识别文字。

在原程序仍运行时，可设置 `GETJOBS_DESKTOP_OUTPUT` 为 `desktop/release` 内的另一目录进行并排构建。切换版本前请先退出旧程序，保留原有 `GetJobs.local.json` 以沿用数据目录和启动设置。
