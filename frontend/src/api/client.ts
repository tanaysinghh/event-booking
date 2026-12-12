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

let hooks: ClientHooks = { getToken: () => null, onUnauthenticated: () => {} }

/** The auth layer plugs in here, so the client stays free of React. */
export function configureClient(next: ClientHooks): void {
  hooks = next
}

// Credentials go to these endpoints in the body; a stale token must never ride along.
const PUBLIC_PATHS = ['/api/auth/register', '/api/auth/login']

export async function api<T = void>(method: string, path: string, body?: unknown): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' })
  const token = PUBLIC_PATHS.includes(path) ? null : hooks.getToken()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (body !== undefined) headers.set('Content-Type', 'application/json')

  let response: Response
  try {
    response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'Could not reach the server. Check your connection and try again.')
  }

  if (response.ok) {
    return (response.status === 204 ? undefined : await response.json()) as T
  }
  const error = await toApiError(response)
  // Only an invalid or expired session ends it; a wrong password is just a form error.
  if (error.status === 401 && error.code === 'UNAUTHENTICATED') hooks.onUnauthenticated()
  throw error
}

type Problem = { code?: string; detail?: string; errors?: { field: string; message: string }[] }

async function toApiError(response: Response): Promise<ApiError> {
  const problem = await readProblem(response)
  if (!problem?.code) {
    return new ApiError(response.status, 'UNKNOWN_ERROR', `The server answered with an unexpected error (${response.status}).`)
  }
  const fieldErrors = Object.fromEntries((problem.errors ?? []).map((e) => [e.field, e.message]))
  return new ApiError(response.status, problem.code, problem.detail ?? 'Request failed.', fieldErrors)
}

async function readProblem(response: Response): Promise<Problem | null> {
  if (!(response.headers.get('Content-Type') ?? '').includes('json')) return null
  try {
    return (await response.json()) as Problem
  } catch {
    return null
  }
}
