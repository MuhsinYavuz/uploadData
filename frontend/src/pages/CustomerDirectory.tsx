import { useCallback, useState } from 'react'
import { getCustomerDirectory } from '../api/imports'
import { CustomerTable } from '../components/CustomerTable'
import { Empty, ErrorNotice, PageHeader, Pagination, Skeleton } from '../components/Ui'
import { useResource } from '../hooks/useResource'
import { count } from '../utils/format'

export function CustomerDirectory() {
  const [page, setPage] = useState(0)
  const load = useCallback((signal: AbortSignal) => getCustomerDirectory(page, signal), [page])
  const { data, error, loading, retry } = useResource(load)

  return (
    <>
      <PageHeader title="Müşteriler" description="Tüm aktarımlarda veritabanına kaydedilen müşteriler." />
      {error && <ErrorNotice message={error} retry={retry} />}
      <section className="panel">
        <div className="panel-heading">
          <div><h2>Müşteri listesi</h2>{data && <p>{count(data.totalElements)} müşteri</p>}</div>
        </div>
        {loading && <Skeleton />}
        {data?.content.length ? <CustomerTable rows={data.content} /> : data &&
          <Empty title="Henüz müşteri yok" description="Başarıyla aktarılan kayıtlar burada görünecek." />}
        {data && <Pagination page={data.page} pages={data.totalPages} total={data.totalElements} change={setPage} />}
      </section>
    </>
  )
}
