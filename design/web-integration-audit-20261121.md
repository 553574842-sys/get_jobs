# Get Jobs：原有能力与新 Web 接入差异清单

核对日期：2026-11-21。范围：D:/get_jobs 中的主简历工作台、现行研究面板、旧版兼容经历生成页、PDF 编辑器、五个平台页面及相应控制器，与 front/public/web-preview 比较。

本次为代码与入口审计，没有调用模型、启动投递或重新验证招聘平台可用性。表中“原有”指找到实现和相应入口或接口；不能据此认定当前登录、密钥、网络与第三方平台执行均正常。

## 核心结论

新 Web 当前为独立交互原型：没有业务 API 调用，预览服务也明确不转发 /api/ 和 /research。因此原型中的本地资料、成品快照、连接和任务状态不能算作接入了原业务。

原型已经实现的本地交互包括文本编辑与 TXT/Markdown 导入、三种版式示意、照片添加/移除、独立浏览器暂存、演示成品快照、演示任务、搜索和筛选、主题以及浏览器打印。另有跳转到原 PDF 编辑器的入口。以下清单着重列出尚未迁入的真实能力。

## 一、原有能力尚未迁入：12 组

| 编号 | 原有功能 | 已找到的原实现 | 新 Web 当前情况 | 应归属的位置 |
| --- | --- | --- | --- | --- |
| A01 | PDF、DOCX、TXT、Markdown 资料导入，解析内容后核对；创建、更新母版及修订检查 | 主简历页；ResumeController 的 import、documents 接口 | 只有独立本地文本和 TXT/Markdown 导入，未连接原母版及 PDF/DOCX 解析 | 我的资料 |
| A02 | 岗位诊断：已有优势、岗位差距、待补事实、岗位词语对照；依据母版形成建议 | 主简历页 diagnose；reviews 接口 | 选择岗位只改演示文稿的方向，未实际诊断和生成建议 | 制作简历 → 岗位与内容 |
| A03 | 选择项目和要点、调整顺序、教育优先、建议与原文证据对应 | ResumeProjectPlan；reviews/{id}/project-plan | 未迁入真实项目选择器；原型固定教育在前 | 制作简历 → 选经历与排序 |
| A04 | 逐条查看原文/建议/理由/证据；接受、保留原文、撤销；核实新增或强化表述 | 主简历页 suggestions；逐条 decision 接口 | 只有直接编辑示例文本，缺少建议审核过程 | 制作简历 → 确认修改 |
| A05 | 真实资料母版、岗位版本、原文快照、修改历史、继续未完成诊断、修订冲突检查 | ResumeService；主简历页我的简历与修改记录 | 只有原型独立的 localStorage 快照，未读取现有简历与历史 | 我的简历 → 版本与修改记录 |
| A06 | 38 款模板目录、按类别筛选、缩略图比较、字号与行高设置、保存版式、服务端实际 PDF 预览与分页、下载 | resume-templates.json；ResumeTemplatePicker；layout/preview/pdf 接口 | 只有 3 种版式示意和浏览器打印；完整模板库与原 PDF 渲染服务未接 | 编辑器 → 排版 / 模板库 |
| A07 | 上传参考 PDF/DOCX/图片；本地解析或 GPT 分析；栏目内容、字体字号、配色、留白、分割线、照片、原稿多页预览、笔记复制 | ResumeReferenceAnalysis；reference-analysis 接口 | 只有说明弹窗，没有上传分析、报告或笔记工具 | 排版 → 参考简历 |
| A08 | 岗位目录与自定义岗位；无 JD 的岗位画像；JD 文字/截图；按时间、国家城市、行业、企业规模、指定企业及世界 500 强条件研究；候选案例、异步状态、来源、量化复核与交接；实际经历生成整份简历及导出 | experience.html、experience-legacy.html、research/panel.py、research.py、ResumeExperienceWorkflow、ResumeResearchCase | 仅岗位方向示例与工具说明；原来的研究、生成、复核、草稿与入简历链路未迁入 | 制作简历 → 岗位画像 / 经历生成；案例研究为可选分支 |
| A09 | 查询已保存的 Boss 岗位，将具体公司、岗位和 JD 带入诊断；平台独立的岗位数据、搜索条件及选项 | 主简历页 findJobs；Boss list 与各平台 config/options | 岗位中心仅有 3 条写在代码中的演示 JD；尚未连接真实岗位与条件 | 岗位中心 |
| A10 | 以已保存文稿生成 Boss 附件预览；导入成品 PDF 并合并页面为图片；显示来源与修订；确认后启用；独立图片上传和发送开关；领英独立上传 PDF | ResumeDelivery、ResumeDeliveryService、Boss 附件配置、领英 resume-file | 核对窗口只展示演示文件名和形式说明；没有生成图片、启用真实附件或上传实际文件 | 投递准备 → 附件核对 |
| A11 | 真实平台登录/退出、条件保存、启动/停止、状态刷新或 SSE、记录；平台特有的 AI 沟通、黑名单、过滤、申请问答、确认/跳过及结果核对；统计、岗位列表和 CSV 导出 | Boss、猎聘、51job、智联、领英页面、分析组件与控制器 | 平台连接、执行器和任务均为模拟；各平台真实能力和数据尚未迁入 | 平台连接、投递任务、平台专属条件、分析 |
| A12 | 模型地址/名称/密钥保存；AI 技能介绍与提示词；Boss AI 开关；系统健康与运行诊断；企业微信通知配置 | env-config、ai-config；Config/AiConfig/Health/Playwright 控制器 | 只有主题、演示 JSON 导出和数据重置；未读取或保存真实设置，也未调用模型 | 设置；任务相关提示按需出现 |

