# 招聘网站在线经历

在简历工作台点「在线经历」。可从已保存简历选取条目，也可录入已经核实的经历。导入时读取明确标注的字段和精确到月的日期，未识别的值由用户补充。原简历保留。模拟项目保留可见的模拟标识，模拟任职和实习会被拦截。

预览本批变更后，可点「开始连续填写」。后台会逐条填写、保存并回读确认，完成一条后接着处理下一条；面板显示完成数量，并可暂停、继续或停止。进度写入本机数据库，页面刷新会恢复同一任务；服务重启后，未手动暂停的任务自动恢复，保存结果不明的条目先回读，已确认完成的条目跳过。手动暂停的任务保持暂停，点继续后恢复。

2026-12-10 已在 BOSS 完成同一批三条真实项目描述更新，覆盖保存后未回读时退出服务、新进程恢复及继续填写。三条最终回读一致，其他 19 条网站经历未变。本轮真实验收不覆盖其他平台的批量写入及尚未实现的字段能力。

在 BOSS 试用流程中，读取网站已有条目后会列出新增、更新、相同和待处理项。同名不同日期时可指定要更新的条目，也可确认另增一期。选中「填写此项」打开对应网页表单，网站要求的职位或行业选项可能需要在 Chrome 中选择。回到 Get Jobs 核对，勾选授权后才会保存此项。保存后重新读取网站，核对目标条目和同页其他条目。遇到登录、验证、必填项缺口或回读异常，界面会显示暂停原因。

## 平台状态

2026-12-10 连续填写复查：猎聘、智联、51job 已各通过三条连续更新的隔离浏览器测试，覆盖保存后新进程回读，以及重新登录导致编辑表单丢失后的原批次恢复。BOSS 工作经历的行业核验状态也已持久化。三站的本轮真实批量保存尚未完成：51job 当前简历只有一条工作经历，猎聘和智联的个人简历页显示登录入口。隔离测试不能代替真实网站验收。

本轮另复现并修正智联登录误判：扫码页缺少首页登录按钮时曾被当作登录成功，后台探测还会导航到登录页。现在探测只读取现有页面，以账号或已选简历标识为依据，也检查同一浏览器中其他已登录标签；不再由后台探测自动打开扫码页。持久化浏览器目录仍为当前数据目录下的 browser-data，本次没有清除或更换登录资料。

以下为此前 2026-11-28 的单条表单验收记录；当前批次验收以上文及本机任务记录为准。猎聘与智联各完成过一次真实网站保存及回读。

| 平台 | 已验证 | 当前支持状态 |
| --- | --- | --- |
| BOSS直聘 | 2026-12-10 三条真实项目连续保存回读一致，并完成服务退出后恢复。 | 已接入连续填写试用；行业等网站必选字段缺失时需要补充。 |
| 猎聘 | 已在登录后的中文简历核对 1 条工作经历，自动填写「职责业绩」、保存并回读一致。 | 已验证已有工作条目的职责业绩更新。已有项目描述更新通过隔离测试。 |
| 智联招聘 | 已在登录后的简历展开「查看全部」，读取到 4 条经历，自动补上指定条目的实习标记、保存并回读一致。 | 已验证已有条目的实习标记更新。已有项目描述更新通过隔离测试。 |
| 51job | 已打开登录后的简历中心，核对当前「我的简历1」中的 1 条工作经历。 | 描述更新试用，支持已有工作、实习和项目。真实帐号上的自动填写、保存和保存后回读待验证。 |
| LinkedIn | 登录页可达，官方帮助说明个人档案的经历与项目栏目。 | 登录后的表单待核实，自动填写尚未接入。 |

