# Get Jobs desktop

本次设计依据用户明确指定的 Apple 极简方向，适配 Windows，保留系统窗口控件。

## References

- https://developer.apple.com/design/human-interface-guidelines/color
- https://developer.apple.com/design/human-interface-guidelines/typography
- https://developer.apple.com/design/human-interface-guidelines/layout

2026-10-19 查阅官方 Markdown 正文。Apple 强调颜色语义一致、足够对比度、清晰的文字层级及适应窗口尺寸。黑白灰是本项目的用户要求。

## Color

画布 #f5f5f7，表面 #ffffff，正文 #1d1d1f，次要文字 #636366，边界 #d2d2d7。
主操作用近黑填充和白字；深色模式对应反转。红色仅用于错误和危险操作，图表使用灰阶。

## Typography

系统字体：-apple-system, BlinkMacSystemFont, Segoe UI, Microsoft YaHei UI, sans-serif。
正文 14px，辅助说明 12–13px，分组标题 16px，页面标题 26px。使用常规、中等和半粗字重。

## Layout and components

224px 中性侧栏，内容最大宽度 1120px。小窗口将导航改为顶部区域。
8px 基准间距；面板圆角 12px，控件圆角 8px。细边框、平面背景，无装饰渐变或发光。
主操作、次操作、选中、禁用、焦点、错误均有可识别状态。
交互反馈 150ms，减少动态效果时取消非必要过渡。
