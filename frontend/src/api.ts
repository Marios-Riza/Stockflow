export type Role = 'ADMIN' | 'MANAGER' | 'CUSTOMER'
export interface Account {
  id: number; email: string; role: Role; active: boolean;
  customerId: number | null; createdAt: string;
}
export interface Session {
  accessToken: string; tokenType: string; expiresAt: string; account: Account;
}
export interface Profile {
  id: number; firstName: string; lastName: string; email: string;
  phone: string | null; address: string | null; active: boolean;
}
export interface Me { account: Account; customer: Profile | null }
export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message) }
}
export async function api<T>(path: string, options: { method?: string; body?: unknown; form?: FormData; token?: string; signal?: AbortSignal; idempotencyKey?: string } = {}): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' })
  if (options.body !== undefined) headers.set('Content-Type', 'application/json')
  if (options.idempotencyKey) headers.set('Idempotency-Key', options.idempotencyKey)
  if (options.token) headers.set('Authorization', 'Bearer ' + options.token)
  let response: Response
  try {
    response = await fetch('/api' + path, {
      method: options.method ?? 'GET', headers, signal: options.signal,
      body: options.form ?? (options.body === undefined ? undefined : JSON.stringify(options.body)),
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') throw error
    throw new ApiError(0, 'Cannot reach StockFlow. Check that Spring Boot is running.')
  }
  if (!response.ok) {
    const data = await response.json().catch(() => null)
    const details = data?.errors && typeof data.errors === 'object'
      ? Object.values(data.errors).filter(v => typeof v === 'string').join(' · ') : ''
    throw new ApiError(response.status, [data?.message || 'Request failed (' + response.status + ')', details].filter(Boolean).join(': '))
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}
