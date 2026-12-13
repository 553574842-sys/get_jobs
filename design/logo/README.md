# 机会之门

采用已选定的 `design/logo-concepts/nonletter-v2/opportunity.png`，保留门框和开启门扇两部分轮廓，以平滑路径整理为单色 SVG。应用图标使用深灰圆角方形底和白色图形。

- 唯一几何源：`front/public/logo.svg`，透明背景，可缩放。
- 应用图标：本目录 `app-icon.svg`、`app-icon.png`（512 px）和 `app-icon.ico`（16、24、32、48、64、128、256 px）。
- 构建脚本：`desktop/create-icon.mjs`，统一生成前端 favicon、窗口图标和 Windows 图标；`desktop/build.mjs` 将 ICO 嵌入 exe 的图标资源。
- 侧栏和启动页复用同一 SVG，通过当前主题的前景色显示。

本次按 pixel2motion 的静态矢量化流程进行轮廓比对。两个平滑路径的遮罩 IoU 为 0.996337；原图独有像素 547，矢量独有像素 276，差异主要位于圆角和抗锯齿边缘。已检查轮廓叠图与放大图，形状、留白和门扇位置一致，边缘平滑。原图的轻微底纹整理为纯色。

检查证据在 `outputs/`：`overlay_progress_strip.png` 为原图、青色叠图、矢量渲染；`smoothness.png` 为放大图；`fit_metrics.json` 为指标。运行 `node design/logo/fit.cjs` 可复现。

生成静态应用图标预览：`node --input-type=module -e "import {createIcons} from './desktop/create-icon.mjs'; await createIcons('design/logo');"`。
