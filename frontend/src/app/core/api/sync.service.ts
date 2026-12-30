import { Injectable, NgZone, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface FixtureSummary {
  key: string;
  name: string;
  team: string | null;
  displayName: string;
  seasonLabel: string;
  category: string;
  provider: string;
  colorHex: string;
  synced: boolean;
  googleCalendarId: string | null;
}

export interface SyncProgress {
  fixtureKey: string;
  stage: string;
  processed: number;
  total: number;
  created: number;
  updated: number;
  skipped: number;
  failed: number;
}

export interface SyncReport {
  fixtureKey: string;
  fixtureName: string;
  calendarId: string;
  colorHex: string;
  totalMatches: number;
  created: number;
  updated: number;
  skipped: number;
  failed: number;
  errors: string[];
}

export interface DeleteCalendarReport {
  fixtureKey: string;
  fixtureName: string;
  deletedGoogleCalendarId: string | null;
  deleted: boolean;
}

export type SyncStreamEvent =
  | { type: 'progress'; data: SyncProgress }
  | { type: 'complete'; data: SyncReport };

@Injectable({ providedIn: 'root' })
export class SyncService {
  private readonly http = inject(HttpClient);
  private readonly zone = inject(NgZone);

  getFixtures(): Observable<FixtureSummary[]> {
    return this.http.get<FixtureSummary[]>(`${environment.apiUrl}/api/fixtures`);
  }

  syncFixture(fixtureKey: string): Observable<SyncReport> {
    return this.http.post<SyncReport>(`${environment.apiUrl}/api/sync/${fixtureKey}`, {});
  }

  syncFixtureStream(fixtureKey: string): Observable<SyncStreamEvent> {
    return new Observable<SyncStreamEvent>((observer) => {
      const url = `${environment.apiUrl}/api/sync/${encodeURIComponent(fixtureKey)}/stream`;
      const source = new EventSource(url, { withCredentials: true });
      let finished = false;

      source.addEventListener('progress', (event: MessageEvent) => {
        this.zone.run(() => {
          observer.next({ type: 'progress', data: JSON.parse(event.data) as SyncProgress });
        });
      });

      source.addEventListener('complete', (event: MessageEvent) => {
        finished = true;
        source.close();
        this.zone.run(() => {
          observer.next({ type: 'complete', data: JSON.parse(event.data) as SyncReport });
          observer.complete();
        });
      });

      source.addEventListener('sync-error', (event: MessageEvent) => {
        finished = true;
        source.close();
        this.zone.run(() => {
          const parsed = JSON.parse(event.data) as { error?: string };
          observer.error(new Error(parsed.error ?? 'Error al sincronizar el catálogo.'));
        });
      });

      source.onerror = () => {
        if (!finished) {
          source.close();
          this.zone.run(() => {
            observer.error(new Error('Se perdió la conexión durante la sincronización.'));
          });
        }
      };

      return () => {
        source.close();
      };
    });
  }

  syncAll(): Observable<SyncReport[]> {
    return this.http.post<SyncReport[]>(`${environment.apiUrl}/api/sync/all`, {});
  }

  deleteCalendar(fixtureKey: string): Observable<DeleteCalendarReport> {
    return this.http.delete<DeleteCalendarReport>(`${environment.apiUrl}/api/sync/${fixtureKey}`);
  }
}
