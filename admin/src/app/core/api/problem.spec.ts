import { HttpErrorResponse } from '@angular/common/http';
import { fieldErrors, isNetworkError, isProblem, PROBLEM_TYPES, readProblem } from './problem';

function errorWith(status: number, body: unknown): HttpErrorResponse {
  return new HttpErrorResponse({ status, error: body });
}

const emailTaken = errorWith(409, {
  type: PROBLEM_TYPES.emailAlreadyRegistered,
  title: 'Email is already registered',
  status: 409,
  errors: [{ field: 'email', message: 'Email is already registered' }],
});

describe('problem', () => {
  it('lee el ProblemDetail del cuerpo y su tipo', () => {
    expect(readProblem(emailTaken)?.status).toBe(409);
    expect(isProblem(emailTaken, PROBLEM_TYPES.emailAlreadyRegistered)).toBe(true);
    expect(isProblem(emailTaken, PROBLEM_TYPES.notFound)).toBe(false);
  });

  it('devuelve los errores por campo', () => {
    expect(fieldErrors(emailTaken)).toEqual({ email: 'Email is already registered' });
  });

  it('no inventa un ProblemDetail si el cuerpo no lo es', () => {
    const badGateway = errorWith(502, '<html>Bad Gateway</html>');
    expect(readProblem(badGateway)).toBeNull();
    expect(fieldErrors(badGateway)).toEqual({});
    expect(readProblem(new Error('otro error'))).toBeNull();
  });

  it('distingue la falta de conexión', () => {
    expect(isNetworkError(errorWith(0, null))).toBe(true);
    expect(isNetworkError(emailTaken)).toBe(false);
  });

  it('trata un 5xx sin ProblemDetail (el proxy con el backend caído) como falta de conexión', () => {
    expect(isNetworkError(errorWith(500, 'Error occurred while trying to proxy'))).toBe(true);
    expect(isNetworkError(errorWith(504, null))).toBe(true);
    const internalError = errorWith(500, { type: '/problems/internal-error', title: 'x', status: 500 });
    expect(isNetworkError(internalError)).toBe(false);
  });
});
