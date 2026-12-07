import { useEffect, useState } from 'react'

interface Resource<T> {
  data: T | null
  error: string | null
  loading: boolean
}

export function useResource<T>(load: (signal: AbortSignal) => Promise<T>, pollWhile?: (data: T) => boolean) {
  const [version, setVersion] = useState(0)
  const [result, setResult] = useState<Resource<T> & { load: typeof load; version: number }>()
  const shown = result?.load === load && result.version === version ? result : null

  useEffect(() => {
    const controller = new AbortController()
    let timer: number | undefined
    let data: T | null = null

    async function refresh() {
      let error: string | null = null
      try {
        data = await load(controller.signal)
      } catch (cause) {
        if (controller.signal.aborted) return
        error = cause instanceof Error ? cause.message : 'Beklenmeyen bir hata oluştu.'
      }
      if (controller.signal.aborted) return
      setResult({ load, version, data, error, loading: false })
      if (data !== null && pollWhile?.(data)) timer = window.setTimeout(refresh, 3000)
    }

    void refresh()
    return () => {
      controller.abort()
      window.clearTimeout(timer)
    }
  }, [load, pollWhile, version])

  return {
    data: shown?.data ?? null,
    error: shown?.error ?? null,
    loading: !shown,
    retry: () => setVersion((value) => value + 1),
  }
}
