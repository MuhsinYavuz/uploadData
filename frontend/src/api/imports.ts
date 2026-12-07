import type { Customer, ImportError, ImportJob, Page, UploadResponse } from '../types/imports'

const endpoint = '/api/imports'
export const PAGE_SIZE = 10
const API_MAX_PAGE_SIZE = 200

function jobPath(jobId: string) {
  return endpoint + '/' + encodeURIComponent(jobId)
}

async function read<T>(url: string, signal: AbortSignal): Promise<T> {
  const response = await fetch(url, { signal, cache: 'no-store' })
  if (!response.ok) {
    const body = await response.json().catch(() => null)
    throw new Error(body?.message ?? 'İstek tamamlanamadı (HTTP ' + response.status + ').')
  }
  const type = response.headers.get('content-type')
  if (!type?.includes('json')) throw new Error('Sunucudan geçerli bir API yanıtı alınamadı.')
  return response.json()
}

export function getJobs(page: number, signal: AbortSignal, size = PAGE_SIZE) {
  return read<Page<ImportJob>>(endpoint + '?page=' + page + '&size=' + size, signal)
}

export async function getAllJobs(signal: AbortSignal) {
  const first = await getJobs(0, signal, API_MAX_PAGE_SIZE)
  const jobs = new Map(first.content.map((job) => [job.jobId, job]))
  for (let page = 1; page < first.totalPages; page++) {
    const result = await getJobs(page, signal, API_MAX_PAGE_SIZE)
    for (const job of result.content) jobs.set(job.jobId, job)
  }
  return [...jobs.values()]
}

export const getJob = (jobId: string, signal: AbortSignal) => read<ImportJob>(jobPath(jobId), signal)

export function getCustomers(jobId: string, page: number, signal: AbortSignal) {
  return read<Page<Customer>>(jobPath(jobId) + '/customers?page=' + page + '&size=' + PAGE_SIZE, signal)
}

export function getCustomerDirectory(page: number, signal: AbortSignal) {
  return read<Page<Customer>>('/api/customers?page=' + page + '&size=' + PAGE_SIZE, signal)
}

export function getErrors(jobId: string, page: number, signal: AbortSignal) {
  return read<Page<ImportError>>(jobPath(jobId) + '/errors?page=' + page + '&size=' + PAGE_SIZE, signal)
}

export const exportUrl = (jobId: string, kind: 'customers' | 'errors') => jobPath(jobId) + '/' + kind + '/export'

export function uploadCsv(file: File, onProgress: (progress: number) => void): Promise<UploadResponse> {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest()
    request.open('POST', endpoint)
    request.responseType = 'json'
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) onProgress(Math.round(event.loaded / event.total * 100))
    }
    request.onload = () => {
      if (request.status === 202 && request.response?.jobId) {
        resolve(request.response)
      } else {
        reject(new Error(request.response?.message ?? 'Dosya kabul edilmedi (HTTP ' + request.status + ').'))
      }
    }
    request.onerror = () => reject(new Error('Sunucuya bağlanılamadı.'))
    const form = new FormData()
    form.append('file', file)
    request.send(form)
  })
}
