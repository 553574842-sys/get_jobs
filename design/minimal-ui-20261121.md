# 岗位分类与说明折叠

日期：2026-11-21。本次只调整岗位选择和界面说明的展示，保留现有生成、资料、审核和量化校验逻辑。

## 改动

- 新增共享岗位选择器：招聘平台来源 → 岗位分类 → 具体岗位；支持关键词搜索与自定义。
- 直接使用现有 experience-roles.json 的目录，包含智联招聘、猎聘、前程无忧的分类。未重新编造岗位分类或修改目录数据。
- 同时用于经历生成的 JD/岗位方向两种模式及主简历诊断流程。切换筛选条件不清空当前岗位，岗位选择不覆盖 JD。
- 现有已填岗位不在目录时保留为自定义内容；目录读取失败时支持重试与继续自定义。
- 页面、卡片、简历区域、参考分析与附件格式等静态说明保留原文，改为问号按钮点击展开。
- 弹层支持点击外部、关闭按钮、Escape；按钮支持键盘与展开状态；通过浏览器原生 popover 顶层避免被面板裁切。
- 经历生成移除重复页头、导航副标题与常驻规则说明栏；岗位和实际经历并排，企业研究默认折叠；手机端顺序排列。
- 保留错误、处理中、已选内容、版本、时间与核验结果等当前状态信息。
- 本机 Web 服务使用当前构建；原 GetJobs.exe 的 UI 资源已同步，更新前保留安装界面备份。

## 验证

- 生产构建及 TypeScript 检查通过。
- 岗位选择器、问号控件、经历生成、共享页头/卡片及本次变更的新页面定向 ESLint 检查通过。
- 8 组定向浏览器检查通过：两模式分类选择、分类和搜索、无结果及自定义恢复、说明默认隐藏与键盘操作、手机边界、主诊断 JD 保留、共享说明控件、目录失败后的恢复路径。无页面 JavaScript 错误。
- 7 组真实后端回归流程通过：真实空态、资料入库、诊断与确认、38 模板和 PDF、原稿编辑交接、经历校验和恢复、导航与手机布局。本次未重复调用真实 GPT 或启动投递。
- 定向 UI 测试只修改隔离浏览器中的表单状态，并对只读资料请求使用测试夹具，没有写入正式业务资料。

## 主要文件

- front/app/resume/RolePicker.tsx
- front/components/ui/help-tip.tsx
- front/app/resume/ExperienceWorkbench.tsx
- front/app/resume/page.tsx
- front/app/components/PageHeader.tsx
- front/components/ui/card.tsx
- front/app/workspace.css、front/app/resume/resume.module.css
- src/test/scripts/minimal-ui-smoke.cjs

截图与结果位于 build/minimal-ui-qa；完整流程回归位于 build/web-integrated-qa/results-core.json。
