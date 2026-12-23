import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface UserMe {
  id: string;
  email: string;
  name: string;
  avatarUrl: string | null;
  role: string;
  googleConnected: boolean;
}

const TOKEN_STORAGE_KEY = 'calendar_sync_jwt';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  readonly currentUser = signal<UserMe | null>(null);

  getToken(): string | null {
    return localStorage.getItem(TOKEN_STORAGE_KEY);
  }

  setToken(token: string): void {
    localStorage.setItem(TOKEN_STORAGE_KEY, token);
  }

  isAuthenticated(): boolean {
    return !!this.getToken();
  }

  loginWithGoogle(): void {
    window.location.href = `${environment.apiUrl}/oauth2/authorization/google`;
  }

  loadMe(): Observable<UserMe> {
    return this.http
      .get<UserMe>(`${environment.apiUrl}/api/auth/me`)
      .pipe(tap((user) => this.currentUser.set(user)));
  }

  logout(): void {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    this.currentUser.set(null);
  }
}
