'use client'

import { useEffect, useRef, useState } from 'react'
import Image from 'next/image'
import { Button } from '@/components/ui/button'
import SidePanel from '@/components/ui/side-panel'
import { API_BASE } from '@/lib/api'
import { workspaceRequest } from '@/lib/workspace'
import ResumeTemplatePicker from './ResumeTemplatePicker'
import { DEFAULT_LAYOUT, templatePreviewImage, type ResumeLayout, type ResumeTemplate } from './resume-layout'
import sampleLines from './resume-template-sample.json'
import styles from './resume-templates.module.css'

const sample = sampleLines.join('\n')

export type TemplatePreviewSource = {
  title: string
  content: string
  layout: ResumeLayout
  layoutDocumentId?: string
}

type RenderedPages = { images: string[]; totalPages: number; truncated: boolean }
export type TemplateTrial = RenderedPages & Omit<TemplatePreviewSource, 'layoutDocumentId'>

async function generateTrial(template: ResumeTemplate, source: TemplatePreviewSource, signal: AbortSignal): Promise<TemplateTrial> {
  const { title, content, layout, layoutDocumentId } = source
  const currentLayout = layoutDocumentId
    ? await workspaceRequest<ResumeLayout>(`/api/resumes/documents/${encodeURIComponent(layoutDocumentId)}/layout`, { signal })
    : layout
  const input = { title, content, layout: { ...currentLayout, template: template.id } }
  const endpoint = `${API_BASE}/api/resumes/preview`
  const options: RequestInit = {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input), signal, cache: 'no-store',
  }
  let response = await fetch(endpoint, options)
  for (let retry = 0; response.status === 429 && retry < 20; retry++) {
    await response.body?.cancel()
    await new Promise(resolve => setTimeout(resolve, 1500))
    response = await fetch(endpoint, options)
  }
  if (!response.ok) {
    const detail = await response.json().catch(() => null)
    throw new Error(detail?.message || '预览失败，请重试。')
  }
  const result: RenderedPages = await response.json()
  if (!result.images.length) throw new Error('没有可显示的预览，请重试。')
  return { ...input, ...result }
}

function TemplateDialog({ template, source, onApply, disabled, onClose }: {
  template: ResumeTemplate
  source?: TemplatePreviewSource
  onApply?: (template: ResumeTemplate, trial?: TemplateTrial) => Promise<void>
  disabled: boolean
  onClose: () => void
}) {
  const [trial, setTrial] = useState<TemplateTrial | null>(null)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [applying, setApplying] = useState(false)
  const [applyError, setApplyError] = useState('')
  const sampleImage = source ? null : templatePreviewImage(template.id)
  const title = source?.title ?? template.name
  const content = source?.content ?? sample
  const layout = source?.layout ?? DEFAULT_LAYOUT
  const layoutDocumentId = source?.layoutDocumentId

  useEffect(() => {
    if (sampleImage) return
    const controller = new AbortController()
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(60_000)])
    void generateTrial(template, { title, content, layout, layoutDocumentId }, signal).then(result => {
      if (!controller.signal.aborted) setTrial(result)
    }).catch(reason => {
      if (controller.signal.aborted) return
      setError(reason instanceof Error && reason.name !== 'TimeoutError' ? reason.message : '预览加载超时，请重试。')
    })
    return () => controller.abort()
  }, [attempt, content, layout, layoutDocumentId, sampleImage, template, title])

  const currentTrial = trial?.title === title && trial.content === content ? trial : undefined
  async function applyTemplate() {
    if (!onApply || disabled || applying || (source && !currentTrial)) return
    setApplying(true); setApplyError('')
    try { await onApply(template, source ? currentTrial : undefined) }
    catch (error) { setApplyError(error instanceof Error ? error.message : '模板应用失败，请重试。') }
    finally { setApplying(false) }
  }

  const previewLabel = source ? '当前简历' : '样例'
  const images = sampleImage ? [sampleImage] : currentTrial?.images
  return <SidePanel open title={`${template.name} · ${previewLabel}预览`} onClose={() => { if (!applying) onClose() }} wide
    footer={onApply ? <>
      {applyError && <p className="web-notice" role="alert">{applyError}</p>}
      <Button type="button" disabled={disabled || applying || (Boolean(source) && !currentTrial)} onClick={() => void applyTemplate()}>{applying ? '正在应用…' : '应用到当前简历'}</Button>
    </> : undefined}>
    {template.id === 'editorial-e01' && <details>
      <summary>自定义能力矩阵和作品集</summary>
      <p>在姓名之后、第一节之前，按需各写一行。用竖线分组，用顿号分隔每组能力。请换成自己的内容。</p>
      <p>能力矩阵：资料整理、内容校对 | 信息设计、排版</p>
      <p>作品集：https://example.org/portfolio/</p>
    </details>}
    {error ? <div className="web-notice" role="alert">{error} <Button variant="outline" size="sm" onClick={() => { setError(''); setAttempt(value => value + 1) }}>重试预览</Button></div>
      : !images ? <p className="web-progress" role="status">{source ? '正在用当前简历试排…' : '正在生成模板样例…'}</p>
        : <>
          {currentTrial?.truncated && <p className="web-notice">共 {currentTrial.totalPages} 页，预览前 {images.length} 页。</p>}
          {images.map((src, index) => <Image key={index} className={styles.previewPage} src={src} width={992} height={1403} unoptimized alt={`${template.name}${previewLabel}第 ${index + 1} 页`} />)}
        </>}
  </SidePanel>
}

