import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetail } from './api-models';

/** Tipos de error del contrato que trata el panel. */
export const PROBLEM_TYPES = {
  validationFailed: '/problems/validation-failed',
  unauthenticated: '/problems/unauthenticated',
  invalidCredentials: '/problems/invalid-credentials',
  forbidden: '/problems/forbidden',
  notFound: '/problems/not-found',
  emailAlreadyRegistered: '/problems/email-already-registered',
} as const;

/**
 * No se llega al backend: sin red (status 0), o un 5xx sin ProblemDetail, que da el proxy
 * cuando el backend está caído. Los errores del propio backend siempre traen ProblemDetail.
 */
export function isNetworkError(error: unknown): boolean {
  if (!(error instanceof HttpErrorResponse)) return false;
  return error.status === 0 || (error.status >= SERVER_ERROR_MIN_STATUS && readProblem(error) === null);
}

const SERVER_ERROR_MIN_STATUS = 500;

/** El ProblemDetail del cuerpo, o null si la respuesta no lo trae. */
export function readProblem(error: unknown): ProblemDetail | null {
  if (!(error instanceof HttpErrorResponse)) return null;
  const body: unknown = error.error;
  if (typeof body !== 'object' || body === null) return null;
  const candidate = body as Partial<ProblemDetail>;
  if (typeof candidate.type !== 'string' || typeof candidate.status !== 'number') return null;
  return candidate as ProblemDetail;
}

export function isProblem(error: unknown, type: string): boolean {
  return readProblem(error)?.type === type;
}

/** Errores por campo, por ejemplo { email: 'Email is already registered' }. */
export function fieldErrors(error: unknown): Record<string, string> {
  const result: Record<string, string> = {};
  for (const fieldError of readProblem(error)?.errors ?? []) {
    result[fieldError.field] ??= fieldError.message;
  }
  return result;
}
