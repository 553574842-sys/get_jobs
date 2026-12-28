'use client'

import type { ResumeLayout } from './resume-layout'

const options = [
  ['字体', 'sans:黑体', 'serif:宋体'],
  ['页边距', '10:10 mm', '14:14 mm', '18:18 mm'],
  ['结构', 'flow:通栏', 'left:左侧栏', 'right:右侧栏', 'index:悬挂标题', 'axis:时间轴', 'mix:局部分栏', 'duo:并列双栏', 'form:表格'],
  ['页眉', 'plain:简洁', 'center:居中', 'band:色带', 'split:左右分区'],
  ['章节', 'line:横线', 'tab:标签', 'tint:浅色底', 'bare:纯文字', 'num:编号'],
]

export default function AtlasControls({ layout, disabled, onChange }: {
  layout: ResumeLayout; disabled: boolean; onChange: (layout: ResumeLayout) => void
}) {
  if (!layout.template.startsWith('atlas-')) return null
  const [base, ...params] = layout.template.split('~')
  const values = Array.from({ length: 6 }, (_, i) => params[i] ?? 'auto')
  function change(i: number, value: string) {
    const next = values.map((v, j) => j === i ? value : v)
    onChange({ ...layout, template: next.every(v => v === 'auto') ? base : [base, ...next].join('~') })
  }
  return <fieldset disabled={disabled} style={{ marginBottom: 18 }}>
    <legend>图鉴 {base.slice(6)} · 版式参数</legend>
    <div style={{ display: 'flex', flexWrap: 'wrap', gap: 12, alignItems: 'end' }}>
      <label className="web-field">主题色<select value={values[0]} onChange={e => change(0, e.target.value)}>
        <option value="auto">模板原色</option>
        {Object.entries({ '18344e':'深蓝', '166359':'松绿', '913c29':'朱砂', '252525':'炭黑', '5a488d':'紫罗兰', '945614':'赭黄' }).map(([k,v]) => <option key={k} value={k}>{v}</option>)}
      </select></label>
      {options.map(([label, ...items], i) => <label key={label} className="web-field">{label}
        <select value={values[i+1]} onChange={e => change(i+1, e.target.value)}>
          <option value="auto">跟随模板</option>
          {items.map(item => { const [key, text] = item.split(':'); return <option key={key} value={key}>{text}</option> })}
        </select>
      </label>)}
      <button type="button" className="flow-link" onClick={() => onChange({ ...layout, template: base })}>恢复模板参数</button>
    </div>
  </fieldset>
}
