import { useCallback, useRef, useState } from 'react'
import { ArrowRight, ArrowUpRight, CloudUpload, FileSpreadsheet, RotateCcw, Upload, X } from 'lucide-react'
import { getJob } from '../api/imports'
import { PageHeader, Progress, Status } from '../components/Ui'
import { useResource } from '../hooks/useResource'
import type { useUploadQueue } from '../hooks/useUploadQueue'
import type { ImportJob, JobStatus } from '../types/imports'
import { customerHeaders } from '../utils/csvUpload'
import { count, fileSize, isActive } from '../utils/format'
import { jobLink } from '../utils/routes'

const labels = {
  invalid: 'Dosya biçimi geçersiz',
  ready: 'Yüklemeye hazır', queued: 'Sırada', uploading: 'Yükleniyor',
  done: '', failed: 'Yüklenemedi',
}

const pollActiveJob = ({ status }: ImportJob) => isActive(status)

function UploadedJobStatus({ jobId, initialStatus }: { jobId: string; initialStatus: JobStatus }) {
  const load = useCallback((signal: AbortSignal) => getJob(jobId, signal), [jobId])
  const { data: job, error, loading, retry } = useResource(load, pollActiveJob)
  const status = job?.status ?? initialStatus
  const completed = status === 'COMPLETED' || status === 'PARTIALLY_COMPLETED'
  const progress = completed ? 100 : job?.progressPercentage ?? null

  return (
    <div className={'upload-job-status ' + status.toLowerCase()} aria-live="polite">
      <div className="upload-job-heading">
        {loading && isActive(status) ? <span className="muted">İşlem durumu alınıyor</span> : <Status status={status} />}
        {progress !== null && <span className="upload-job-percent">%{count(progress)}</span>}
      </div>
      <Progress value={progress} label="Kayıt işleme ilerlemesi" animate={status === 'PROCESSING' && !loading && !error} />
      {job?.totalRecords != null &&
        <small>{count(job.processedRecords)} / {count(job.totalRecords)} işlendi
          {' · '}{count(job.successRecords)} başarılı
          {' · '}{count(job.errorRecords)} hatalı
          {' · '}{count(job.duplicateRecords)} mükerrer</small>}
      {job?.failureReason && <p className="inline-error">{job.failureReason}</p>}
      {error && <button className="button outline" type="button" onClick={retry}>Durumu tekrar al</button>}
    </div>
  )
}

export function NewImport({ queue }: { queue: ReturnType<typeof useUploadQueue> }) {
  const picker = useRef<HTMLInputElement>(null)
  const [dragging, setDragging] = useState(false)
  const { items, add, start, busy, remove, retry } = queue
  const ready = items.filter(({ state }) => state === 'ready').length

  return (
    <>
      <PageHeader title="Yeni Aktarım" description="Müşteri kayıtlarını içeren bir veya birden fazla CSV dosyası yükleyin."
        actions={<a className="button outline" href="#/imports">Aktarım geçmişi <ArrowRight size={16} /></a>} />
      <section className="panel upload-panel">
        <div className={'dropzone ' + (dragging ? 'dragging' : '')}
          onDragOver={(event) => { event.preventDefault(); setDragging(true) }}
          onDragLeave={(event) => { if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setDragging(false) }}
          onDrop={(event) => {
            event.preventDefault()
            setDragging(false)
            void add(event.dataTransfer.files)
          }}>
          <div className="drop-icon"><CloudUpload size={29} aria-hidden="true" /></div>
          <h2>CSV dosyalarını buraya bırakın</h2>
          <p>Dosya başına en fazla 256 MB yükleyebilirsiniz.</p>
          <details className="csv-format">
            <summary>Beklenen CSV sütunları</summary>
            <p>İlk satır şu başlıkları aynı sırayla, virgülle ayırarak içermeli.</p>
            <code>{customerHeaders.join(',')}</code>
          </details>
          <input ref={picker} type="file" className="sr-only" tabIndex={-1} aria-label="CSV dosyaları" accept=".csv,text/csv" multiple
            onChange={(event) => {
              if (event.target.files) void add(event.target.files)
              event.target.value = ''
            }} />
          <button className="button outline" onClick={() => picker.current?.click()}>Dosya seç</button>
        </div>

        {items.length > 0 &&
          <div className="upload-queue">
            <div className="section-heading"><h2>Dosyalar</h2><span>{items.length} dosya</span></div>
            <ul>{items.map((item) => (
              <li key={item.id}>
                <span className="file-icon"><FileSpreadsheet size={19} aria-hidden="true" /></span>
                <div className="upload-info"><strong>{item.file.name}</strong>
                  <small>{fileSize(item.file.size)}{labels[item.state] && ' · ' + labels[item.state]}
                    {item.state === 'uploading' && ' · %' + item.progress}</small>
                  {item.state === 'uploading' && <Progress value={item.progress} label="Dosya yükleme ilerlemesi" />}
                  {item.message && <p className="inline-error" role="alert">{item.message}</p>}
                  {item.jobId && item.jobStatus && <UploadedJobStatus jobId={item.jobId} initialStatus={item.jobStatus} />}
                </div>
                <div className="upload-tools">
                  {item.jobId && <a className="button outline" href={jobLink(item.jobId)}><ArrowUpRight size={16} /> Ayrıntılar</a>}
                  {item.state === 'failed' && <button className="icon-button" onClick={() => retry(item.id)}
                    aria-label={item.file.name + ' tekrar kuyruğa al'}><RotateCcw size={16} /></button>}
                  {item.state !== 'uploading' && item.state !== 'queued' &&
                    <button className="icon-button" onClick={() => remove(item.id)}
                      aria-label={item.file.name + ' listeden kaldır'}><X size={17} /></button>}
                </div>
              </li>
            ))}</ul>
          </div>}
        <div className="upload-footer">
          <span>{ready > 0 ? ready + ' dosya yüklemeye hazır' : 'En fazla üç dosya aynı anda yüklenir.'}</span>
          <button className="button primary" disabled={!ready || busy} onClick={() => void start()}>
            <Upload size={17} /> {busy ? 'Yükleniyor…' : 'Yüklemeyi başlat'}
          </button>
        </div>
      </section>
    </>
  )
}
