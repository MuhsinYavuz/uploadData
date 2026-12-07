export type Route = { page: 'dashboard' | 'new' | 'history' | 'directory' | 'missing' }
  | { page: 'details' | 'customers' | 'errors'; jobId: string }

export const jobLink = (id: string, page: 'details' | 'customers' | 'errors' = 'details') =>
  '#/imports/' + encodeURIComponent(id) + (page === 'details' ? '' : '/' + page)

export function parseRoute(hash: string): Route {
  if (!hash || hash === '#/') return { page: 'dashboard' }
  if (hash === '#/new') return { page: 'new' }
  if (hash === '#/imports') return { page: 'history' }
  if (hash === '#/customers') return { page: 'directory' }
  const match = /^#\/imports\/([\da-f]{8}(?:-[\da-f]{4}){3}-[\da-f]{12})(?:\/(customers|errors))?$/i.exec(hash)
  if (!match) return { page: 'missing' }
  return { page: (match[2] as 'customers' | 'errors' | undefined) ?? 'details', jobId: match[1] }
}
