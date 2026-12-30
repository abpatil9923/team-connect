import { PresenceStatus } from './presence.service';
// Statuses the user picks on purpose stay visible even when online is false.
const MANUAL: Record<string, PresenceStatus> = {
  AWAY: 'away',
  APPEAR_AWAY: 'appear-away',
  OUT_OF_OFFICE: 'out-of-office',
};

export const PRESENCE_LABELS: Record<PresenceStatus, string> = {
  available: 'Available',
  away: 'Away',
  'appear-away': 'Appear away',
  'out-of-office': 'Out of office',
  offline: 'Offline',
};

export function presenceClass(status: string, online: boolean): PresenceStatus {
  if (MANUAL[status]) return MANUAL[status];
  return status === 'AVAILABLE' && online ? 'available' : 'offline';
}

export function presenceLabel(status: string, online: boolean): string {
  return PRESENCE_LABELS[presenceClass(status, online)];
}