[BOSS 在线简历](https://www.zhipin.com/web/geek/resume) · [猎聘我的简历](https://c.liepin.com/resume/getdefaultresume) · [智联我的简历](https://i.zhaopin.com/resume) · [51job 简历中心](https://www.51job.com/resume/center?lang=c) · [LinkedIn 经历帮助](https://www.linkedin.com/help/linkedin/answer/a593695) · [LinkedIn 项目栏目](https://www.linkedin.com/help/linkedin/answer/a540837/add-sections-to-your-profile)

此次真实验证通过 Get Jobs 的在线经历流程执行。两站均返回保存成功，刷新回读与选定变更一致。LinkedIn 跳过，投递次数为 0。真实验收记录位于 build/online-experience-recruiting-qa/real-website-verification-20261128.json。

## 51job 描述更新试用

在 51job 简历中心选定要更新的简历，在 Get Jobs 选择已核实的经历并读取差异。经历类型、公司或项目名称、职位和日期必须与网站现有条目一致。匹配后可逐条填写描述。项目没有独立角色栏，本版本没有将角色或业绩自动合入描述。新增、修改其他字段、重名且同日期，以及切换简历需在网站或 App 接管时会暂停。

预览先展示网站原文和拟写描述。保存前再次核对所选简历与表单。保存后刷新简历中心，复核目标描述与同页其他已读取经历。网站校验失败或回读有差异时，先核对网站状态再决定是否重试。

## 猎聘与智联更新试用

选择平台，录入或选取已核实的经历，再点「读取网站并预览」。公司或项目名称、职位和起止年月需与已有条目对应。智联会分别展开工作／实习和项目列表。需要补实习标记时，在返回后的「对应网站条目」中明确选择现有记录，重新预览可见经历类型的差异。

填写后核对原值和拟写值。网站原有的行业、职位类别、项目职责、技能标签及日期由表单保留。新增条目和修改职位、日期仍待接入。遇到校验失败可在网站关闭表单，再回 Get Jobs 重新预览。每次授权仅对应所选的一条变更。

## 隔离验收

在仓库根目录执行下列 PowerShell 命令。浏览器用例拦截全部外网请求，由本地 HTML 夹具替换招聘网站页面。

```powershell
$env:PLAYWRIGHT_NODEJS_PATH = (Get-Command node.exe).Source
$env:GETJOBS_BROWSER_TEST = '1'
.\gradlew.bat test --tests 'com.getjobs.application.service.OnlineExperienceTest*' --tests 'com.getjobs.worker.online.OnlineResumeListingTest' --tests 'com.getjobs.application.service.Job51OnlineExperienceTest' --tests 'com.getjobs.application.service.RecruitingOnlineExperienceTest'
Remove-Item Env:GETJOBS_BROWSER_TEST
```

BOSS 的 12 项隔离用例覆盖新增、更新、去重、部分选择、缺失字段、模拟标识、显式选择同名条目、网站验证、登录失效、保存失败和回读不一致。猎聘、51job 和智联新增 4 项隔离用例，覆盖简历选择、日期及角色识别、登录和验证状态。51job 描述更新用例还覆盖只更新所选条目、保留其他字段、跨简历拦截、网站校验失败、登录中断和回读不一致。猎聘、智联的用例覆盖展开完整列表、明确选择后补实习标记、已有项目描述、保留其他字段、取消、不重复提交、保存失败、回读不一致与登录中断。界面测试检查四站的保存授权。

下面的构建命令使用单独的前端输出目录，避免影响正在运行的源码 Web 实例。界面测试使用本地模拟接口，检查选中条目、原文与差异、保存授权、窄屏布局。

```powershell
Push-Location front
$env:GETJOBS_WEB_EXPORT_DIRECTORY = 'build/online-experience-recruiting-ui'
pnpm build:desktop
Pop-Location
node src/test/scripts/online-experience-smoke.cjs front/build/online-experience-recruiting-ui build/online-experience-recruiting-qa
```

Windows 试用包位于 `desktop/release/GetJobs-online-experience-recruiting-verified`。生成试用包的命令如下。若本机 19527 端口正在运行旧版，在试用包目录配置 `GetJobs.local.json`，给试用版指定独立后端端口和数据目录。此次交付使用 29535 和单独测试数据目录。

```powershell
.\gradlew.bat bootJar installPatchrightDriver
$env:GETJOBS_DESKTOP_UI_DIRECTORY = (Resolve-Path 'front/build/online-experience-recruiting-ui').Path
$env:GETJOBS_DESKTOP_OUTPUT = Join-Path (Get-Location) 'desktop/release/GetJobs-online-experience-recruiting-verified'
node desktop/build.mjs --package-only --generic
```

本轮的验收截图和 Windows 启动回执位于 `build/online-experience-recruiting-qa`。Windows 实际启动验证检查了简历页面与平台状态。
