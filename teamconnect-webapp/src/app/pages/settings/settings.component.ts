import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  LucideBookmark,
  LucideContactRound,
  LucideMessagesSquare,
  LucideSettings,
  LucideUsersRound,
} from '@lucide/angular';
import {
  PresenceService,
  PresenceStatus,
} from '../../presence/presence.service';
import { SessionService } from '../../auth';
import {
  DirectChatService,
  EmployeeProfile,
} from '../../features/direct-chat/direct-chat.service';

@Component({
  selector: 'app-settings',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    LucideBookmark,
    LucideContactRound,
    LucideMessagesSquare,
    LucideSettings,
    LucideUsersRound,
  ],
  templateUrl: './settings.component.html',
  styleUrl: './settings.component.css',
})
export class SettingsComponent {
  private readonly api = inject(DirectChatService);
  readonly presence = inject(PresenceService);
  readonly session = inject(SessionService);

  readonly navItems = ['Chats', 'Groups', 'People', 'Saved'] as const;
  readonly statusOptions: { value: PresenceStatus; label: string }[] = [
    { value: 'available', label: 'Available' },
    { value: 'away', label: 'Away' },
    { value: 'appear-away', label: 'Appear away' },
    { value: 'offline', label: 'Offline' },
    { value: 'out-of-office', label: 'Out of office' },
  ];

  tab = signal<'General' | 'Profile'>('General');
  showLastSeen = signal(true);
  messageNotifications = signal(true);
  automaticReply = signal(false);
  replyFrom = '2026-12-24';
  replyTo = '2027-01-02';
  readonly maxReplyLength = 150;
  replyMessage = '';
  profileImage = signal('');
  savedMessage = signal('');

  me = signal<EmployeeProfile | null>(null);
  peopleLoading = signal(false);
  peopleError = signal('');

  readonly currentEmployeeId = this.employeeIdFromToken();

  constructor() {
    this.presence.load();
    this.loadPeople();
  }

  loadPeople() {
    if (!this.currentEmployeeId) {
      this.peopleError.set('Could not read your employee ID.');
      return;
    }
    this.peopleLoading.set(true);
    this.peopleError.set('');
    this.api.employeeProfile(this.currentEmployeeId).subscribe({
      next: (profile) => {
        this.me.set(profile);
        this.peopleLoading.set(false);
      },
      error: () => {
        this.peopleError.set('Could not load your profile.');
        this.peopleLoading.set(false);
      },
    });
  }

  replyEnabled(): boolean {
    return this.automaticReply() || this.presence.status() === 'out-of-office';
  }

  chooseStatus(status: PresenceStatus) {
    const isOutOfOffice = status === 'out-of-office';
    this.automaticReply.set(isOutOfOffice);
    this.updateAvailability(status, 'Availability updated.');
  }

  toggleAutomaticReply(enabled: boolean) {
    this.automaticReply.set(enabled);
    if (!enabled && this.presence.status() === 'out-of-office') {
      this.chooseStatus('available');
    }
  }

  saveGeneral() {
    if (!this.replyEnabled()) {
      this.savedMessage.set('Settings saved.');
      return;
    }
    if (!this.replyMessage.trim()) {
      this.savedMessage.set('Enter an out of office message.');
      return;
    }
    if (this.replyMessage.trim().length > this.maxReplyLength) {
      this.savedMessage.set(
        `Keep the message to ${this.maxReplyLength} characters or fewer.`,
      );
      return;
    }
    this.updateAvailability('out-of-office', 'Out of office message saved.');
  }

  onImageSelected(event: Event) {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (file) this.profileImage.set(URL.createObjectURL(file));
  }

  saveProfile() {
    this.savedMessage.set(
      'Profile changes are ready to connect to the profile update endpoint.',
    );
  }

  private updateAvailability(status: PresenceStatus, successText: string) {
    // Send the message only for out of office, and never send a blank one.
    const message =
      status === 'out-of-office'
        ? this.replyMessage.trim() || undefined
        : undefined;

    this.presence.setStatus(status, message).subscribe({
      next: () => this.savedMessage.set(successText),
      error: () =>
        this.savedMessage.set(
          'Could not update availability. Please try again.',
        ),
    });
  }

  private employeeIdFromToken(): number {
    try {
      const payload = this.session.token?.split('.')[1];
      if (!payload) return 0;
      const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
      const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
      return Number(JSON.parse(atob(padded)).sub || 0);
    } catch {
      return 0;
    }
  }
}
