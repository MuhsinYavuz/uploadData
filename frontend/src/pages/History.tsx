import { useCallback, useState } from 'react'
import { Plus, Search, X } from 'lucide-react'
import { getAllJobs, getJobs, PAGE_SIZE } from '../api/imports'
import { JobTable } from '../components/JobTable'
import { Empty, ErrorNotice, PageHeader, Pagination, Skeleton } from '../components/Ui'
import { useResource } from '../hooks/useResource'
import type { ImportJob, JobStatus } from '../types/imports'
import { isActive, localDateKey, statuses } from '../utils/format'

interface HistoryData { jobs: ImportJob[]; total: number; pages: number }
const hasActiveJobs = (data: HistoryData) => data.jobs.some(({ status }) => isActive(status))

export function History() {
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<JobStatus | ''>('')
  const [after, setAfter] = useState('')
  const [before, setBefore] = useState('')
  const term = search.trim().toLocaleLowerCase('tr-TR')
  const filtered = Boolean(term || status || after || before)
  const serverPage = filtered ? 0 : page
  const invalidDates = Boolean(after && before && after > before)
  const load = useCallback(async (signal: AbortSignal): Promise<HistoryData> => {
    if (invalidDates) return { jobs: [], total: 0, pages: 0 }
    if (filtered) return { jobs: await getAllJobs(signal), total: 0, pages: 0 }
    const result = await getJobs(serverPage, signal)
    return { jobs: result.content, total: result.totalElements, pages: result.totalPages }
  }, [filtered, invalidDates, serverPage])
  const { data, loading, error, retry } = useResource(load, hasActiveJobs)

  const matching = filtered && data ? data.jobs.filter((job) => {
    const date = localDateKey(new Date(job.uploadedAt))
    return (!status || job.status === status) && (!after || date >= after) && (!before || date <= before)
      && (!term || job.fileName.toLocaleLowerCase('tr-TR').includes(term) || job.jobId.includes(term))
  }) : null

  const total = matching?.length ?? data?.total ?? 0
  const pages = matching ? Math.ceil(total / PAGE_SIZE) : data?.pages ?? 0
  const displayedPage = Math.min(page, Math.max(pages - 1, 0))
  const jobs = matching ? matching.slice(displayedPage * PAGE_SIZE, (displayedPage + 1) * PAGE_SIZE) : data?.jobs ?? []

  function clear() {
    setSearch('')
    setStatus('')
    setAfter('')
    setBefore('')
    setPage(0)
  }

  return (
    <>
      <PageHeader title="Aktarım Geçmişi" description="Yüklenen CSV dosyalarını, durumlarını ve sonuçlarını görüntüleyin."
        actions={<a className="button primary" href="#/new"><Plus size={18} /> Yeni aktarım</a>} />
      <section className="panel">
        <div className="filters">
          <label className="search-field"><Search size={18} aria-hidden="true" /><input type="search"
            placeholder="Dosya adı veya işlem kimliği" aria-label="Dosya adı veya işlem kimliği" value={search}
            onChange={(event) => { setSearch(event.target.value); setPage(0) }} /></label>
          <div className="filter-field"><label htmlFor="history-status">Durum</label><select id="history-status" value={status}
            onChange={(event) => { setStatus(event.target.value as JobStatus | ''); setPage(0) }}>
            <option value="">Tüm durumlar</option>
            {Object.entries(statuses).map(([value, { label }]) => <option value={value} key={value}>{label}</option>)}
          </select></div>
          <label className="filter-field"><span>Başlangıç</span><input type="date" value={after}
            onChange={(event) => { setAfter(event.target.value); setPage(0) }} /></label>
          <label className="filter-field"><span>Bitiş</span><input type="date" value={before}
            onChange={(event) => { setBefore(event.target.value); setPage(0) }} /></label>
          {filtered && <button className="button outline filter-clear" onClick={clear}><X size={15} /> Temizle</button>}
        </div>
        {invalidDates ? <Empty title="Tarih aralığı geçersiz" description="Bitiş tarihini başlangıç tarihinden önce seçemezsiniz." /> :
          <>
            {error && <ErrorNotice message={error} retry={retry} />}
            {loading ? <Skeleton /> : jobs.length ? <JobTable jobs={jobs} /> : !error &&
              <Empty title={filtered ? 'Eşleşen aktarım bulunamadı' : 'Henüz aktarım yok'}
                description={filtered ? 'Farklı bir arama veya filtre deneyin.' : 'Yüklenen dosyalar burada görünecek.'} />}
            {data && <Pagination page={displayedPage} pages={pages} total={total} change={setPage} />}
          </>}
      </section>
    </>
  )
}
