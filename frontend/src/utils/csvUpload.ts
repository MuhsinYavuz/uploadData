export const customerHeaders = [
  'Customer ID', 'First Name', 'Last Name', 'National ID',
  'Email', 'Phone', 'Birth Date', 'Created Date',
] as const

const headerScanBytes = 4096
const maxBytes = 256 * 1024 ** 2

export async function csvUploadError(file: File): Promise<string | undefined> {
  if (!file.name.toLowerCase().endsWith('.csv')) return 'Yalnızca .csv uzantılı dosyalar yüklenebilir.'
  if (file.size === 0) return 'CSV dosyası boş.'
  if (file.size > maxBytes) return 'CSV dosyası 256 MB sınırını aşıyor.'

  try {
    const prefix = await file.slice(0, headerScanBytes).text()
    const endOfLine = prefix.search(/[\r\n]/u)
    if (endOfLine === -1 && file.size >= headerScanBytes) return 'CSV başlık satırı okunamadı.'
    const firstLine = (endOfLine === -1 ? prefix : prefix.slice(0, endOfLine)).replace(/^\uFEFF/u, '')
    const headers = firstLine.split(',').map((value) => {
      const column = value.trim()
      return column.startsWith('"') && column.endsWith('"') ? column.slice(1, -1).trim() : column
    })
    const missing = customerHeaders.filter((header) => !headers.includes(header))
    if (missing.length) return 'Beklenen CSV sütunları eksik: ' + missing.join(', ') + '. Ayırıcı olarak virgül kullanın.'
    if (headers.length !== customerHeaders.length || customerHeaders.some((header, index) => headers[index] !== header)) {
      return 'CSV sütunları beklenen sırada olmalı. Fazladan veya yinelenen sütunları kaldırın.'
    }
    return undefined
  } catch {
    return 'CSV dosyası okunamadı. Dosyayı yeniden seçin.'
  }
}
