import { inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs';
import { environment } from '../../environments/environment';

export type PresenceStatus =
  | 'available'
  | 'away'
  | 'appear-away'
  | 'offline'
  | 'out-of-office';
interface AvailabilityResponse {
  status: string;
  online: boolean;
}

@Injectable({ providedIn: 'root' })
export class PresenceService {
  private http = inject(HttpClient);
  private api = `${environment.apiBaseUrl}/api/presence/me`;
  readonly status = signal<PresenceStatus>('available');
  readonly online = signal(false);

  load() {
    this.http
      .get<AvailabilityResponse>(this.api)
      .subscribe({ next: (response) => this.apply(response) });
  }

  setStatus(status: PresenceStatus, message?: string) {
    const apiStatus = status.toUpperCase().replace(/-/g, '_');
    return this.http
      .put<AvailabilityResponse>(this.api, {
        status: apiStatus,
        message: message,
      })
      .pipe(tap((response) => this.apply(response)));
  }

  private apply(response: AvailabilityResponse) {
    this.status.set(
      response.status.toLowerCase().replace(/_/g, '-') as PresenceStatus,
    );
    this.online.set(response.online);
  }
}
