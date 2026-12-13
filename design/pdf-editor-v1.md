# PDF 自由编辑工作台

2026-11-21。第一版围绕用户确认的「自由改原稿」交付。「自动整理排版」留作后续由用户明确触发的操作。

## 使用入口

- 简历工作台 → 自由编辑 PDF，打开已有原稿。
- 排版与交付 → 自由微调 PDF，带入当前模板生成的简历。

## 已实现

原有文字、矢量线条、图片和组合对象可选择、移动、缩放，并通过毫米坐标精确定位。支持框选、Shift 多选、方向键微调、多对象对齐和等距分布。文字支持内容、字体、字号和颜色修改；原字体无法编码新文字时提供本机中文字体。对字形映射可靠的原稿文字，可按原坐标拆分为单字对象。

支持添加文字与线条、删除、撤销和重做、页面切换、画布缩放、对象列表、浅色与深色界面，以及 PDF 导出。历史记录最多 20 步，累计快照超过 80 MB 时淘汰早期记录。

原稿单独保留。未编辑的直接导出保留原始字节；操作失败时恢复操作前的 PDF 快照。桌面暂存保存在数据目录的 `resume-pdf-editor/draft.json`，包含原稿和编辑版，可跨 UI 端口、跨应用重启恢复。普通浏览器部署回退到 IndexedDB。

## 技术与授权

使用 `@embedpdf/pdfium@2.15.1` 的本机 WebAssembly 引擎，对真实页面对象执行修改。画布用于显示和交互，导出写回 PDF 对象。前端依赖锁定在 `front/pnpm-lock.yaml`。

Stirling-PDF 的对象编辑模块作为调研参考，未复制其应用或专有引擎。PDFium 包的 MIT 与第三方授权、内置字体的 OFL 授权随 `front/public/pdf-editor` 打包。中文字体从 Google Fonts 的 Noto Sans SC 生成固定 400 字重子集，字符范围和重建方法见 `front/scripts/prepare-pdf-font.py`。

参考来源：

- https://github.com/Stirling-Tools/Stirling-PDF/pull/8325
- https://github.com/embedpdf/embed-pdf-viewer
- https://github.com/dromara/yft-design
- https://github.com/google/fonts/tree/main/ofl/notosanssc

桌面 UI 使用 `pnpm --dir front build:desktop` 构建，接口采用同源代理。构建脚本会先准备本机引擎与授权文件。`desktop/build.mjs` 已采用该入口。

## 当前边界

- 扫描图中的文字需要先做 OCR；转曲文字保留为矢量对象。
- 嵌套组合当前支持整体移动和缩放。
- 无法可靠读回字形的字体会拒绝拆分或修改，并恢复操作前内容。
- 支持 25 MB 以内、1–30 页的未签名、允许编辑的 PDF。
- 文字按原稿对象逐行编辑，新增行可通过添加文字放置。

## 验证

`src/test/scripts/pdf-editor-smoke.cjs` 验证双页中文原稿、图片与线条，覆盖未编辑导出的字节一致性、拖动与撤销重做、逐字拆分、中文替换、导出重开、暂存恢复和错误文件保护。合成样本的拆分视觉比较以单像素色差超过 30 为变化判定，变化比例为 0%。

`src/test/scripts/pdf-editor-compat.cjs` 验证已有 LaTeX 简历、90° 旋转及裁切 PDF、扫描图 PDF，以及生成简历的带入。独立 PyMuPDF 验证移动保留全部文字、新中文为原生 PDF 文本，未编辑第二页的渲染像素一致。

`src/test/scripts/pdf-editor-desktop-smoke.cjs` 使用桌面快捷方式实际指向的安装目录，配合独立数据目录验证真实后端、简历生成带入、编辑、导出及重启恢复。测试不使用正式投递数据。

Windows 安装目录：`D:/get_jobs/desktop/release/GetJobs-workbench-local`。
更新前备份：`D:/get_jobs/desktop/release/GetJobs-before-pdf-editor-20261121-021824`。
