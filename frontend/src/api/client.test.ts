import { afterEach, beforeEach, describe, expect, type Mock, test, vi } from 'vitest'
import { api, ApiError, configureClient } from './client'

const fetchMock = vi.fn()

function jsonResponse(status: number, body: unknown, contentType = 'application/json') {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': contentType } })
}

function problem(status: number, code: string, detail: string, errors?: { field: string; message: string }[]) {
  return jsonResponse(status, { type: 'about:blank', title: 'x', status, detail, code, errors }, 'application/problem+json')
}

function lastHeaders(): Headers {
  return new Headers((fetchMock.mock.calls.at(-1)![1] as RequestInit).headers)
}

let onUnauthenticated: Mock<() => void>

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock)
  onUnauthenticated = vi.fn<() => void>()
  configureClient({ getToken: () => 'stored-token', onUnauthenticated })
})

afterEach(() => {
  fetchMock.mockReset()
  vi.unstubAllGlobals()
})

describe('requests', () => {
  test('sends the stored token as a bearer token', async () => {
    fetchMock.mockResolvedValue(jsonResponse(200, { items: [] }))

    await api('GET', '/api/events')

    expect(fetchMock).toHaveBeenCalledWith('/api/events', expect.objectContaining({ method: 'GET' }))
    expect(lastHeaders().get('Authorization')).toBe('Bearer stored-token')
  })

  test.each(['/api/auth/register', '/api/auth/login'])('never sends a stored token to %s', async (path) => {
    fetchMock.mockResolvedValue(jsonResponse(200, { token: 't' }))

    await api('POST', path, { email: 'a@example.com' })

    expect(lastHeaders().has('Authorization')).toBe(false)
  })

  test('sends a body as JSON and returns the parsed response', async () => {
    fetchMock.mockResolvedValue(jsonResponse(201, { id: 7 }))

    const result = await api<{ id: number }>('POST', '/api/events/7/book', { tickets: 2 })

    expect(result).toEqual({ id: 7 })
    expect(lastHeaders().get('Content-Type')).toBe('application/json')
    expect((fetchMock.mock.calls[0][1] as RequestInit).body).toBe('{"tickets":2}')
  })

  test('a 204 resolves without a body', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }))

    await expect(api('DELETE', '/api/events/7')).resolves.toBeUndefined()
  })
})

describe('errors', () => {
  test('a problem response becomes an ApiError with its code, detail and field errors', async () => {
    fetchMock.mockResolvedValue(
      problem(400, 'VALIDATION_FAILED', 'Invalid request content.', [{ field: 'email', message: 'must be a well-formed email address' }]),
    )

    const error = await api('POST', '/api/auth/register', {}).catch((e) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 400, code: 'VALIDATION_FAILED', detail: 'Invalid request content.' })
    expect(error.fieldErrors).toEqual({ email: 'must be a well-formed email address' })
  })

  test('a 401 UNAUTHENTICATED ends the session', async () => {
    fetchMock.mockResolvedValue(problem(401, 'UNAUTHENTICATED', 'A valid bearer token is required.'))

    await expect(api('GET', '/api/events')).rejects.toMatchObject({ code: 'UNAUTHENTICATED' })
    expect(onUnauthenticated).toHaveBeenCalledOnce()
  })

  test('a 401 INVALID_CREDENTIALS stays a form error and keeps the session', async () => {
    fetchMock.mockResolvedValue(problem(401, 'INVALID_CREDENTIALS', 'Email or password is incorrect.'))

    await expect(api('POST', '/api/auth/login', {})).rejects.toMatchObject({ code: 'INVALID_CREDENTIALS' })
    expect(onUnauthenticated).not.toHaveBeenCalled()
  })

  test('a network failure becomes NETWORK_ERROR with a readable message', async () => {
    fetchMock.mockRejectedValue(new TypeError('Failed to fetch'))

    const error = await api('GET', '/api/events').catch((e) => e)

    expect(error).toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
    expect(error.detail).toMatch(/could not reach the server/i)
  })

  test('an error that is not a problem response keeps its status with UNKNOWN_ERROR', async () => {
    fetchMock.mockResolvedValue(new Response('<html>Bad gateway</html>', { status: 502, headers: { 'Content-Type': 'text/html' } }))

    const error = await api('GET', '/api/events').catch((e) => e)

    expect(error).toMatchObject({ status: 502, code: 'UNKNOWN_ERROR' })
    expect(error.detail).toMatch(/502/)
  })
})
