import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface FixtureSummary {
  key: string;
  name: string;
  seasonLabel: string;
  defaultCalendarId: string;
}

export interface SyncReport {
  fixtureKey: string;
  fixtureName: string;
  calendarId: string;
  totalMatches: number;
  created: number;
  updated: number;
  failed: number;
  errors: string[];
}

@Injectable({ providedIn: 'root' })
export class SyncService {
  private readonly http = inject(HttpClient);

  getFixtures(): Observable<FixtureSummary[]> {
    return this.http.get<FixtureSummary[]>(`${environment.apiUrl}/api/fixtures`);
  }

  syncFixture(fixtureKey: string, calendarId?: string): Observable<SyncReport> {
    const body = calendarId?.trim() ? { calendarId: calendarId.trim() } : {};
    return this.http.post<SyncReport>(`${environment.apiUrl}/api/sync/${fixtureKey}`, body);
  }

  syncAll(calendarId?: string): Observable<SyncReport[]> {
    const body = calendarId?.trim() ? { calendarId: calendarId.trim() } : {};
    return this.http.post<SyncReport[]>(`${environment.apiUrl}/api/sync/all`, body);
  }
}
