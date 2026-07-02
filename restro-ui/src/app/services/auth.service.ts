import { computed, inject, Injectable, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { catchError, map, Observable, of, tap, throwError } from 'rxjs';
import { AuthResponse, AuthState, CurrentUser, LoginRequest, RegisterRequest } from '../models/auth.models';
import { environment } from '../../environments/environment';

type MeResponse = {
  username: string;
  authorities: string[];
  authenticated: boolean;
};

const API_BASE_URL = `${environment.apiBaseUrl}/auth`;
const STORAGE_KEY = 'restro_auth_state';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly stateSignal = signal<AuthState>({
    accessToken: null,
    refreshToken: null,
    sessionId: null,
    username: null,
    roles: [],
    authenticated: false
  });

  readonly state = computed(() => this.stateSignal());
  readonly isAuthenticated = computed(() => this.stateSignal().authenticated);
  readonly currentUser = computed(() => ({
    username: this.stateSignal().username,
    roles: this.stateSignal().roles,
    sessionId: this.stateSignal().sessionId
  }));

  constructor() {
    this.restoreFromStorage();
  }

  register(request: RegisterRequest): Observable<void> {
    return this.http.post<void>(`${API_BASE_URL}/register`, request).pipe(
      catchError((error) => throwError(() => this.normalizeError(error)))
    );
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_BASE_URL}/login`, request, { withCredentials: true }).pipe(
      tap((response) => this.persistAuthResponse(response)),
      catchError((error) => throwError(() => this.normalizeError(error)))
    );
  }

  me(): Observable<CurrentUser> {
    return this.http.get<MeResponse>(`${API_BASE_URL}/me`, { withCredentials: true }).pipe(
      map((response) => ({
        username: response.username,
        authorities: response.authorities ?? [],
        authenticated: response.authenticated
      })),
      tap((user) => {
        this.stateSignal.update((current) => ({
          ...current,
          username: user.username,
          roles: user.authorities,
          authenticated: user.authenticated
        }));
        this.saveState();
      }),
      catchError((error) => {
        this.clearSession();
        return throwError(() => this.normalizeError(error));
      })
    );
  }

  refresh(): Observable<AuthResponse> {
    const refreshToken = this.stateSignal().refreshToken;
    if (!refreshToken) {
      return throwError(() => new Error('Refresh token is missing.'));
    }

    const headers = new HttpHeaders({
      'X-Refresh-Token': refreshToken
    });

    return this.http.post<AuthResponse>(`${API_BASE_URL}/refresh`, {}, { headers, withCredentials: true }).pipe(
      tap((response) => this.persistAuthResponse(response)),
      catchError((error) => throwError(() => this.normalizeError(error)))
    );
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${API_BASE_URL}/logout`, {}, { withCredentials: true }).pipe(
      tap(() => this.clearSession()),
      catchError((error) => {
        this.clearSession();
        return throwError(() => this.normalizeError(error));
      })
    );
  }

  restoreSession(): Observable<boolean> {
    const stored = this.stateSignal();
    if (stored.accessToken || stored.sessionId) {
      return this.me().pipe(
        map(() => true),
        catchError(() => of(false))
      );
    }

    return this.me().pipe(
      map(() => true),
      catchError(() => of(false))
    );
  }

  getAccessToken(): string | null {
    return this.stateSignal().accessToken;
  }

  private persistAuthResponse(response: AuthResponse): void {
    this.stateSignal.set({
      accessToken: response.accessToken,
      refreshToken: response.refreshToken,
      sessionId: response.sessionId ?? null,
      username: response.username,
      roles: response.roles ?? [],
      authenticated: true
    });
    this.saveState();
  }

  private restoreFromStorage(): void {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return;
    }

    try {
      const parsed = JSON.parse(raw) as AuthState;
      this.stateSignal.set({
        accessToken: parsed.accessToken ?? null,
        refreshToken: parsed.refreshToken ?? null,
        sessionId: parsed.sessionId ?? null,
        username: parsed.username ?? null,
        roles: parsed.roles ?? [],
        authenticated: Boolean(parsed.accessToken || parsed.sessionId)
      });
    } catch {
      this.clearSession();
    }
  }

  private saveState(): void {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(this.stateSignal()));
  }

  private clearSession(): void {
    this.stateSignal.set({
      accessToken: null,
      refreshToken: null,
      sessionId: null,
      username: null,
      roles: [],
      authenticated: false
    });
    localStorage.removeItem(STORAGE_KEY);
  }

  private normalizeError(error: unknown): Error {
    if (typeof error === 'object' && error !== null && 'error' in error) {
      const maybeError = error as { error?: { message?: string } | string; message?: string };
      if (typeof maybeError.error === 'string' && maybeError.error.trim()) {
        return new Error(maybeError.error);
      }
      if (maybeError.error && typeof maybeError.error === 'object' && typeof maybeError.error.message === 'string') {
        return new Error(maybeError.error.message);
      }
      if (typeof maybeError.message === 'string' && maybeError.message.trim()) {
        return new Error(maybeError.message);
      }
    }

    if (error instanceof Error) {
      return error;
    }

    return new Error('Request failed.');
  }
}
