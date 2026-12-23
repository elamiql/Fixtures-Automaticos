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

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  readonly currentUser = signal<UserMe | null>(null);

  loginWithGoogle(): void {
    window.location.href = `${environment.apiUrl}/oauth2/authorization/google`;
  }

  loadMe(): Observable<UserMe> {
    return this.http
      .get<UserMe>(`${environment.apiUrl}/api/auth/me`)
      .pipe(tap((user) => this.currentUser.set(user)));
  }

  logout(): Observable<void> {
    return this.http
      .post<void>(`${environment.apiUrl}/api/auth/logout`, {})
      .pipe(tap(() => this.currentUser.set(null)));
  }
}
