import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { API } from './api';
import { Session } from './session';

/** Añade el token y, si ha caducado, lo renueva una vez y repite la petición. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(Session);
  const router = inject(Router);
  if (!req.url.startsWith(API) || req.url.startsWith(`${API}/auth/`)) return next(req);

  const token = session.accessToken;
  const withToken = (t: string | null) => (t ? req.clone({ setHeaders: { Authorization: `Bearer ${t}` } }) : req);
  return next(withToken(token)).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status !== 401) return throwError(() => error);
      return from(session.refresh(token)).pipe(
        switchMap((fresh) => {
          if (fresh) return next(withToken(fresh));
          router.navigateByUrl('/acceso');
          return throwError(() => error);
        }),
      );
    }),
  );
};
