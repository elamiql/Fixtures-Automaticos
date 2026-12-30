import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface FixtureSummary {
  key: string;
  name: string;
  seasonLabel: string;
  category: string;
  provider: string;
  synced: boolean;
  googleCalendarId: string | null;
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

export interface DeleteCalendarReport {
  fixtureKey: string;
  fixtureName: string;
  deletedGoogleCalendarId: string | null;
  deleted: boolean;
}

@Injectable({ providedIn: 'root' })
export class SyncService {
  private readonly http = inject(HttpClient);

  getFixtures(): Observable<FixtureSummary[]> {
    return this.http.get<FixtureSummary[]>(`${environment.apiUrl}/api/fixtures`);
  }

  syncFixture(fixtureKey: string): Observable<SyncReport> {
    return this.http.post<SyncReport>(`${environment.apiUrl}/api/sync/${fixtureKey}`, {});
  }

  syncAll(): Observable<SyncReport[]> {
    return this.http.post<SyncReport[]>(`${environment.apiUrl}/api/sync/all`, {});
  }

  deleteCalendar(fixtureKey: string): Observable<DeleteCalendarReport> {
    return this.http.delete<DeleteCalendarReport>(`${environment.apiUrl}/api/sync/${fixtureKey}`);
  }
}
