import type { JobStatus } from '../types/imports'

const numberFormat = new Intl.NumberFormat('tr-TR')
const dateFormat = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'medium', timeStyle: 'short' })

export const count = (value: number | null) => value === null ? '—' : numberFormat.format(value)
export const dateTime = (value: string | null) => value ? dateFormat.format(new Date(value)) : '—'
export const isActive = (status: JobStatus) => status === 'PENDING' || status === 'PROCESSING'

export const statuses: Record<JobStatus, { label: string; color: string }> = {
  PENDING: { label: 'Beklemede', color: 'neutral' },
  PROCESSING: { label: 'İşleniyor', color: 'blue' },
  COMPLETED: { label: 'Tamamlandı', color: 'green' },
  PARTIALLY_COMPLETED: { label: 'Kısmen tamamlandı', color: 'amber' },
  FAILED: { label: 'Başarısız', color: 'red' },
}

export function fileSize(bytes: number) {
  if (bytes < 1024) return count(bytes) + ' B'
  if (bytes < 1024 ** 2) return count(Math.round(bytes / 1024)) + ' KB'
  return count(Math.round(bytes / 1024 ** 2 * 10) / 10) + ' MB'
}

export function elapsed(start: string | null, end: string | null, now: number) {
  if (!start) return '—'
  const seconds = Math.max(0, Math.floor(((end ? Date.parse(end) : now) - Date.parse(start)) / 1000))
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor(seconds % 3600 / 60)
  return (hours ? hours + ' sa ' : '') + (minutes ? minutes + ' dk ' : '') + seconds % 60 + ' sn'
}

export function localDateKey(value: Date) {
  return [value.getFullYear(), value.getMonth() + 1, value.getDate()]
    .map((part) => String(part).padStart(2, '0')).join('-')
}
