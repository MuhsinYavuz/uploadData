import { ChevronRight, Database, History, LayoutGrid, Moon, Plus, Sun, UsersRound } from 'lucide-react'
import type { ReactNode } from 'react'
import type { Route } from '../utils/routes'

const nav = [
  { key: 'dashboard', href: '#/', label: 'Genel Bakış', icon: LayoutGrid },
  { key: 'new', href: '#/new', label: 'Yeni Aktarım', icon: Plus },
  { key: 'history', href: '#/imports', label: 'Aktarım Geçmişi', icon: History },
  { key: 'directory', href: '#/customers', label: 'Müşteriler', icon: UsersRound },
] as const
const title: Record<Route['page'], string> = {
  dashboard: 'Genel Bakış', new: 'Yeni Aktarım', history: 'Aktarım Geçmişi',
  directory: 'Müşteriler', details: 'Aktarım Ayrıntıları', customers: 'Müşteriler', errors: 'Hatalı Kayıtlar',
  missing: 'Sayfa bulunamadı',
}

export function ConsoleLayout({ route, dark, toggle, children }: {
  route: Route; dark: boolean; toggle: () => void; children: ReactNode
}) {
  const active = 'jobId' in route ? 'history' : route.page
  const ThemeIcon = dark ? Sun : Moon

  return (
    <div className="console">
      <a className="skip-link" href="#content" onClick={(event) => {
        event.preventDefault()
        document.getElementById('content')?.focus()
      }}>İçeriğe geç</a>
      <aside className="sidebar">
        <a className="brand" href="#/">
          <span className="brand-mark"><Database size={22} aria-hidden="true" /></span>
          <span><strong>Dataflow</strong><small>Müşteri Aktarımı</small></span>
        </a>
        <nav className="side-nav" aria-label="Ana menü">
          {nav.map(({ key, href, label, icon: Icon }) => (
            <a className={active === key ? 'active' : undefined} aria-current={route.page === key ? 'page' : undefined}
              key={key} href={href}><Icon size={17} aria-hidden="true" /> <span>{label}</span></a>
          ))}
        </nav>
      </aside>
      <div className="main-shell">
        <header className="topbar">
          <div className="breadcrumbs"><span>Aktarım Merkezi</span><ChevronRight size={14} aria-hidden="true" /><strong>{title[route.page]}</strong></div>
          <button className="icon-button theme-button" aria-label={dark ? 'Açık temaya geç' : 'Koyu temaya geç'}
            title={dark ? 'Açık tema' : 'Koyu tema'} onClick={toggle}><ThemeIcon size={18} /></button>
        </header>
        <main id="content" className="content" tabIndex={-1}>{children}</main>
      </div>
    </div>
  )
}
