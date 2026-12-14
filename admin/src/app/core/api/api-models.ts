// Modelos de docs/spec/openapi.yaml que usa el panel.

export type Role = 'CUSTOMER' | 'WORKER' | 'ADMIN';

export interface User {
  id: string;
  name: string;
  email: string;
  role: Role;
}

export interface AuthSession {
  token: string;
  user: User;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface Worker {
  id: string;
  name: string;
  email: string;
  /** false si está dado de baja. */
  isActive: boolean;
  /** false hasta que pone su primera contraseña. */
  hasPassword: boolean;
  createdAt: string;
}

export interface CreateWorkerRequest {
  name: string;
  email: string;
}

/** Solo se envían los campos que cambian; isActive solo sirve para reactivar. */
export interface UpdateWorkerRequest {
  name?: string;
  email?: string;
  isActive?: true;
}

export interface FieldError {
  field: string;
  message: string;
}

/** Error en formato RFC 7807. */
export interface ProblemDetail {
  type: string;
  title: string;
  status: number;
  detail?: string;
  instance?: string;
  errors?: FieldError[];
}
