# Get Jobs 求职工作台

本仓库基于 [loks666/get_jobs](https://github.com/loks666/get_jobs) 扩展，保留原作者署名及 [PolyForm Noncommercial 1.0.0](LICENSE) 许可证。

## 许可证（白话说明）

本项目沿用原项目的 **PolyForm Noncommercial 1.0.0**：可以免费使用、修改和分发，但**禁止任何商业用途**。MIT 许可证允许商业使用，和“不能商用”相反，所以本项目不使用 MIT。商业授权请联系原作者。

2026-12-10 发布快照提供简历导入与岗位适配、多种中文简历模板、参考简历分析、PDF 自由编辑、经历研究、招聘平台配置、投递管理及在线经历连续填写。

- **Windows 便携版**：在 Releases 下载 ZIP，完整解压后运行 `GetJobs.exe`。包内含 Java、Node 和研究服务运行时；模型与招聘账号在本机配置。
- **Web 源码运行**：安装 Java 21、Node.js、Python 3，分别安装 `front` 与 `desktop` 依赖；执行 `gradlew.bat bootJar installPatchrightDriver`，再执行 `node desktop/web.cjs --source`，默认打开 `http://127.0.0.1:8787`。服务部署见 [Web 部署说明](desktop/DEPLOY-web.md)。
- **构建 Windows 包**：执行 `build-desktop.ps1`。发布使用 `node desktop/build.mjs --package-only --generic` 生成无个人配置的通用包。
- **在线经历填写**：BOSS 支持连续填写、保存回读与断点恢复；猎聘、智联、51job 当前支持已有条目的指定字段更新。各平台的真实网页与隔离测试范围见 [在线经历说明](docs/online-experience.md)。
- **本机数据**：开发环境使用数据目录下的 SQLite 与 `browser-data`；通用桌面包首次启动创建独立本机数据。仓库与发布包不包含个人简历、密钥、登录会话及投递记录。

以下保留原项目介绍与使用资料。

---

<h1 align="center">🍀 Get Jobs【工作无忧】</h1>
<div align="center">

[![Stars](https://img.shields.io/github/stars/loks666/get_jobs?style=flat&label=🌟stars&labelColor=ff4f4f&color=ff8383)](https://github.com/loks666/get_jobs)
[![QQ交流群](https://img.shields.io/badge/🐧QQ交流群-get_jobs-0FB5EB?labelColor=235389&logoColor=white&style=flat)][qq-link]
[![License](https://img.shields.io/badge/📑license-PolyForm-34D058?labelColor=22863A&style=flat)](https://github.com/loks666/get_jobs/blob/main/LICENSE)
![🤏🏻closed](https://img.shields.io/github/issues-search?query=repo%3Aloks666/get_jobs+is%3Aclosed&label=🤏🏻%20closed&labelColor=008B8B&color=00CCCC)
[![Forks](https://img.shields.io/github/forks/loks666/get_jobs?style=flat&label=🏅%20forks&labelColor=800080&color=912CEE)](https://github.com/loks666/get_jobs/forks)
[![Release](https://img.shields.io/github/v/release/loks666/get_jobs?style=flat&label=📦release&labelColor=B8860B&color=DAA520)](https://github.com/loks666/get_jobs/releases)
[![updated](https://img.shields.io/github/last-commit/loks666/get_jobs/main?style=flat&label=🕒%20updated&labelColor=4B0082&color=7B68EE)](https://github.com/loks666/get_jobs/commits/main)

[![JDK](https://img.shields.io/badge/☕JDK-21-FF8C00?labelColor=C04000&style=flat)](https://adoptium.net/temurin/releases/?version=21)
[![Spring Boot](https://img.shields.io/badge/🍃Spring%20Boot-3.5-6DB33F?labelColor=2E7D32&style=flat)](https://spring.io/projects/spring-boot)
[![Gradle](https://img.shields.io/badge/🐘Gradle-9.7-26A69A?labelColor=00695C&style=flat)](https://gradle.org/)
[![Playwright](https://img.shields.io/badge/🎭Patchright-1.62-E2574C?labelColor=A93226&style=flat)](https://github.com/Kaliiiiiiiiii-Vinyzu/patchright)
[![SQLite](https://img.shields.io/badge/🗃️SQLite-3-4FC3F7?labelColor=0277BD&style=flat)](https://www.sqlite.org/)
[![Next.js](https://img.shields.io/badge/⚡Next.js-16-B39DDB?labelColor=5E35B1&style=flat)](https://nextjs.org/)
[![React](https://img.shields.io/badge/⚛️React-19-61DAFB?labelColor=1E88E5&style=flat)](https://react.dev/)

</div>
<div align="center">
<h2 align="center">黑暗无论多么长，光明迟早总是会来的</h2>
<p><strong>我知道你心中有煎熬，有焦虑，像一柄长剑悬在头顶，随时可能落下。</strong><br>
<strong>黎明破晓之时，苦难都将化作勋章</strong></p>
<strong>🪅GUI盛大登场</strong>

<p align="center">
  <a href="https://trendshift.io/repositories/9608">
    <img src="https://trendshift.io/api/badge/trendshift/repositories/9608/daily?language=Java" alt="#1 Java Repository Of The Day" height="55">
  </a>
</p>

</div>

- 🔔 *重要更新*
    - boss，猎聘已更新，目前两平台都可正常使用
    - boss仍然建议手动在boss端投递，使用本项目在PC兜底使用。
    - 本项目采用 PolyForm Noncommercial 1.0.0 协议，允许免费的非商业使用，禁止任何形式的商业使用；商业授权请联系作者
    - 前端项目的编译版本会发布在release页面，如不想启动前端，可将dist文件夹放到resources文件夹下直接启动后端使用
    - [【重要】跳转到文末更新日志](#-更新日志)

### 🌴源码地址

- Github (国外访问)：https://github.com/loks666/get_jobs
- Gitee·码云 (中国大陆)：https://gitee.com/lok666/get_jobs

### 📢 广告位招租

- 本项目月均访问量可观，Star 8.4k+，QQ 交流群活跃，欢迎与求职、AI、开发工具相关的产品洽谈合作
- 合作邮箱：`super_xiang@126.com`，或通过 QQ 群联系

## 🌟 特色功能

- **🖥️ 图形化界面**：直观的网页管理界面，方便配置与运行，降低上手成本。
- **💥 AI 智能匹配**：AI检测岗位匹配度，并根据JD自动撰写个性化的打招呼语（仅限 Boss 直聘）。
- **📷️ 图片简历**：Boos直聘可在发送打招呼语后自动发送图片简历，无须等待HR索要简历，有效提高回复率。
- **🔎 智能过滤**：自动过滤 **不活跃 HR**、 **猎头岗位**、 **目标薪资**，让你的简历投递更精准。
- **📢 实时通知**：通过企业微信消息推送，实时掌握简历投递情况，不错过任何机会。
- **🚫 黑名单功能**：自动更新黑名单企业，避免重复投递不合适的公司，提高投递效率。
- **💬 可选重复沟通**：通过管理页拨片控制是否向已沟通 Boss 再次发送消息，默认关闭，按需开启。
- **🛠️ 易于配置**：集中化配置，只需修改配置文件即可自定义筛选条件，轻松上手。
- **🔄 持久登录**：支持超长 Cookie 登录，大部分平台每周仅需扫码一次，减少重复操作。

### 简历工作台

[简历模板预览目录](docs/resume-templates.md)收录了 280 款图鉴和六款编辑设计。搜索 A01 建筑作品集、A03 分层图纸、B01 品牌手册、C02 日系杂志、D02 数字书页或 E01 瑞士网格，可用当前简历一键生成。勾选 2–6 套模板后，点击「同页对比」可逐页查看并应用选定版式。定制设计流程、示例与检查表见[简历设计与验收](docs/resume-design.md)。

侧栏「求职材料 → 简历工作台」提供面向不同职业的资料管理、岗位诊断、逐条确认修改、排版和交付；首次使用为空白工作区，不预设姓名、职业或个人经历。

1. 导入 PDF、DOCX、TXT 或 Markdown（最大 5 MB），也可以直接粘贴正文。核对提取的文字和段落顺序后保存母版；扫描版 PDF 需要先识别文字。
2. 填写目标岗位和完整岗位描述，点击「开始岗位诊断」。模型沿用「环境配置」，正文与岗位描述会发送给所配置的模型服务。
3. 在「选经历与排序」核对 JD 要求和对应的原文，确认项目与要点的顺序、取舍及短标题。母版在「项目经历」下使用独占一行的项目名称和带项目符号的要点时，可按项目排序。可识别的教育经历可在岗位版前移。项目边界不清时可继续逐条改写。
4. 逐条接受或保留原文，随时撤销决定。接受的修改更新岗位版本预览，母版单独保留。
5. 全部建议处理完毕后点击「保存版本并排版」，选择经典单栏、清晰分区或紧凑排版，调整正文字号与行距，生成真实分页预览后导出 PDF。历史诊断、决定和版本保存在本机 SQLite 中；未保存的母版编辑在当前浏览器保留草稿。

数字与原文定位由程序校验，职责、技能、公司和成果的真实性仍需人工核实。岗位词语对照只表示文字是否出现，不代表企业筛选结果。导出的 PDF 使用 A4 单栏排版和可选中文字，内容较长时自动分页。

PDF 导出复用浏览器运行时：macOS 桌面包使用内置浏览器；Windows 使用本机 Microsoft Edge。导出不会自动下载浏览器。新增数据库表只用于简历与诊断记录，不改变原有平台配置。

「从已有 Boss 岗位选择」可查询公司或岗位并带入已保存的描述；没有完整描述的记录需要补充后再诊断。「生成排版预览」生成与导出相同排版的 PDF 并显示实际页数，正文或排版变化后需要重新生成预览。每份简历的排版设置随简历保存在本机 SQLite，PDF 下载和 Boss 附件生成使用相同设置。

涉及新增岗位词语或“主导、独立负责、精通”等职责增强的建议，会列出文字风险提示；先核实并勾选事实确认，才能接受这类建议。确认结果随诊断保存。此检查覆盖文字对照，无法自动证明事实真实性。

使用 MiniMax 国内 M3 时，在「环境配置」保存 Base URL `https://api.minimax.cn/v1`、模型 `MiniMax-M3` 和国内平台 API Key。调用使用 Chat Completions，并启用 `reasoning_split` 将思考内容与结果正文分开；服务端状态码异常或正文截断时会拒绝生成诊断。接口参数见 [MiniMax 官方文档](https://platform.minimax.cn/docs/api-reference/text-openai-api)。开发者可设置本机环境变量 `MINIMAX_API_KEY` 和 `GETJOBS_TEST_MINIMAX=1`，运行 `MiniMaxResumeIntegrationTest`，使用临时数据库与虚构简历验证真实接口。

#### 将确认后的简历用于 Boss 投递

工作台按「我的资料 / 制作岗位简历 / 我的简历」组织。「我的简历」可查阅岗位版本和修改记录，归档版本可复制成新母版。

在「排版与交付」可以生成已保存简历的 Boss 附件预览；已有成品 PDF 可从首页「直接交付 PDF」进入，跳过资料提取和模型诊断。这里直接渲染 PDF，不重新提取文字或改写内容；1 至 4 页依原顺序合并成一张图片（PDF 最大 5 MB，生成图片最大 10 MB）。

核对图片后点击「设为 Boss 图片简历」，才会替换 Boss 管理页的当前图片附件。预览、取消均不替换；该按钮不启动任务，也不改变「发送图片简历」开关。后续投递沿用 Boss 管理页的开关和筛选配置。工作台会显示当前附件的来源名称、修订号（若来自已保存简历）、页数与更新时间；来源记录和图片哈希绑定，旧上传附件会明确提示来源版本未记录。Boss 任务运行中会拒绝更换；简历版本或另一页面的附件已更新时，需要重新预览。

本机只保留一份待确认预览，30 分钟有效，重启或生成另一份预览后旧预览失效。这一连接使用当前选定的一份全局 Boss 图片附件，不会在批量投递时按每条 JD 自动重写或自动切换附件；其他平台仍使用原流程。

### 🔞️ 注意事项

- ❌必须要关闭墙外代理，由于主要针对的国内平台，墙外代理会导致页面加载缓慢
- 💪🏻如你有“折腾精神”希望自己配置，QQ群内提供免费答疑，如你不想麻烦，可进入群聊查看群公告
- 📰由于不同系统的页面不一样，导致可能不兼容，文末会给出文档，尽可能让大家能自定义修改
- 🚩如您不方便访问github，可使用码云镜像 (中国大陆)版本：[gitee/getjobs](https://gitee.com/lok666/get_jobs)

> 已经有人在交流群里 **发广告** 等与本项目无关的信息
> 如果带着不同目的或者没想清楚就进群的
> 一经发现群主会对您的家人及朋友进行亲切 (**没有素质**)的问候
> 并将您请出群聊，请珍惜交流的机会，谢谢！

## 🚀 如何使用？

### 1️⃣ 使用git拉取代码

```
git clone https://github.com/loks666/get_jobs.git
cd get_jobs
```

### 2️⃣ 环境配置:Gradle、JDK21

- 目前程序自动判断系统环境，自动下载对应的chromedriver，并进行浏览器操作，需解决网络问题。

更多环境配置详情请点击：📚 [环境配置](https://github.com/loks666/get_jobs/wiki/环境配置)

### 3️⃣ 下载数据库文件（新用户必做）

本项目不会自动建表， **没有数据库文件无法启动**。为避免把开发者本机的配置和登录态一起发布，仓库中不包含数据库文件，请从
release 页面下载空数据库：

1. 到 [最新 release](https://github.com/loks666/get_jobs/releases/latest) 下载 `getjobs.db.template`
2. **把它重命名为 `getjobs.db`**
3. 放到项目根目录的 `db/` 文件夹下，最终路径为 `db/getjobs.db`

这个空库已经带好了 16 张表的结构和各平台下拉框的字典数据（城市、行业、经验、学历等共 673 条），配置、Cookie、投递记录都是空的，由你自己在网页端填写。

> ⚠️ 老用户升级时不要覆盖自己已有的 `db/getjobs.db`，否则配置和登录态会全部丢失。

### 4️⃣ 网页端修改配置，并保存 (一般默认即可,需要修改自己的地区和岗位)

- 🤖 AI配置

    - `.env`配制如下：
      ```
      HOOK_URL=https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=your_key_here
      BASE_URL=https://api.openai.com
      API_KEY=sk-xxx
      MODEL=gpt-5-nano
      ```
    - `HOOK_URL`：企业微信机器人推送的链接
    - `BASE_URL`：直连或中转链接地址
    - `API_KEY`：调用的API KEY
    - `MODEL`：需要使用的模型名称

  > 根据测试，boss直聘在每天所有的岗位投递结束后消耗的额度 (gpt-5-nano)大约在0.06美元 (6美分)左右，日常使用成本很低  
  > 💥`BASE_URL` 填任意兼容 OpenAI 接口格式的地址即可（官方接口或你自己的中转服务都可以），本项目不绑定、不推荐任何第三方代理商

    - AI生成的打招呼语示例  
      <img src="src/main/resources/images/AiSayHi.png" alt="AI生成的打招呼语示例">

- boss直聘 ([Boss.java](src/main/java/boss/Boss.java))【喜大普奔，目前Boss打招呼上限已修改为每日150次】

  > 管理页「Boss直聘 → 投递行为」提供「向已沟通 Boss 再次发送消息」开关，默认关闭。
  > 关闭时跳过按钮为「继续沟通」的岗位；开启时进入聊天，从用户编辑的消息列表中随机选一条发送。每行一条，可在页面自由编辑；空行会忽略，全部清空时跳过。
  > 修改后请保存配置，并在下次启动投递时生效；「立即沟通」及其他过滤条件保持原有规则，图片简历仍由独立开关控制。

  > 注意：设置配置文件的sayHi为你的打招呼语，否则会投递失败
  > 投递结束后会自动更新黑名单企业，发送过不合适等消息的HR的公司会加入黑名单，不会在投递该公司
  > 现在找工作是很难，但也别做舔狗，打工人不是牛马！

- 发送图片简历

  > 在resources文件夹下，将自己的pdf简历转换为resume.jpg，同时配置项sendImgResume为ture，即可自动发送图片简历
  > pdf转图片需要wps会员，如果找不到相关工具，可联系群主帮忙转换，5r/次

- 猎聘 ([Liepin.java](src/main/java/liepin/Liepin.java))【默认打招呼无上限，主动发消息有上限，成功率不高，好在量大，较为推荐】

  > 注意：需要在猎聘App最新版设置打招呼语 (默或者自定义皆可)，即可自动发送消息，不会被限制
  > 只可微信扫码，请绑定微信账号
  > 需要使用最新版猎聘手机app设置打招呼文本，只要不主动发消息，可以无限制对猎头打招呼，程序默认为该配置。

- 51job ([Job.java](src/main/java/job51/Job51.java))【投递有上限，且限制搜索到的岗位数量，没什么活人】

  > 51job现在已经烂掉了，不建议使用
  > 现在投递一段时间后会出现投递上限
  > 目前的解决方式是投一页暂停10秒，先这么着吧

- 智联招聘 ([ZhiLian.java](src/main/java/zhilian/ZhiLian.java))【投递上限100左右，烂掉了，不要用】

  > 智联招聘需要指定默认投递简历 (在线简历 or 附件简历)，否则会投递失败
  > 只可微信扫码，请绑定微信账号

- 本项目目前维护的平台为boss，猎聘，由于51、智联、拉钩使用人太少，已停止维护，如有人修复了这三项平台问题，可经沟通后提交pr.

### 5️⃣ 运行代码

- 🏃🏻‍♂️‍➡️ 运行启动类即可[GetJobsApplication.java](src/main/java/com/getjobs/GetJobsApplication.java)

---

### 运行截图

![运行日志.png](doc/imgs/%E8%BF%90%E8%A1%8C%E6%97%A5%E5%BF%97.png)
![环境变量配置.png](doc/imgs/%E7%8E%AF%E5%A2%83%E5%8F%98%E9%87%8F%E9%85%8D%E7%BD%AE.png)
![AI配置.png](doc/imgs/AI%E9%85%8D%E7%BD%AE.png)
![boss配置.png](doc/imgs/boss%E9%85%8D%E7%BD%AE.png)
![boss岗位分析.png](doc/imgs/boss%E5%B2%97%E4%BD%8D%E5%88%86%E6%9E%90.png)
![猎聘配置.png](doc/imgs/%E7%8C%8E%E8%81%98%E9%85%8D%E7%BD%AE.png)
![猎聘岗位分析.png](doc/imgs/%E7%8C%8E%E8%81%98%E5%B2%97%E4%BD%8D%E5%88%86%E6%9E%90.png)
![51job配置.png](doc/imgs/51job%E9%85%8D%E7%BD%AE.png)
![51岗位分析.png](doc/imgs/51%E5%B2%97%E4%BD%8D%E5%88%86%E6%9E%90.png)
![智联配置.png](doc/imgs/%E6%99%BA%E8%81%94%E9%85%8D%E7%BD%AE.png)
![智联岗位分析.png](doc/imgs/%E6%99%BA%E8%81%94%E5%B2%97%E4%BD%8D%E5%88%86%E6%9E%90.png)
---

### 💬 加入 get_jobs 交流群
欢迎交流求职经验、技术问题与项目使用心得。  
- [![get_jobs交流①群](https://img.shields.io/badge/🐧get__jobs交流①群-(2000人群·开放申请)-0FB5EB?labelColor=235389&logoColor=white&style=flat)][qq-link]  

[//]: # (- [![get_jobs交流②群]&#40;https://img.shields.io/badge/🐧get__jobs交流②群-&#40;500人群·开放申请&#41;-0FB5EB?labelColor=235389&logoColor=white&style=flat&#41;][qq-link-2])

## ☕ 赞赏支持

<div align="center">
<table>
<tr>
<td align="center"><img src="src/main/resources/images/aliPay.jpg" alt="支付宝" width="220"><br/>支付宝</td>
<td align="center"><img src="src/main/resources/images/wechatpay.jpg" alt="微信支付" width="220"><br/>微信支付</td>
</tr>
</table>
</div>

> 本项目免费开源，我从未想到过有人会打赏，直到我某天真的收到了来自某人的赞赏支持，深受触动，所以重新开启了打赏码，不论打赏与否，本项目都将感谢您对本项目的支持与使用！

## 🚩 环境部署问题

> 本项目文档已相对完善，如有运行仍有问题，请添加QQ群联系群主或在群内沟通

- 请注意：
    1. 本项目不支持服务器部署，无须尝试，如招聘网站发现访问者为服务器IP，不会返回任何网站数据。
    2. 在开发与部署过程有任何问题都可在群内沟通，但群内的同学没有义务必须要解决您的问题，请保持礼貌提问的态度。

> 注：本项目为免费开源项目，非Saas类出售商品，不会考虑任何兼容的设备以及他人的需求，如多位同学有相同的需求可以提出issue，具有一定需求性会考虑开发，其他的问题有能力就自己修改，否则请联系群主，非诚勿扰。

---

## 📑 更新日志

[更新日志.md](doc/%E6%9B%B4%E6%96%B0%E6%97%A5%E5%BF%97.md)

## 🤝 参与贡献

- 本项目禁止一切未经沟通的pr，会直接拒掉，如有贡献需求，请在issue和discussions中查看自己可以开发的功能和内容，群里与我沟通

> 感谢每一位为本项目提交过代码的朋友 🙏

<a href="https://github.com/loks666/get_jobs/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=loks666/get_jobs" alt="贡献者" />
</a>

---

## 🚀 PR 提交流程（非常重要！）

1. Fork 本项目，提issue或联系群主，讨论你的想法是否有开发的必要
2. 确认通过后，从 `dev` 分支新建你的个人开发分支
3. 开发完成后，提交 Pull Request 到 **loks666/get_jobs 的 `dev` 分支**  
   （❗ **注意：不是 main，是 dev！**）
4. 提交 Commit 时，第一行必须符合格式：`<emoji> <小写英文>.`，即以一个 **Emoji 表情**
   开头（[emoji网站](https://www.emojiall.com/zh-hans/all-emojis)），空格后接 **全小写英文**，并以 **`.`** 结尾。
   例如：`🐛 fix cookie table creation on startup.`
    - PR 标题也需符合同样格式（合并时会作为提交信息）。
    - CI 会自动检查，不符合会无法合并。
    - 本地可运行 `sh .githooks/setup.sh` 启用提交前检查和提交模板。
5. 等待管理员审核，验证无误后，代码将合并到 `main` 分支

> 📑 本项目已启用[贡献者许可协议（CLA）](CLA.md)，提交 PR 时需在模板中勾选同意。
> 你的版权仍归你自己，CLA 只是让维护者能在保持项目非商业免费开放的同时对外授予商业许可。

---

# ✨ 相信自己！

> **"每一个伟大，都有一个平凡的开始"**


---

### 📰 开源协议

[LICENSE](LICENSE)

---

### 🙅🏻‍♂️ 谨防受骗

- 市面上充斥着很多使用本项目招摇撞骗的项目，请擦亮眼睛，谨防上当受骗。
- 目前已收到多人举报，会有别有用心的人，潜伏在群里，通过搜索群内用户的QQ号添加好友，通过后就推广自己的收费项目，已有多人受骗，比如像下面这个项目，如你发现，请积极联系我，并问候下他的亲朋好友，谢谢
- 另外注明，这个所谓一键直达的项目，由于自己推广不力，不断的在本项目群里骚扰用户，想碰瓷本项目，不胜其烦，几乎和狗皮膏药一样，如你碰到了，请帮我淬两口，并吐一口痰，感谢你好心人。
- ![img.png](src/main/resources/img.png)

---

### 🧰 其他开源项目

> 除了求职工具，以下为 **机器学习 · 深度学习 · 强化学习 · 神经网络** 方向的项目，以及一些实用工具，希望可以帮到你，欢迎 Star
> 👇
> 可能你觉得是推广，不否认这样的说法，但也真心希望你能在我这学到点东西

#### 🧠 AI 与算法

| 方向                | 项目                                                                                | 简介                                                                                   |    推荐    |
|:--------------------|:------------------------------------------------------------------------------------|:---------------------------------------------------------------------------------------|:----------:|
| 🕹️强化学习·神经网络 | [**RL-MiniGames**](https://github.com/loks666/RL-MiniGames)                         | 神经网络 + 强化学习小游戏，训练 NeuralBot 自主决策                                     | ⭐⭐⭐⭐⭐ |
| 👻搜索·启发式规划   | [**pacman-engine**](https://github.com/loks666/pacman-engine)                       | 吃豆人 AI 智能体，用搜索与启发式规划让它自动玩游戏                                     | ⭐⭐⭐⭐⭐ |
| 🚦深度学习          | [**yolov5-5.0**](https://github.com/loks666/yolov5-5.0)                             | 基于 YOLOv5 识别交通标志                                                               | ⭐⭐⭐⭐⭐ |
| 📈机器学习·金融     | [**FinancialMachineLearning**](https://github.com/loks666/FinancialMachineLearning) | CAPM + 均值方差优化，用二次规划构建最优投资组合                                        |  ⭐⭐⭐⭐  |
| 🏥大模型·医疗       | [**medicine_llm**](https://github.com/loks666/medicine_llm)                         | 医疗大模型对话测试平台（FastAPI + Vue3），多模型切换、SSE 流式对话、会话管理与消息评价 |  ⭐⭐⭐⭐  |
| 🖼️深度学习          | [**gan_fixed_img**](https://github.com/loks666/gan_fixed_img)                       | GAN 对抗网络修复破损图片（效果未到终极目标，仅供学习）                                 |   ⭐⭐⭐   |
| 🩺机器学习·医疗     | [**disease-prediction**](https://github.com/loks666/disease-prediction)             | 疾病预测分析系统：数据处理、模型训练评估、结果展示                                     |   ⭐⭐⭐   |

#### 🛠️ 应用与工具

| 项目                                                                     | 简介                                          |    推荐    |
|:-------------------------------------------------------------------------|:----------------------------------------------|:----------:|
| 🗄️ [**WeChatVault**](https://github.com/loks666/WeChatVault)             | PC 端微信数据库工具，聊天记录一键导出（Rust） | ⭐⭐⭐⭐⭐ |
| 💬 [**FlyAI**](https://github.com/loks666/FlyAI)                         | 微信群聊统计助手，AI 统计群聊数据并推送（Go） | ⭐⭐⭐⭐⭐ |
| 📥 [**idm_crack**](https://github.com/loks666/idm_crack)                 | IDM 破解文件备份仓库                          | ⭐⭐⭐⭐⭐ |
| 👤 [**loks666**](https://github.com/loks666/loks666)                     | GitHub 个人主页，自动统计数据并更新描述文件   | ⭐⭐⭐⭐⭐ |
| 🤖 [**anyrouter-autolog**](https://github.com/loks666/anyrouter-autolog) | AnyRouter 多账号自动签到（Fork）              |  ⭐⭐⭐⭐  |

---

### ☕️ Github Star历史

<a href="https://star-history.com/#loks666/get_jobs&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=loks666/get_jobs&type=Date&theme=dark" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=loks666/get_jobs&type=Date" />
    <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=loks666/get_jobs&type=Date" />
  </picture>
</a>

<!-- LINK GROUP -->

<!-- [![][fossa-license-shield]][fossa-license-link] -->

[qq-link]: https://qm.qq.com/q/qJwmIrqPU


[qq-shield-badge]: https://img.shields.io/badge/QQ交流群-get_jobs-0FB5EB?labelColor=235389&logo=tencent-qq&logoColor=white&style=flat

[pr-welcome-link]: https://github.com/loks666/get_jobs/pulls

[pr-welcome-shield]: https://img.shields.io/badge/🤯_pr_welcome-%E2%86%92-ffcb47?labelColor=black&style=for-the-badge

[fossa-license-shield]: https://app.fossa.com/api/projects/git/Bgithub.com/Floks666/Fget_jobs.svg?type=shield

[fossa-license-link]: https://app.fossa.com/projects/git/Bgithub.com/Floks666/Fget_jobs?ref=badge_shield
