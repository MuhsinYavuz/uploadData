import { useCallback, useState } from 'react'
import { ArrowLeft, CircleAlert, Clock3, Copy, FileSpreadsheet, ListChecks, UsersRound } from 'lucide-react'
import { exportUrl, getCustomers, getErrors, getJob } from '../api/imports'
import { CustomerTable } from '../components/CustomerTable'
import { Download, Empty, ErrorNotice, PageHeader, Pagination, Progress, Skeleton, Status } from '../components/Ui'
import { useResource } from '../hooks/useResource'
import type { Customer, ImportError, ImportJob, Page } from '../types/imports'
import { count, dateTime, elapsed, fileSize, isActive } from '../utils/format'
import { jobLink } from '../utils/routes'

type JobTab = 'details' | 'customers' | 'errors'
const activeJob = ({ status }: ImportJob) => isActive(status)
const tabs = [
  { key: 'details', label: 'İşlem ayrıntıları', icon: ListChecks },
  { key: 'customers', label: 'Müşteriler', icon: UsersRound },
  { key: 'errors', label: 'Hatalı kayıtlar', icon: CircleAlert },
] as const
const errorLabels: Record<ImportError['errorType'], string> = {
  INVALID_FORMAT: 'Geçersiz biçim', VALIDATION_ERROR: 'Doğrulama hatası', DUPLICATE_CUSTOMER: 'Mükerrer müşteri',
}

function JobReference({ jobId }: { jobId: string }) {
  const [state, setState] = useState<'ready' | 'copied' | 'show'>('ready')

  async function copy() {
    try {
      await navigator.clipboard.writeText(jobId)
      setState('copied')
    } catch {
      setState('show')
    }
  }

  return (
    <div>
      <dt>İşlem referansı</dt>
      <dd>
        <button type="button" className="text-link reference-copy" onClick={() => void copy()}>
          <Copy size={14} aria-hidden="true" /> Referansı kopyala
        </button>
        <span className="reference-result" aria-live="polite">
          {state === 'copied' ? 'Kopyalandı' : state === 'show' ? jobId : ''}
        </span>
      </dd>
    </div>
  )
}

function Details({ job }: { job: ImportJob }) {
  const active = isActive(job.status)
  const metrics = [
    ['Toplam kayıt', job.totalRecords], ['İşlenen', job.processedRecords], ['Başarılı', job.successRecords],
    ['Hatalı', job.errorRecords], ['Mükerrer', job.duplicateRecords],
  ] as const
  return (
    <>
      <section className="panel details-progress">
        <div className="panel-heading">
          <div><h2>İşlem ilerlemesi</h2><p>{count(job.processedRecords)} / {count(job.totalRecords)} kayıt işlendi</p></div>
          <div className="progress-value">{job.progressPercentage === null ? '—' : '%' + count(job.progressPercentage)}</div>
        </div>
        <Progress value={active ? job.progressPercentage : job.progressPercentage ?? 0} label="Aktarım ilerlemesi" />
        <div className="detail-metrics">
          {metrics.map(([label, value]) => <div key={label}><span>{label}</span><strong>{count(value)}</strong></div>)}
        </div>
      </section>
      {job.failureReason && <div className="error-notice" role="alert"><CircleAlert size={20} />
        <div><strong>İşlem başarısız</strong><p>{job.failureReason}</p></div></div>}
      <section className="panel">
        <div className="panel-heading"><div><h2>Dosya bilgileri</h2></div><Clock3 size={18} className="muted" /></div>
        <dl className="details-grid">
          <JobReference key={job.jobId} jobId={job.jobId} />
          <div><dt>Dosya boyutu</dt><dd>{fileSize(job.fileSize)}</dd></div>
          <div><dt>Yüklendi</dt><dd>{dateTime(job.uploadedAt)}</dd></div>
          <div><dt>Başladı</dt><dd>{dateTime(job.startedAt)}</dd></div>
          <div><dt>Tamamlandı</dt><dd>{dateTime(job.completedAt)}</dd></div>
          <div><dt>Geçen süre</dt><dd>{elapsed(job.startedAt, job.completedAt, Date.now())}</dd></div>
        </dl>
      </section>
    </>
  )
}

