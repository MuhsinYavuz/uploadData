import { useRef, useState } from 'react'
import { uploadCsv } from '../api/imports'
import type { ToastMessage } from '../components/Ui'
import type { JobStatus } from '../types/imports'
import { csvUploadError } from '../utils/csvUpload'

export interface UploadItem {
  id: string
  file: File
  state: 'invalid' | 'ready' | 'queued' | 'uploading' | 'done' | 'failed'
  progress: number
  jobId?: string
  jobStatus?: JobStatus
  message?: string
}

const concurrentUploads = 3

export function useUploadQueue(notify: (text: string, tone: ToastMessage['tone']) => void) {
  const [items, setItems] = useState<UploadItem[]>([])
  const [busy, setBusy] = useState(false)
  const running = useRef(false)

  async function add(files: FileList | File[]) {
    const checked = await Promise.all(Array.from(files, async (file): Promise<UploadItem> => {
      const message = await csvUploadError(file)
      return {
        id: [file.name, file.size, file.lastModified].join('::'),
        file, state: message ? 'invalid' : 'ready', progress: 0, message,
      }
    }))
    setItems((previous) => {
      const unique = new Map(previous.map((item) => [item.id, item]))
      for (const item of checked) if (!unique.has(item.id)) unique.set(item.id, item)
      return [...unique.values()]
    })
    if (checked.some((item) => item.state === 'invalid')) {
      notify('Dosya biçimini kontrol edin. Ayrıntılar dosya satırında.', 'error')
    }
  }

  function update(id: string, fields: Partial<UploadItem>) {
    setItems((previous) => previous.map((item) => item.id === id ? { ...item, ...fields } : item))
  }

  async function start() {
    if (running.current) return
    const queue = items.filter(({ state }) => state === 'ready')
    if (!queue.length) return
    running.current = true
    setBusy(true)
    for (const item of queue) update(item.id, { state: 'queued' })

    let index = 0
    async function worker() {
      while (index < queue.length) {
        const { id, file } = queue[index++]
        update(id, { state: 'uploading' })
        try {
          const job = await uploadCsv(file, (progress) => update(id, { progress }))
          update(id, { state: 'done', progress: 100, jobId: job.jobId, jobStatus: job.status })
        } catch (cause) {
          const message = cause instanceof Error ? cause.message : 'Yükleme başarısız.'
          update(id, { state: 'failed', message })
          notify(file.name + ' yüklenemedi. Ayrıntılar dosya satırında.', 'error')
        }
      }
    }

    try {
      await Promise.all(Array.from({ length: Math.min(concurrentUploads, queue.length) }, worker))
    } finally {
      running.current = false
      setBusy(false)
    }
  }

  return {
    items, busy, add, start,
    remove: (id: string) => setItems((previous) => previous.filter((item) => item.id !== id)),
    retry: (id: string) => update(id, { state: 'ready', progress: 0, message: undefined }),
  }
}
