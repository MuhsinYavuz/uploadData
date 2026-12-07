export type JobStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'PARTIALLY_COMPLETED' | 'FAILED'

export interface UploadResponse {
  jobId: string
  fileName: string
  fileSize: number
  status: JobStatus
  uploadedAt: string
}

export interface ImportJob extends UploadResponse {
  totalRecords: number | null
  processedRecords: number
  successRecords: number
  errorRecords: number
  duplicateRecords: number
  progressPercentage: number | null
  startedAt: string | null
  completedAt: string | null
  failureReason: string | null
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export interface Customer {
  customerId: string
  firstName: string
  lastName: string
  nationalId: string
  email: string
  phone: string
  birthDate: string
  createdDate: string
  importedAt: string
}

export interface ImportError {
  rowNumber: number
  customerId: string | null
  errorType: 'INVALID_FORMAT' | 'VALIDATION_ERROR' | 'DUPLICATE_CUSTOMER'
  errorMessage: string
  createdAt: string
}
