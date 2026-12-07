import { useEffect, type ReactNode } from 'react'
import { AlertCircle, ArrowDown, Check, ChevronLeft, ChevronRight, FileText, RefreshCw, X } from 'lucide-react'
import type { JobStatus } from '../types/imports'
import { count, statuses } from '../utils/format'

export type ToastMessage = { id: number; text: string; tone: 'success' | 'error' }

function Toast({ toast, dismiss }: { toast: ToastMessage; dismiss: (id: number) => void }) {
  const { id, tone, text } = toast
  useEffect(() => {
    const timer = window.setTimeout(() => dismiss(id), 5500)
    return () => window.clearTimeout(timer)
  }, [id, dismiss])
  const Icon = tone === 'success' ? Check : AlertCircle
  return (
    <div className={'toast ' + tone}>
      <Icon size={18} aria-hidden="true" /><span>{text}</span>
      <button type="button" className="icon-button small" aria-label="Bildirimi kapat" onClick={() => dismiss(id)}>
        <X size={16} />
      </button>
    </div>
  )
}

export function Toasts({ items, dismiss }: { items: ToastMessage[]; dismiss: (id: number) => void }) {
  return (
    <div className="toasts" role="status" aria-live="polite">
      {items.map((toast) => <Toast key={toast.id} toast={toast} dismiss={dismiss} />)}
    </div>
  )
}

export function Status({ status }: { status: JobStatus }) {
  const { color, label } = statuses[status]
  return <span className={'status ' + color}><span aria-hidden="true" />{label}</span>
}

export function PageHeader({ title, description, actions }: { title: string; description?: string; actions?: ReactNode }) {
  return (
    <div className="page-heading">
      <div><h1>{title}</h1>{description && <p>{description}</p>}</div>
      {actions && <div className="page-actions">{actions}</div>}
    </div>
  )
}

export function Empty({ title, description, action }: { title: string; description?: string; action?: ReactNode }) {
  return (
    <div className="empty">
      <span className="empty-icon"><FileText size={22} aria-hidden="true" /></span>
      <strong>{title}</strong>{description && <p>{description}</p>}{action}
    </div>
  )
}

export function ErrorNotice({ message, retry }: { message: string; retry: () => void }) {
  return (
    <div className="error-notice" role="alert">
      <AlertCircle size={21} aria-hidden="true" />
      <div><strong>Veriler alınamadı</strong><p>{message}</p></div>
      <button className="button outline" onClick={retry}><RefreshCw size={15} /> Tekrar dene</button>
    </div>
  )
}

export function Skeleton({ count: rows = 4, className = '' }: { count?: number; className?: string }) {
  return (
    <div className={'skeleton-group ' + className} role="status" aria-label="Yükleniyor">
      {Array.from({ length: rows }, (_, index) => <div className="skeleton" key={index} />)}
    </div>
  )
}

export function Progress({ value, label, animate = true }: { value: number | null; label: string; animate?: boolean }) {
  const progress = value === null ? undefined : Math.max(0, Math.min(100, value))
  return (
    <div className={'progress ' + (progress === undefined ? animate ? 'indeterminate' : 'waiting' : '')}
      role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={progress}>
      <span style={progress === undefined ? undefined : { width: progress + '%' }} />
    </div>
  )
}

export function Pagination({ page, pages, total, change }: {
  page: number; pages: number; total: number; change: (page: number) => void
}) {
  if (!total) return null
  return (
    <nav className="pagination" aria-label="Sayfalama">
      <span>{count(total)} kayıt</span>
      <div>
        <button className="icon-button" onClick={() => change(page - 1)} disabled={page === 0} aria-label="Önceki sayfa">
          <ChevronLeft size={16} />
        </button>
        <span>{count(page + 1)} / {count(pages)}</span>
        <button className="icon-button" onClick={() => change(page + 1)} disabled={page + 1 >= pages} aria-label="Sonraki sayfa">
          <ChevronRight size={16} />
        </button>
      </div>
    </nav>
  )
}

export function Download({ url }: { url: string }) {
  return <a className="button outline" href={url} download><ArrowDown size={17} /> CSV indir</a>
}
