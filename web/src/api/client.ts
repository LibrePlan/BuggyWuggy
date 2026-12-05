// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import i18n from '../i18n';
import { ApiError, toApiError } from '../lib/apiError';
import { readCookie } from '../lib/cookies';
import { fileName } from '../lib/fileName';

const CSRF_COOKIE = 'XSRF-TOKEN';
export const CSRF_HEADER = 'X-XSRF-TOKEN';
/** Sent on window when the server answers that a backup is being restored (MaintenanceOverlay). */
export const MAINTENANCE_EVENT = 'buggywuggy-maintenance';

type Method = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE';
export type Query = Record<string, string | number | boolean | undefined | null>;

/**
 * Calls the BuggyWuggy API. State-changing requests carry the CSRF token from the
 * {@code XSRF-TOKEN} cookie; if there is no cookie yet, it is obtained first.
 * Errors are thrown as {@link ApiError}.
 */
export async function api<T>(method: Method, path: string, options: { body?: unknown; query?: Query } = {}): Promise<T> {
  // Server messages in the language of the interface (the server prefers the profile language).
  const headers: Record<string, string> = { Accept: 'application/json', 'Accept-Language': i18n.language };
  const form = options.body instanceof FormData;
  // For FormData the browser sets the multipart Content-Type with its boundary.
  if (options.body !== undefined && !form) headers['Content-Type'] = 'application/json';
  if (method !== 'GET') headers[CSRF_HEADER] = await csrfToken();

  let response: Response;
  try {
    response = await fetch(withQuery(path, options.query), {
      method,
      headers,
      credentials: 'same-origin',
      body: options.body === undefined ? undefined : form ? (options.body as FormData) : JSON.stringify(options.body),
    });
  } catch {
    throw new ApiError(0, i18n.t('error.network'), 'network');
  }

  if (response.status === 204) return undefined as T;
  const body: unknown = (response.headers.get('Content-Type') ?? '').includes('json')
    ? await response.json().catch(() => undefined)
    : undefined;
  if (!response.ok) {
    const error = toApiError(response.status, body);
    if (error.status === 503 && error.code === 'maintenance.restoring') window.dispatchEvent(new Event(MAINTENANCE_EVENT));
    throw error;
  }
  return body as T;
}

export const get = <T>(path: string, query?: Query) => api<T>('GET', path, { query });
export const post = <T>(path: string, body?: unknown) => api<T>('POST', path, { body });
export const patch = <T>(path: string, body: unknown) => api<T>('PATCH', path, { body });
export const put = <T>(path: string, body?: unknown) => api<T>('PUT', path, { body });
export const del = <T = void>(path: string) => api<T>('DELETE', path);

/** Uploads files as multipart/form-data, each in a part named {@code file}. */
export function upload<T>(path: string, files: File[]): Promise<T> {
  const form = new FormData();
  for (const file of files) form.append('file', file, file.name);
  return api<T>('POST', path, { body: form });
}

export async function csrfToken(): Promise<string> {
  const existing = readCookie(document.cookie, CSRF_COOKIE);
  if (existing) return existing;
  // Loading the token makes the server set the cookie.
  const response = await fetch('/api/v1/auth/csrf', { credentials: 'same-origin' });
  const fromCookie = readCookie(document.cookie, CSRF_COOKIE);
  if (fromCookie) return fromCookie;
  const body = (await response.json().catch(() => ({}))) as { token?: string };
  return body.token ?? '';
}

export function withQuery(path: string, query?: Query): string {
  if (!query) return path;
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') params.set(key, String(value));
  }
  const qs = params.toString();
  return qs ? `${path}?${qs}` : path;
}

/** Path segment encoding for keys and ids. */
export const seg = (value: string | number) => encodeURIComponent(String(value));

/**
 * Downloads a file the server makes, e.g. a report: a GET, or a POST with a JSON body. The
 * name comes from the server's Content-Disposition. Errors are thrown as {@link ApiError}.
 */
export async function download(
  path: string,
  options: { query?: Query; body?: unknown } = {},
): Promise<void> {
  const post = options.body !== undefined;
  const headers: Record<string, string> = {
    Accept: 'application/pdf, application/vnd.oasis.opendocument.text, application/problem+json, application/json',
    'Accept-Language': i18n.language,
  };
  if (post) {
    headers['Content-Type'] = 'application/json';
    headers[CSRF_HEADER] = await csrfToken();
  }
  let response: Response;
  try {
    response = await fetch(withQuery(path, options.query), {
      method: post ? 'POST' : 'GET',
      headers,
      credentials: 'same-origin',
      body: post ? JSON.stringify(options.body) : undefined,
    });
  } catch {
    throw new ApiError(0, i18n.t('error.network'), 'network');
  }
  if (!response.ok) {
    const body: unknown = (response.headers.get('Content-Type') ?? '').includes('json')
      ? await response.json().catch(() => undefined)
      : undefined;
    throw toApiError(response.status, body);
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName(response.headers.get('Content-Disposition')) ?? 'report';
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
