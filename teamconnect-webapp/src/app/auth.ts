import { inject, Injectable } from '@angular/core';
import {
  HttpClient,
  HttpErrorResponse,
  HttpInterceptorFn,
} from '@angular/common/http';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../environments/environment';

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}
export interface Profile {
  firstName: string;
  lastName: string;
  email: string;
  employeeCode?: string;
  designation?: string;
  profileImageUrl?: string;
  departmentName?: string | { name: string };
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);
  private url = `${environment.apiBaseUrl}/api`;
  login(body: object) {
    return this.http.post<AuthResponse>(`${this.url}/auth/login`, body);
  }
  register(body: object) {
    return this.http.post<AuthResponse>(`${this.url}/auth/register`, body);
  }
  forgot(body: object) {
    return this.http.post<{ message: string }>(
      `${this.url}/auth/forgot-password`,
      body,
    );
  }
  reset(body: object) {
    return this.http.post<unknown>(`${this.url}/auth/reset-password`, body);
  }
}

@Injectable({ providedIn: 'root' })
export class SessionService {
  private router = inject(Router);

  get token() {
    if (Date.now() >= Number(sessionStorage.getItem('expiresAt'))) return null;
    return sessionStorage.getItem('accessToken');
  }
  start(r: AuthResponse) {
    sessionStorage.setItem('accessToken', r.accessToken);
    sessionStorage.setItem(
      'expiresAt',
      String(Date.now() + r.expiresInSeconds * 1000),
    );
  }
  end() {
    sessionStorage.clear();
    this.router.navigateByUrl('/login');
  }
}

export const jwtInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(SessionService);
  const secured =
    req.url.startsWith(`${environment.apiBaseUrl}/api/`) &&
    !req.url.includes('/api/auth/');
  const out =
    secured && session.token
      ? req.clone({ setHeaders: { Authorization: `Bearer ${session.token}` } })
      : req;
  return next(out).pipe(
    catchError((e: HttpErrorResponse) => {
      if (secured && e.status === 401) session.end();
      return throwError(() => e);
    }),
  );
};

export const authGuard: CanActivateFn = () =>
  inject(SessionService).token ? true : inject(Router).parseUrl('/login');
export const guestGuard: CanActivateFn = () =>
  inject(SessionService).token ? inject(Router).parseUrl('/chat') : true;