function TemplateComparison({ templates, source, onClose, onApply }: {
  templates: ResumeTemplate[]
  source: TemplatePreviewSource
  onClose: () => void
  onApply: (template: ResumeTemplate, trial: TemplateTrial) => Promise<void>
}) {
  const [results, setResults] = useState<(TemplateTrial | string)[]>([])
  const [page, setPage] = useState(0)
  const [zoom, setZoom] = useState('')
  const [applying, setApplying] = useState(false)
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    // The server serializes exports. Resolve the document layout once for the entire set.
    async function render() {
      const signal = controller.signal
      const layout = source.layoutDocumentId
        ? await workspaceRequest<ResumeLayout>('/api/resumes/documents/' + encodeURIComponent(source.layoutDocumentId) + '/layout', { signal })
        : source.layout
      for (const template of templates) {
        if (signal.aborted) return
        const trial = await generateTrial(template, { title: source.title, content: source.content, layout },
          AbortSignal.any([signal, AbortSignal.timeout(60000)]))
          .catch(reason => reason instanceof Error ? reason.message : '生成失败')
        if (!signal.aborted) setResults(previous => [...previous, trial])
      }
    }
    const start = window.setTimeout(() => {
      void render().catch(() => { if (!controller.signal.aborted) setError('读取当前排版失败，请关闭后重试。') })
    }, 0)
    return () => { window.clearTimeout(start); controller.abort() }
  }, [templates, source])
  async function apply(template: ResumeTemplate, trial: TemplateTrial) {
    setApplying(true)
    setError('')
    try { await onApply(template, trial); onClose() }
    catch (reason) { setError(reason instanceof Error ? reason.message : '应用失败'); setApplying(false) }
  }
  const pages = Math.max(1, ...results.map(r => typeof r === 'string' ? 0 : r.images.length))
  return <SidePanel open wide title="当前简历 · 同页对比" onClose={() => { if (!applying) onClose() }}>
    <div className={styles.compareBar}>
      {Array.from({ length: pages }, (_, i) => <button key={i} type="button" aria-pressed={page === i} onClick={() => setPage(i)}>第 {i + 1} 页</button>)}
      {zoom && <button type="button" onClick={() => setZoom('')}>返回全部</button>}
      <span role="status">已处理 {results.length} / {templates.length}</span>
    </div>
    {error && <p role="alert">{error}</p>}
    <div className={styles.comparison}>
      {templates.map((t, i) => {
        if (zoom && zoom !== t.id) return null
        const trial = results[i]
        return <section key={t.id}>
          <h3>{t.name}</h3>
          {typeof trial === 'string' ? <p role="alert">{trial}</p> : !trial ? <p>{error ? '未生成' : '等待试排…'}</p> : <>
            <p>共 {trial.totalPages} 页{trial.truncated && '，预览前 ' + trial.images.length + ' 页'}</p>
            {trial.images[page] ? <button type="button" onClick={() => setZoom(zoom ? '' : t.id)} aria-label={(zoom ? '缩小 ' : '放大 ') + t.name}>
              <Image className={styles.previewPage} src={trial.images[page]} alt={t.name + ' 第 ' + (page + 1) + ' 页'} width={992} height={1403} unoptimized />
            </button> : <p>本版没有此页预览</p>}
            <Button type="button" size="sm" disabled={applying} onClick={() => void apply(t,trial)}>应用此版</Button>
          </>}
        </section>
      })}
    </div>
  </SidePanel>
}

export default function ResumeTemplateLibrary({ source, onApply, disabled = false }: {
  source?: TemplatePreviewSource
  onApply?: (template: ResumeTemplate, trial?: TemplateTrial) => Promise<void>
  disabled?: boolean
} = {}) {
  const [generating, setGenerating] = useState('')
  const [failure, setFailure] = useState('')
  const pending = useRef<AbortController | null>(null)
  useEffect(() => () => pending.current?.abort(), [source?.title, source?.content, source?.layoutDocumentId])
  async function generate(template: ResumeTemplate) {
    if (pending.current || !source || !onApply || disabled) return
    const controller = new AbortController()
    pending.current = controller
    setGenerating(template.id)
    setFailure('')
    try {
      const trial = await generateTrial(template, source, AbortSignal.any([controller.signal, AbortSignal.timeout(60000)]))
      if (!controller.signal.aborted) await onApply(template, trial)
    } catch (error) {
      if (!controller.signal.aborted) setFailure(error instanceof Error ? error.message : '生成失败，请重试')
    } finally {
      pending.current = null
      setGenerating('')
    }
  }
  const [comparison, setComparison] = useState<{ templates: ResumeTemplate[]; source: TemplatePreviewSource } | null>(null)
  const [selection, setSelection] = useState<{ template: ResumeTemplate; source?: TemplatePreviewSource } | null>(null)
  return <section className={styles.catalog} aria-labelledby="resume-template-library">
    <header className={styles.catalogHeader}>
      <h1 id="resume-template-library">简历模板库</h1>
      {source && <p>缩略图展示模板样式。点击图片试排，或一键生成并应用到当前简历。</p>}
    </header>
    {failure && <p role="alert">{failure}</p>}
    {comparison && source && onApply && source.title === comparison.source.title &&
      source.content === comparison.source.content && source.layoutDocumentId === comparison.source.layoutDocumentId &&
      <TemplateComparison {...comparison} onApply={onApply} onClose={() => setComparison(null)} />}
    <ResumeTemplatePicker active compare={source && onApply && !disabled ? templates => setComparison({ templates, source }) : undefined} generating={generating} generate={source && onApply && !disabled ? generate : undefined} onPreview={template => setSelection({ template, source })} />
    {selection && <TemplateDialog key={selection.template.id} {...selection} onApply={onApply} disabled={disabled} onClose={() => setSelection(null)} />}
  </section>
}