function ErrorRows({ rows }: { rows: ImportError[] }) {
  return (
    <div className="table-scroll"><table>
      <thead><tr>
        <th scope="col">Satır</th><th scope="col">Müşteri no</th><th scope="col">Hata tipi</th>
        <th scope="col">Hata açıklaması</th><th scope="col">Kayıt zamanı</th>
      </tr></thead>
      <tbody>{rows.map((row) => <tr key={row.rowNumber}>
        <td className="numeric">{count(row.rowNumber)}</td><td>{row.customerId ?? '—'}</td>
        <td><span className={'status ' + (row.errorType === 'DUPLICATE_CUSTOMER' ? 'amber' : 'red')}>
          <span aria-hidden="true" />{errorLabels[row.errorType]}</span></td>
        <td className="wrapped-cell">{row.errorMessage}</td><td>{dateTime(row.createdAt)}</td>
      </tr>)}</tbody>
    </table></div>
  )
}

type RecordsPage = { kind: 'customers'; result: Page<Customer> } | { kind: 'errors'; result: Page<ImportError> }

function Records({ jobId, kind, active }: { jobId: string; kind: 'customers' | 'errors'; active: boolean }) {
  const [page, setPage] = useState(0)
  const load = useCallback(async (signal: AbortSignal): Promise<RecordsPage> =>
    kind === 'customers' ? { kind, result: await getCustomers(jobId, page, signal) }
      : { kind, result: await getErrors(jobId, page, signal) }, [kind, jobId, page])
  const pollWhileActive = useCallback(() => active, [active])
  const { data, error, loading, retry } = useResource(load, pollWhileActive)
  const customers = kind === 'customers'
  return (
    <section className="panel">
      <div className="panel-heading">
        <div><h2>{customers ? 'Müşteriler' : 'Hatalı ve mükerrer kayıtlar'}</h2>
          <p>{customers ? 'Veritabanına kaydedilen müşteriler' : 'Satır numarası ve hata açıklaması'}</p></div>
        <Download url={exportUrl(jobId, kind)} />
      </div>
      {error && <ErrorNotice message={error} retry={retry} />}
      {loading ? <Skeleton /> : data?.result.content.length ? (
        data.kind === 'customers' ? <CustomerTable rows={data.result.content} /> : <ErrorRows rows={data.result.content} />
      ) : !error && <Empty title={customers ? 'Müşteri kaydı bulunamadı' : 'Hata kaydı bulunamadı'}
        description={active ? 'İşlem sürerken yeni kayıtlar otomatik görünür.' : undefined} />}
      {data && <Pagination page={data.result.page} pages={data.result.totalPages}
        total={data.result.totalElements} change={setPage} />}
    </section>
  )
}

export function JobWorkspace({ jobId, tab }: { jobId: string; tab: JobTab }) {
  const load = useCallback((signal: AbortSignal) => getJob(jobId, signal), [jobId])
  const { data: job, loading, error, retry } = useResource(load, activeJob)
  return (
    <>
      <a className="text-link back-link" href="#/imports"><ArrowLeft size={16} /> Aktarım geçmişi</a>
      <PageHeader title={job?.fileName ?? 'Aktarım Ayrıntıları'}
        description={job ? 'Yüklenme tarihi ' + dateTime(job.uploadedAt) : undefined}
        actions={job && <Status status={job.status} />} />
      {error && <ErrorNotice message={error} retry={retry} />}
      {loading && <Skeleton className="panel" />}
      {job && <>
        <nav className="tabs" aria-label="Aktarım bölümleri">
          {tabs.map(({ key, label, icon: Icon }) => (
            <a aria-current={key === tab ? 'page' : undefined} key={key} href={jobLink(jobId, key)}>
              <Icon size={16} aria-hidden="true" />{label}
            </a>
          ))}
        </nav>
        {tab === 'details' ? <Details job={job} />
          : <Records key={jobId + ':' + tab} jobId={jobId} kind={tab} active={activeJob(job)} />}
      </>}
    </>
  )
}

export function MissingPage() {
  return <section className="panel"><Empty title="Sayfa bulunamadı" action={<a className="button outline" href="#/">
    <FileSpreadsheet size={16} /> Genel bakışa dön</a>} /></section>
}
