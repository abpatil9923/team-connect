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
import { environment } from '../../../environments/environment';
import {
  PresenceService,
  PresenceStatus,
} from '../../presence/presence.service';
import { SessionService } from '../../auth';
import {
  DirectChatService,
  EmployeeProfile,
} from '../../features/direct-chat/direct-chat.service';

import { AuthSrcDirective } from '../../shared/auth-src.directive';

@Component({
  selector: 'app-settings',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    LucideBookmark,
    AuthSrcDirective,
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
  readonly profileFields = [
    { key: 'firstName', label: 'First name' },
    { key: 'lastName', label: 'Last name' },
    { key: 'employeeId', label: 'Employee ID' },
    { key: 'designation', label: 'Designation' },
  ] as const;
  // Empty for now. Later, for example: ['designation']
  readonly editableFields: string[] = [];

  tab = signal<'General' | 'Profile'>('General');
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
  saving = signal(false);
  draft: Record<string, string> = {};
  selectedFile: File | null = null;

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
        this.applyProfile(profile);
        // Don't overwrite anything already typed.
        if (!this.replyMessage) {
          this.replyMessage = profile.availabilityMessage ?? '';
        }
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
    this.automaticReply.set(status === 'out-of-office');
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
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) {
      this.savedMessage.set('Image must be 2 MB or smaller.');
      return;
    }
    this.selectedFile = file;
    this.profileImage.set(URL.createObjectURL(file));
  }

  saveProfile() {
    if (!this.selectedFile && !this.editableFields.length) {
      this.savedMessage.set('No changes to save.');
      return;
    }
    const changes = Object.fromEntries(
      this.editableFields.map((key) => [key, this.draft[key]]),
    );

    this.saving.set(true);
    this.api
      .updateEmployeeProfile(this.currentEmployeeId, changes, this.selectedFile)
      .subscribe({
        next: (profile) => {
          this.applyProfile(profile);
          this.selectedFile = null;
          this.profileImage.set('');
          this.saving.set(false);
          this.savedMessage.set('Profile saved.');
        },
        error: () => {
          this.saving.set(false);
          this.savedMessage.set('Could not save your profile.');
        },
      });
  }

  private applyProfile(profile: EmployeeProfile) {
    this.me.set(profile);
    this.draft = Object.fromEntries(
      this.profileFields.map((f) => [f.key, String(profile[f.key] ?? '')]),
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

  openPhoto(
    box: HTMLElement,
    big: HTMLImageElement,
    viewer: HTMLDialogElement,
  ) {
    const src = box.querySelector('img')?.getAttribute('src');
    if (!src) return;
    big.src = src;
    viewer.showModal();
  }
}
