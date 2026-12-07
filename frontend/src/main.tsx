import { StrictMode, useCallback, useEffect, useRef, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { Toasts, type ToastMessage } from './components/Ui'
import { useUploadQueue } from './hooks/useUploadQueue'
import { ConsoleLayout } from './layouts/ConsoleLayout'
import { Dashboard } from './pages/Dashboard'
import { CustomerDirectory } from './pages/CustomerDirectory'
import { History } from './pages/History'
import { JobWorkspace, MissingPage } from './pages/JobWorkspace'
import { NewImport } from './pages/NewImport'
import { useTheme } from './theme/useTheme'
import { parseRoute } from './utils/routes'
import './theme/styles.css'

function App() {
  const [route, setRoute] = useState(() => parseRoute(location.hash))
  const [toasts, setToasts] = useState<ToastMessage[]>([])
  const nextToast = useRef(0)
  const theme = useTheme()

  const notify = useCallback((text: string, tone: ToastMessage['tone']) => {
    const id = ++nextToast.current
    setToasts((previous) => [...previous.slice(-3), { id, text, tone }])
  }, [])
  const dismiss = useCallback((id: number) => {
    setToasts((previous) => previous.filter((toast) => toast.id !== id))
  }, [])
  const queue = useUploadQueue(notify)

  useEffect(() => {
    function navigate() {
      setRoute(parseRoute(location.hash))
      window.scrollTo(0, 0)
    }
    window.addEventListener('hashchange', navigate)
    return () => window.removeEventListener('hashchange', navigate)
  }, [])

  return (
    <ConsoleLayout route={route} {...theme}>
      {route.page === 'dashboard' && <Dashboard />}
      {route.page === 'new' && <NewImport queue={queue} />}
      {route.page === 'history' && <History />}
      {route.page === 'directory' && <CustomerDirectory />}
      {'jobId' in route && <JobWorkspace jobId={route.jobId} tab={route.page} />}
      {route.page === 'missing' && <MissingPage />}
      <Toasts items={toasts} dismiss={dismiss} />
    </ConsoleLayout>
  )
}

createRoot(document.getElementById('root')!).render(<StrictMode><App /></StrictMode>)
