export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly detail: string
  readonly fieldErrors: Record<string, string>

  constructor(status: number, code: string, detail: string, fieldErrors: Record<string, string> = {}) {
    super(detail)
    this.status = status
    this.code = code
    this.detail = detail
    this.fieldErrors = fieldErrors
  }
}

type ClientHooks = { getToken: () => string | null; onUnauthenticated: () => void }

export function configureClient(_hooks: ClientHooks): void {}

export async function api<T = void>(_method: string, _path: string, _body?: unknown): Promise<T> {
  throw new Error('not implemented yet')
}
