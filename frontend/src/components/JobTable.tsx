import { ArrowUpRight, FileSpreadsheet } from 'lucide-react'
import { Status } from './Ui'
import type { ImportJob } from '../types/imports'
import { count, dateTime } from '../utils/format'
import { jobLink } from '../utils/routes'

export function JobTable({ jobs }: { jobs: ImportJob[] }) {
  return (
    <div className="table-scroll">
      <table>
        <thead><tr>
          <th scope="col">Dosya adı</th><th scope="col">Durum</th><th scope="col">İşlenen</th>
          <th scope="col">Yüklenme tarihi</th><th scope="col"><span className="sr-only">İşlem</span></th>
        </tr></thead>
        <tbody>
          {jobs.map((job) => (
            <tr key={job.jobId}>
              <td><a className="file-cell" href={jobLink(job.jobId)}>
                <span className="file-icon"><FileSpreadsheet size={17} aria-hidden="true" /></span>
                <span className="file-name"><strong>{job.fileName}</strong><small>{job.jobId.slice(0, 8)}</small></span>
              </a></td>
              <td><Status status={job.status} /></td>
              <td className="numeric">{count(job.processedRecords)}</td>
              <td>{dateTime(job.uploadedAt)}</td>
              <td className="table-action"><a className="icon-button small" href={jobLink(job.jobId)}
                aria-label={job.fileName + ' ayrıntıları'}><ArrowUpRight size={16} /></a></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