### A08 经历生成链路需完整保留的能力

- 目标岗位的分类目录、关键词搜索和自定义岗位。
- 有具体 JD 与无 JD 的岗位方向两种路径；原旧版还支持粘贴 JD 截图。
- 岗位画像展示招聘样本与共通能力，保留样本依据。
- 研究条件和异步研究任务、失败原因及可继续的状态。
- 原始来源、项目及企业信息、原贡献归属、模拟测算标记和核验材料。
- 研究、独立量化复核及退回修复等处理环节。不能用一个新页面按钮替代这些既有规则。
- 以真实个人经历为事实来源，生成整份岗位简历；企业案例只用于有依据的写法参考。
- 草稿编辑/保存/恢复，选择要点，选入已有简历或另存版本。
- Markdown 与相应经历 PDF 导出。

经历草稿接口已包含的硬性校验：至少两个独立项目；每项目 3–4 条；四字能力标题；每项目至少两个不同条目含有依据的百分比；原项目名、指标与证据对应；缺失材料返回待补项。上述规则存在于特定的经历草稿入口，不能笼统宣称所有生成入口已统一执行。新 Web 尚未接入这套校验。

### A11 平台差异不能在迁移时抹平

| 平台 / 功能 | 原页面中的能力 | 新 Web 遗漏 |
| --- | --- | --- |
| Boss 搜索和筛选 | 城市、岗位类型、行业、薪资、经验、学历、规模、融资阶段，HR 活跃过滤 | 原型没有真实搜索条件表单或保存 |
| Boss 沟通 | AI 或默认打招呼、再次沟通开关与消息列表 | 没有迁入配置与真实执行 |
| Boss 黑名单 | 公司、岗位、HR 的新增与删除 | 没有页面或接入 |
| Boss 图片简历 | 上传、预览、启用自动发送；简历工作台确认附件 | 只有附件形式文字说明 |
| 猎聘 / 51job / 智联 | 各自的关键词、地区、薪资选项，登录和任务状态、岗位与分析数据 | 不能用“模拟连接”视为支持原有平台操作 |
| 领英 | 站内 Easy Apply；地区、额度、自动提交开关；独立简历文件 | 未接入实际申请和条件 |
| 领英问答与人工节点 | 保存问题原文与真实答案；暂停/继续、确认/跳过；无法确定结果时核对记录 | 没有问答库或真实确认节点 |
| 分析与导出 | 原分析页有统计图、岗位列表、筛选和 CSV 导出；能力按平台而异 | 原型没有真实分析数据或 CSV 导出。原型导出 JSON 仅为演示工作区 |

## 二、部分承接，尚未成为统一新界面

PDF 原稿自由编辑已实现，原型有链接进入原编辑器。因此不能说 PDF 编辑功能完全没有入口，也不能说它已被迁移到新编辑器内部。

原编辑器已有：原生文字、线条/路径、图片及组合对象的选择和移动、缩放、文字修改、逐字拆分、多选/框选、键盘微移、对齐/分布、添加文字和线条、删除、撤销重做、页码与缩放、对象列表、本机草稿恢复和编辑版导出。

新原型尚未统一这套编辑器的界面，也未把原稿编辑后的文件登记为真正的可投递成品。模板生成 PDF → 原编辑器的旧交接已有代码；原编辑器 → 新成品库 → 真实投递的统一交接尚待开发。

