import { useState } from 'react'
import { Activity, AlertCircle, ArrowRight, CheckCircle2, Layers3, Plus, Rows3 } from 'lucide-react'
import { getAllJobs } from '../api/imports'
import { JobTable } from '../components/JobTable'
import { Empty, ErrorNotice, PageHeader, Skeleton } from '../components/Ui'
import { useResource } from '../hooks/useResource'
import type { ImportJob } from '../types/imports'
import { count, isActive, localDateKey } from '../utils/format'

const hasActiveJobs = (jobs: ImportJob[]) => jobs.some(({ status }) => isActive(status))
const dayLabel = new Intl.DateTimeFormat('tr-TR', { day: 'numeric', month: 'short' })
const compact = new Intl.NumberFormat('tr-TR', { notation: 'compact', maximumFractionDigits: 1 })

function chartDays(jobs: ImportJob[], period: number) {
  const byDate = new Map<string, number>()
  for (const job of jobs) {
    const key = localDateKey(new Date(job.uploadedAt))
    byDate.set(key, (byDate.get(key) ?? 0) + job.processedRecords)
  }

  return Array.from({ length: period }, (_, index) => {
    const day = new Date()
    day.setDate(day.getDate() - (period - 1 - index))
    const key = localDateKey(day)
    return { key, label: dayLabel.format(day), value: byDate.get(key) ?? 0 }
  })
}

function ActivityChart({ jobs }: { jobs: ImportJob[] }) {
  const [period, setPeriod] = useState(7)
  const days = chartDays(jobs, period)
  const peak = Math.max(4, ...days.map(({ value }) => value))
  const step = Math.ceil(peak / 4)
  const limit = step * 4

  return (
    <section className="panel chart-card">
      <div className="panel-heading">
        <div><h2>Aktarım hacmi</h2><p>Yükleme gününe göre işlenen kayıtlar</p></div>
        <label className="sr-only" htmlFor="activity-period">Gösterilen dönem</label>
        <select className="period-select" id="activity-period" value={period} onChange={(event) => setPeriod(Number(event.target.value))}>
          <option value={7}>Son 7 gün</option><option value={14}>Son 14 gün</option>
        </select>
      </div>
      <div className="bar-chart" role="img" aria-label={days.map(({ label, value }) => label + ': ' + count(value)).join(', ')}>
        <div className="chart-ticks" aria-hidden="true">{[4, 3, 2, 1, 0].map((tick) => <span key={tick}>{compact.format(tick * step)}</span>)}</div>
        <div className="bar-area" aria-hidden="true">
          <div className="gridlines">{[4, 3, 2, 1, 0].map((tick) => <span key={tick} />)}</div>
          <div className="bars">{days.map(({ key, label, value }, index) => (
            <div className="bar-column" key={key} title={label + ' · ' + count(value) + ' kayıt'}>
              <span className={'bar ' + (value ? '' : 'zero')} style={{ height: value / limit * 100 + '%' }} />
              <small>{period === 7 || index % 2 === 1 ? label : ''}</small>
            </div>
          ))}</div>
        </div>
      </div>
    </section>
  )
}

function Distribution({ success, errors, duplicates }: { success: number; errors: number; duplicates: number }) {
  const total = success + errors + duplicates
  const successEnd = total ? success / total * 360 : 0
  const errorsEnd = total ? (success + errors) / total * 360 : 0
  const gradient = total ? 'conic-gradient(var(--success) ' + successEnd + 'deg, var(--error) 0 ' + errorsEnd + 'deg, var(--warning) 0)' : undefined
  return (
    <section className="panel chart-card distribution">
      <div className="panel-heading"><div><h2>Kayıt dağılımı</h2><p>Tüm aktarımların sonuçları</p></div></div>
      <div className="donut-body">
        <div className="donut" style={{ background: gradient }} role="img"
          aria-label={count(success) + ' başarılı, ' + count(errors) + ' hatalı, ' + count(duplicates) + ' mükerrer'}>
          <div><strong>{compact.format(total)}</strong><span>Toplam kayıt</span></div>
        </div>
        <ul className="legend">
          <li><i className="legend-success" /><span>Başarılı</span><b>{count(success)}</b></li>
          <li><i className="legend-error" /><span>Hatalı</span><b>{count(errors)}</b></li>
          <li><i className="legend-warning" /><span>Mükerrer</span><b>{count(duplicates)}</b></li>
        </ul>
      </div>
    </section>
  )
}

export function Dashboard() {
  const { data: jobs, error, loading, retry } = useResource(getAllJobs, hasActiveJobs)
  const totals = jobs?.reduce((sum, job) => ({
    success: sum.success + job.successRecords,
    errors: sum.errors + job.errorRecords,
    duplicates: sum.duplicates + job.duplicateRecords,
    processed: sum.processed + job.processedRecords,
    active: sum.active + Number(isActive(job.status)),
  }), { success: 0, errors: 0, duplicates: 0, processed: 0, active: 0 })
  const metrics = [
    { title: 'Toplam işlem', value: jobs?.length, icon: Layers3, color: 'purple', note: totals?.active ? count(totals.active) + ' aktif işlem' : 'Yüklenen CSV dosyaları' },
    { title: 'İşlenen kayıt', value: totals?.processed, icon: Rows3, color: 'blue', note: 'Tüm aktarımlar' },
    { title: 'Başarılı kayıt', value: totals?.success, icon: CheckCircle2, color: 'green', note: 'Kaydedilen müşteriler' },
    { title: 'Hatalı kayıt', value: totals?.errors, icon: AlertCircle, color: 'red', note: count(totals?.duplicates ?? 0) + ' mükerrer ayrı sayılır' },
  ]

  return (
    <>
      <PageHeader title="Genel Bakış" description="Aktarımları takip edin, kayıt sonuçlarını ve hataları inceleyin."
        actions={<a className="button primary" href="#/new"><Plus size={18} /> Yeni aktarım</a>} />
      {error && <ErrorNotice message={error} retry={retry} />}
      <div className="metrics">
        {metrics.map(({ title, value, icon: Icon, color, note }) => (
          <article className="panel metric" key={title}>
            <span className={'metric-icon ' + color}><Icon size={19} aria-hidden="true" /></span>
            <span className="metric-title">{title}</span>
            {loading ? <span className="skeleton metric-skeleton" /> : <strong>{count(value ?? null)}</strong>}
            <small>{value === undefined ? '—' : note}</small>
          </article>
        ))}
      </div>
      <div className="charts">
        {loading ? <><Skeleton className="panel chart-skeleton" /><Skeleton className="panel chart-skeleton" /></> : jobs && totals ? (
          <><ActivityChart jobs={jobs} /><Distribution success={totals.success} errors={totals.errors} duplicates={totals.duplicates} /></>
        ) : null}
      </div>
      <section className="panel">
        <div className="panel-heading">
          <div><h2>Son aktarımlar</h2><p>En son yüklenen dosyalar</p></div>
          <a className="text-link" href="#/imports">Tümünü gör <ArrowRight size={16} /></a>
        </div>
        {loading ? <Skeleton /> : jobs?.length ? <JobTable jobs={jobs.slice(0, 5)} /> : !error ? (
          <Empty title="Henüz aktarım yok" description="İlk CSV dosyanızı yükleyerek başlayın."
            action={<a className="button outline" href="#/new"><Activity size={16} /> Aktarım başlat</a>} />
        ) : null}
      </section>
    </>
  )
}