## 三、原本尚未完成，应单列为新增工程

以下功能不应算作“原有能力被遗漏”：

1. 所有招聘平台统一的岗位收藏、任务队列、状态语义和结果页面。原来主要是分平台实现。
2. 统一的成品文件版本模型：包括原稿编辑版、平台附件、任务使用文件及可追溯关系。新原型仅演示这种关系。
3. 从参考简历分析报告直接生成/应用可编辑模板。原来提供分析和笔记，未找到一键应用的实现。
4. 用户明确触发、预览差异后应用的自动整理排版。尚未实现。
5. 规范化的逐条经历库。原主资料编辑仍以整段母版文本为主。
6. 公网多用户的账户与数据隔离、云端文件同步、Web 与本地执行器通信。现有本地运行和单槽暂存不能直接作为完整多用户方案。

## 四、建议接入顺序

优先级为本次产品与实现判断，未作工时承诺。

- P0：资料导入和旧数据读取；完整经历生成链路及质量规则；JD 诊断、项目筛选、修改确认；完整模板库和真实 PDF 输出。先恢复从资料到简历成品的实际能力。
- P1：PDF 编辑后保存成品、真实平台附件、平台条件与任务执行、结果核对、历史与分析导出。再形成可追溯的提交路径。
- 配套接入：模型配置和必要运行状态必须与依赖它们的功能一起接入；参考简历、案例研究等工具保留可发现入口。
- 新增工程：统一文件/任务模型与部署方式单独实现和验收，避免把演示状态当作后端已经存在。

## 五、入口核对补充与更正

此前检查经历生成接口时，遗漏了 experience-legacy.html。该兼容页确实调用 role-profile、draft、pdf 等经历接口，且桌面运行时在研究服务未接入时会将 /experience.html 映射到该页。因此正确归类为“旧版兼容流程已有，新 Web 尚未迁移”，不应归类为“从未有前端调用”。

源项目当前同时保留新研究面板、兼容经历生成页和主简历工作台。迁移应按能力合并，保留各自的数据与规则，避免只迁移其中一个页面而丢失另外两个入口的功能。

## 六、主要代码依据

- 新原型：[app.js](D:/get_jobs/front/public/web-preview/app.js)、[预览服务](D:/get_jobs/src/test/scripts/web-preview-serve.cjs)
- 主简历流程：[page.tsx](D:/get_jobs/front/app/resume/page.tsx)
- 简历接口：[ResumeController.java](D:/get_jobs/src/main/java/com/getjobs/application/controller/ResumeController.java)
- 经历生成与校验：[ResumeExperienceWorkflow.java](D:/get_jobs/src/main/java/com/getjobs/application/service/ResumeExperienceWorkflow.java)、[ResumeExperienceDraft.java](D:/get_jobs/src/main/java/com/getjobs/application/service/ResumeExperienceDraft.java)
- 经历旧版兼容页：[experience-legacy.html](D:/get_jobs/front/public/experience-legacy.html)
- 当前研究页与研究链路：[experience.html](D:/get_jobs/front/public/experience.html)、[research.py](D:/get_jobs/research/research.py)
- 案例文本与入简历：[ResumeResearchCase.tsx](D:/get_jobs/front/app/resume/ResumeResearchCase.tsx)
- 模板目录与选择：[resume-templates.json](D:/get_jobs/src/main/resources/resume-templates.json)、[ResumeTemplatePicker.tsx](D:/get_jobs/front/app/resume/ResumeTemplatePicker.tsx)
- 参考分析：[ResumeReferenceAnalysis.tsx](D:/get_jobs/front/app/resume/ResumeReferenceAnalysis.tsx)
- 原稿编辑：[PdfEditor.tsx](D:/get_jobs/front/app/resume/editor/PdfEditor.tsx)
- Boss 附件交接：[ResumeDelivery.tsx](D:/get_jobs/front/app/resume/ResumeDelivery.tsx)
- 平台条件与任务：[Boss](D:/get_jobs/front/app/boss/page.tsx)、[猎聘](D:/get_jobs/front/app/liepin/page.tsx)、[51job](D:/get_jobs/front/app/51job/page.tsx)、[智联](D:/get_jobs/front/app/zhilian/page.tsx)、[领英](D:/get_jobs/front/app/linkedin/page.tsx)
- 配置：[环境配置](D:/get_jobs/front/app/env-config/page.tsx)、[AI 配置](D:/get_jobs/front/app/ai-config/page.tsx)
- 兼容路由：[runtime.cjs](D:/get_jobs/desktop/runtime.cjs)
