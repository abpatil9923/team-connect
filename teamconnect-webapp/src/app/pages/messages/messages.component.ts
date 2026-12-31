import {
  afterNextRender,
  Component,
  computed,
  effect,
  ElementRef,
  inject,
  Injector,
  OnDestroy,
  signal,
  viewChild,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  LucideArrowLeft,
  LucideChevronDown,
  LucideBookmark,
  LucidePaperclip,
  LucidePin,
  LucideTrash2,
  LucideX,
  LucideContactRound,
  LucideCheck,
  LucideClock3,
  LucideMoon,
  LucideBriefcaseBusiness,
  LucideCircleX,
  LucideEllipsis,
  LucideMessagesSquare,
  LucideSearch,
  LucideSend,
  LucideSettings,
  LucideUserRound,
  LucideUsersRound,
} from '@lucide/angular';
import { SessionService } from '../../auth';
import { PresenceService } from '../../presence/presence.service';
import { ChatWebSocketService } from '../../core/websocket/chat-websocket.service';
import {
  Conversation,
  DirectoryPerson,
  DirectChatService,
  EmployeeProfile,
  PinEvent,
  PinnedMessage,
  PresenceEvent,
} from '../../features/direct-chat/direct-chat.service';
import { ChatMessage } from '../../features/messages/message.model';
import { presenceClass, presenceLabel } from '../../presence/presence-status';
import { AuthSrcDirective } from '../../shared/auth-src.directive';
type ProfileWithMessage = EmployeeProfile & {
  availabilityMessage?: string | null;
};

@Component({
  selector: 'app-messages',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    DatePipe,
    LucideArrowLeft,
    LucideChevronDown,
    LucideBookmark,
    LucidePaperclip,
    LucidePin,
    LucideTrash2,
    LucideX,
    LucideContactRound,
    LucideCheck,
    LucideClock3,
    LucideMoon,
    LucideBriefcaseBusiness,
    LucideCircleX,
    LucideEllipsis,
    LucideMessagesSquare,
    LucideSearch,
    LucideSend,
    LucideSettings,
    LucideUserRound,
    LucideUsersRound,
    AuthSrcDirective,
  ],
  templateUrl: './messages.component.html',
  styleUrl: './messages.component.css',
})
export class MessagesComponent implements OnDestroy {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private api = inject(DirectChatService);
  private injector = inject(Injector);
  ws = inject(ChatWebSocketService);
  session = inject(SessionService);
  presence = inject(PresenceService);

  readonly profileStatus = computed(() => this.presence.status());
  profileStatusLabel() {
    const labels: Record<string, string> = {
      available: 'Available',
      away: 'Away',
      'appear-away': 'Appear away',
      'out-of-office': 'Out of office',
      offline: 'Offline',
    };
    return labels[this.profileStatus()] || 'Offline';
  }
  availabilityLabel(status: string, online: boolean) {
    return status === 'OUT_OF_OFFICE'
      ? 'Out of office'
      : presenceLabel(status, online);
  }
  availabilityClass(status: string, online: boolean) {
    return status === 'OUT_OF_OFFICE'
      ? 'out-of-office'
      : presenceClass(status, online);
  }
  conversations = signal<Conversation[]>([]);
  people = signal<DirectoryPerson[]>([]);
  section = signal<'Chats' | 'Groups' | 'People' | 'Saved'>(
    this.sectionFromRoute(),
  );
  mobileView = signal<'list' | 'chat'>('chat');
  readonly navItems = ['Chats', 'Groups', 'People', 'Saved'] as const;
  active = signal<Conversation | null>(null);
  messages = signal<ChatMessage[]>([]);
  pinnedMessages = signal<PinnedMessage[]>([]);
  selectingMessages = signal(false);
  selectedMessageIds = signal<number[]>([]);
  openActionMenu = signal<string | null>(null);
  chatSectionsExpanded = signal({ pinned: true, direct: true });
  draft = signal('');
  peopleLoading = signal(false);
  peopleError = signal('');
  profileCard = signal<ProfileWithMessage | null>(null);
  oooMessage = signal('');
  oooPartnerId = computed(() => {
    const chat = this.active();
    return chat?.availabilityStatus === 'OUT_OF_OFFICE'
      ? chat.employeeId
      : null;
  });
  profileLoading = signal(false);
  profileError = signal('');
  profilePosition = signal({ top: 0, left: 0 });
  typing = signal(false);
  loading = signal(false);
  hasOlder = signal(false);
  filter = signal('');
  conversationError = signal('');
  messageError = signal('');
  pendingFiles = signal<
    Array<{
      file: File;
      attachmentId?: number;
      uploading: boolean;
      error?: string;
    }>
  >([]);
  sending = signal(false);
  me = signal<EmployeeProfile | null>(null);
  highlightedId = signal<number | null>(null);
  private highlightTimer?: number;
  private messageList = viewChild<ElementRef<HTMLElement>>('messageList');
  private messageSubs = new Map<number, () => void>();
  private pollTimer?: number;
  private lastSyncedConnection = 0;
  private stopTyping?: () => void;
  private stopPins?: () => void;
  private stopPresence?: () => void;
  private directoryTimer?: number;
  private typingTimer?: number;
  private lastTypingAt = 0;
  readonly currentEmployeeId = this.employeeIdFromToken();
  filtered = computed(() => {
    const text = this.filter().trim().toLowerCase();
    return this.conversations().filter(
      (c) =>
        !text || `${c.firstName} ${c.lastName}`.toLowerCase().includes(text),
    );
  });
  pinnedConversations = computed(() =>
    this.filtered().filter((chat) => chat.pinned),
  );
  unpinnedConversations = computed(() =>
    this.filtered().filter((chat) => !chat.pinned),
  );

  // Profile photo URL per employee, loaded once
  photoUrls = signal<Record<number, string | null | undefined>>({});
  private requestedPhotos = new Set<number>();

  private loadPhoto(employeeId: number) {
    if (this.requestedPhotos.has(employeeId)) return;
    this.requestedPhotos.add(employeeId);
    this.api.employeeProfile(employeeId).subscribe({
      next: (profile) =>
        this.photoUrls.update((map) => ({
          ...map,
          [employeeId]: profile.profileImageUrl,
        })),
      error: () => this.requestedPhotos.delete(employeeId),
    });
  }

  avatarColor(id: number) {
    const colors = [
      '#6541a5',
      '#0f766e',
      '#b45309',
      '#be185d',
      '#1d4ed8',
      '#15803d',
      '#b91c1c',
      '#475569',
    ];
    return colors[id % colors.length];
  }

  private isNearBottom() {
    const el = this.messageList()?.nativeElement;
    return !el || el.scrollHeight - el.scrollTop - el.clientHeight < 120;
  }

  private scrollToLatest() {
    afterNextRender(
      () => {
        const el = this.messageList()?.nativeElement;
        if (el) el.scrollTop = el.scrollHeight;
      },
      { injector: this.injector },
    );
  }

  private watchConversation(id: number) {
    if (this.messageSubs.has(id)) return;
    const stop = this.ws.subscribe<{ type: string; message: ChatMessage }>(
      `/topic/conversation/${id}`,
      (event) => this.onConversationEvent(id, event),
    );
    this.messageSubs.set(id, stop);
  }

  private onConversationEvent(
    id: number,
    event: { type: string; message: ChatMessage },
  ) {
    const isOpen = this.active()?.conversationId === id;
    const incoming = event.message.senderId !== this.currentEmployeeId;

    if (isOpen && event.type === 'MESSAGE_DELETED') {
      this.messages.update((rows) =>
        rows.map((m) =>
          m.messageId === event.message.messageId ? event.message : m,
        ),
      );
      this.selectedMessageIds.update((ids) =>
        ids.filter((x) => x !== event.message.messageId),
      );
      this.loadPins(id);
    }

    if (isOpen && event.type === 'MESSAGE') {
      const follow = !incoming || this.isNearBottom();
      this.messages.update((rows) =>
        rows.some(
          (m) =>
            m.messageId === event.message.messageId ||
            (m.clientId && m.clientId === event.message.clientId),
        )
          ? rows
          : [...rows, event.message],
      );
      if (follow) this.scrollToLatest();
      if (incoming) {
        this.api.read(event.message.messageId).subscribe(() => this.refresh());
        return;
      }
    }
    this.refresh();
  }

  toggleActionMenu(
    type: 'conversation' | 'message',
    id: number,
    event: MouseEvent,
  ) {
    event.stopPropagation();
    const key = `${type}-${id}`;
    if (this.openActionMenu() === key) {
      this.closeActionMenu(true);
      return;
    }
    this.openActionMenu.set(key);
    this.actionMenuTrigger = event.currentTarget as HTMLButtonElement;
    const row = this.actionMenuTrigger.closest('.conversation-row, .message');
    queueMicrotask(() =>
      row
        ?.querySelector<HTMLElement>('.action-menu [role="menuitem"]')
        ?.focus(),
    );
  }
  private actionMenuTrigger: HTMLButtonElement | null = null;
  closeActionMenu(restoreFocus = false) {
    this.openActionMenu.set(null);
    if (restoreFocus)
      queueMicrotask(
        () =>
          this.actionMenuTrigger?.isConnected && this.actionMenuTrigger.focus(),
      );
  }
  dismissActionMenu(event: MouseEvent) {
    const target = event.target as HTMLElement | null;
    if (!target?.closest('.action-menu, .menu-trigger')) this.closeActionMenu();
    if (!target?.closest('.profile-card, .profile-trigger'))
      this.closeProfile();
  }
  openProfile(employeeId: number, event: MouseEvent | KeyboardEvent) {
    event.stopPropagation();
    const trigger = event.currentTarget as HTMLElement;
    const bounds = trigger.getBoundingClientRect();
    const width = 320;
    const left = Math.max(
      12,
      Math.min(bounds.left, window.innerWidth - width - 12),
    );
    const top = Math.max(
      12,
      Math.min(bounds.bottom + 8, window.innerHeight - 420),
    );
    this.profilePosition.set({ top, left });
    this.profileCard.set(null);
    this.profileError.set('');
    this.profileLoading.set(true);
    this.api.employeeProfile(employeeId).subscribe({
      next: (profile) => {
        this.profileCard.set(profile);
        this.profileLoading.set(false);
      },
      error: () => {
        this.profileError.set('Could not load this profile.');
        this.profileLoading.set(false);
      },
    });
  }
  closeProfile() {
    this.profileCard.set(null);
    this.profileLoading.set(false);
    this.profileError.set('');
  }
  profileStatusText(profile: EmployeeProfile) {
    return this.availabilityLabel(profile.availabilityStatus, profile.online);
  }
  profileStatusClass(profile: EmployeeProfile) {
    if (profile.availabilityStatus === 'OUT_OF_OFFICE') return 'out-of-office';
    if (!profile.online || profile.availabilityStatus === 'OFFLINE')
      return 'offline';
    const classes: Record<string, string> = {
      AVAILABLE: 'available',
      AWAY: 'away',
      APPEAR_AWAY: 'appear-away',
      OUT_OF_OFFICE: 'out-of-office',
    };
    return classes[profile.availabilityStatus] || 'offline';
  }
  private loadOooMessage(employeeId: number) {
    this.api.employeeProfile(employeeId).subscribe({
      next: (profile: ProfileWithMessage) => {
        if (this.oooPartnerId() !== employeeId) return;
        this.oooMessage.set(profile.availabilityMessage?.trim() || '');
      },
      error: () => this.oooMessage.set(''),
    });
  }
  onProfileKeydown(event: KeyboardEvent, employeeId: number) {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.openProfile(employeeId, event);
    }
  }
  handleMenuKeydown(event: KeyboardEvent) {
    const menu = event.currentTarget as HTMLElement;
    const items = Array.from(
      menu.querySelectorAll<HTMLElement>('[role="menuitem"]'),
    );
    const current = items.indexOf(document.activeElement as HTMLElement);
    if (event.key === 'Escape') {
      event.preventDefault();
      this.closeActionMenu(true);
    } else if (
      items.length &&
      (event.key === 'ArrowDown' ||
        event.key === 'ArrowUp' ||
        event.key === 'Home' ||
        event.key === 'End')
    ) {
      event.preventDefault();
      const next =
        event.key === 'Home'
          ? 0
          : event.key === 'End'
            ? items.length - 1
            : (current + (event.key === 'ArrowDown' ? 1 : items.length - 1)) %
              items.length;
      items[next].focus();
    }
  }
  selectMessageForDeletion(message: ChatMessage) {
    if (message.senderId !== this.currentEmployeeId || message.deleted) return;
    this.selectingMessages.set(true);
    this.toggleMessageSelection(message.messageId);
    this.closeActionMenu(true);
  }
  toggleChatSection(
    section: keyof ReturnType<typeof this.chatSectionsExpanded>,
  ) {
    this.chatSectionsExpanded.update((current) => ({
      ...current,
      [section]: !current[section],
    }));
  }

  constructor() {
    this.ws.connect();
    this.presence.load();
    this.stopPresence = this.ws.subscribe<{
      employeeId: number;
      online: boolean;
      availabilityStatus: string;
    }>('/topic/presence', (event: PresenceEvent) => {
      this.conversations.update((rows) =>
        rows.map((row) =>
          row.employeeId === event.employeeId
            ? {
                ...row,
                online: event.online,
                availabilityStatus: event.availabilityStatus,
              }
            : row,
        ),
      );
      this.active.update((chat) =>
        chat?.employeeId === event.employeeId
          ? {
              ...chat,
              online: event.online,
              availabilityStatus: event.availabilityStatus,
            }
          : chat,
      );
      this.profileCard.update((profile) =>
        profile?.employeeId === event.employeeId
          ? {
              ...profile,
              online: event.online,
              availabilityStatus: event.availabilityStatus,
              lastSeenAt: event.online
                ? profile.lastSeenAt
                : new Date().toISOString(),
            }
          : profile,
      );
      if (event.employeeId === this.oooPartnerId()) {
        this.loadOooMessage(event.employeeId);
      }
      if (
        event.availabilityStatus === 'OUT_OF_OFFICE' &&
        this.profileCard()?.employeeId === event.employeeId
      ) {
        this.api
          .employeeProfile(event.employeeId)
          .subscribe((profile) =>
            this.profileCard.update((card) =>
              card?.employeeId === profile.employeeId ? profile : card,
            ),
          );
      }
    });
    this.refresh(this.section() === 'Saved');
    if (this.section() === 'People') this.loadPeople();
    // picks up conversations started by someone new
    this.pollTimer = window.setInterval(() => this.refresh(), 30000);
    this.api
      .employeeProfile(this.currentEmployeeId)
      .subscribe((profile) => this.me.set(profile));
    effect(() => {
      const version = this.ws.connectionVersion();
      const chat = this.active();
      if (!chat || version === 0 || version === this.lastSyncedConnection)
        return;
      this.lastSyncedConnection = version;
      this.refresh();
      this.syncLatest(chat);
    });
    effect(() => {
      const id = this.oooPartnerId();
      untracked(() => {
        this.oooMessage.set('');
        if (id !== null) this.loadOooMessage(id);
      });
    });
    effect(() => {
      const active = this.active();
      const ids = [...this.conversations(), ...this.people()].map(
        (row) => row.employeeId,
      );
      if (active) ids.push(active.employeeId);
      untracked(() => ids.forEach((id) => this.loadPhoto(id)));
    });
  }
  private employeeIdFromToken() {
    try {
      const payload = this.session.token?.split('.')[1];
      if (!payload) return 0;
      const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
      return Number(
        JSON.parse(
          atob(normalized + '='.repeat((4 - (normalized.length % 4)) % 4)),
        ).sub || 0,
      );
    } catch {
      return 0;
    }
  }
  refresh(savedOnly = this.section() === 'Saved') {
    this.conversationError.set('');
    this.api.conversations(savedOnly).subscribe({
      next: (rows) => {
        this.conversations.set(rows);
        rows.forEach((row) => this.watchConversation(row.conversationId));
        const current = this.active();
        if (current) {
          const updated = rows.find(
            (row) => row.conversationId === current.conversationId,
          );
          if (updated) this.active.set(updated);
        }
        if (
          this.section() === 'Saved' &&
          current &&
          !rows.some((r) => r.conversationId === current.conversationId)
        )
          this.active.set(null);
        if (!this.active() && rows.length > 0 && this.section() === 'Chats')
          this.select(rows[0]);
      },
      error: () =>
        this.conversationError.set(
          'Could not load conversations. Please try again.',
        ),
    });
  }
  setSection(section: (typeof this.navItems)[number]) {
    this.section.set(section);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { section },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
    this.mobileView.set('list');
    this.filter.set('');
    if (section === 'People') this.loadPeople();
    if (section === 'Chats' || section === 'Saved')
      this.refresh(section === 'Saved');
  }
  private sectionFromRoute(): 'Chats' | 'Groups' | 'People' | 'Saved' {
    const requested = this.route.snapshot.queryParamMap.get('section');
    return requested === 'Groups' ||
      requested === 'People' ||
      requested === 'Saved'
      ? requested
      : 'Chats';
  }
  onFilterChanged(query: string) {
    this.filter.set(query);
    if (this.section() !== 'People') return;
    window.clearTimeout(this.directoryTimer);
    this.directoryTimer = window.setTimeout(() => this.loadPeople(query), 250);
  }
  loadPeople(query = this.filter()) {
    this.peopleLoading.set(true);
    this.peopleError.set('');
    this.api.people(query).subscribe({
      next: (people) => {
        this.people.set(people);
        this.peopleLoading.set(false);
      },
      error: () => {
        this.peopleError.set('Could not load people. Please try again.');
        this.peopleLoading.set(false);
      },
    });
  }
  openPerson(person: DirectoryPerson) {
    this.conversationError.set('');
    this.api.open(person.employeeId).subscribe({
      next: (chat) => {
        this.section.set('Chats');
        void this.router.navigate([], {
          relativeTo: this.route,
          queryParams: { section: 'Chats' },
          queryParamsHandling: 'merge',
          replaceUrl: true,
        });
        this.refresh();
        this.select(chat);
      },
      error: () =>
        this.conversationError.set(
          `Could not start a chat with ${person.firstName}. Please try again.`,
        ),
    });
  }
  select(chat: Conversation) {
    const wasSavedView = this.section() === 'Saved';
    this.section.set('Chats');
    this.mobileView.set('chat');
    this.stopTyping?.();
    this.stopPins?.();
    this.active.set(chat);
    this.watchConversation(chat.conversationId);
    this.selectingMessages.set(false);
    this.selectedMessageIds.set([]);
    if (wasSavedView) this.refresh(false);
    this.messages.set([]);
    this.loading.set(true);
    this.messageError.set('');
    this.loadPins(chat.conversationId);
    this.api.history(chat.conversationId).subscribe({
      next: (page) => {
        if (this.active()?.conversationId !== chat.conversationId) return;
        const items = [...page.items].reverse();
        this.messages.set(items);
        this.loading.set(false);
        this.hasOlder.set(page.nextBefore !== null);
        this.scrollToLatest();
        const lastIncoming = [...items]
          .reverse()
          .find((m) => m.senderId !== this.currentEmployeeId);
        if (lastIncoming)
          this.api
            .read(lastIncoming.messageId)
            .subscribe({ next: () => this.refresh() });
      },
      error: () => {
        if (this.active()?.conversationId !== chat.conversationId) return;
        this.loading.set(false);
        this.messageError.set(
          'Could not load message history. Please try again.',
        );
      },
    });
    this.stopTyping = this.ws.subscribe<{ employeeId: number }>(
      `/topic/conversation/${chat.conversationId}/typing`,
      (event) => {
        if (event.employeeId === this.currentEmployeeId) return;
        this.typing.set(true);
        window.clearTimeout(this.typingTimer);
        this.typingTimer = window.setTimeout(
          () => this.typing.set(false),
          5000,
        );
      },
    );
    this.stopPins = this.ws.subscribe<PinEvent>(
      `/topic/conversation/${chat.conversationId}/pins`,
      (event) => {
        if (event.pinned) this.loadPins(chat.conversationId);
        else
          this.pinnedMessages.update((rows) =>
            rows.filter((pin) => pin.messageId !== event.messageId),
          );
      },
    );
  }
  async jumpToMessage(messageId: number) {
    const chat = this.active();
    if (!chat || this.loading()) return;
    const isOpen = () => this.active()?.conversationId === chat.conversationId;
    const found = () => this.messages().some((m) => m.messageId === messageId);
    this.messageError.set('');
    this.loading.set(true);
    try {
      // the pinned message may be older than what is loaded so far
      while (!found() && this.hasOlder() && this.messages().length) {
        const page = await firstValueFrom(
          this.api.history(chat.conversationId, this.messages()[0].messageId),
        );
        if (!isOpen()) return;
        this.messages.update((rows) => [...[...page.items].reverse(), ...rows]);
        this.hasOlder.set(page.nextBefore !== null && page.items.length > 0);
      }
    } catch {
      if (isOpen()) this.messageError.set('Could not load the pinned message.');
      return;
    } finally {
      if (isOpen()) this.loading.set(false);
    }
    if (!found()) {
      this.messageError.set('This pinned message is no longer available.');
      return;
    }
    window.clearTimeout(this.highlightTimer);
    this.highlightedId.set(messageId);
    this.highlightTimer = window.setTimeout(
      () => this.highlightedId.set(null),
      2000,
    );
    afterNextRender(
      () => {
        const list = this.messageList()?.nativeElement;
        const target = list?.querySelector<HTMLElement>(
          `[data-message-id="${messageId}"]`,
        );
        if (!list || !target) return;
        const offset =
          target.getBoundingClientRect().top - list.getBoundingClientRect().top;
        list.scrollTo({
          top:
            list.scrollTop +
            offset -
            (list.clientHeight - target.offsetHeight) / 2,
          behavior: 'smooth',
        });
      },
      { injector: this.injector },
    );
  }
  private loadPins(conversationId: number) {
    this.api.pinnedMessages(conversationId).subscribe({
      next: (rows) => {
        if (this.active()?.conversationId === conversationId) {
          const follow = this.isNearBottom();
          this.pinnedMessages.set(rows);
          if (follow) this.scrollToLatest();
        }
      },
      error: () => this.messageError.set('Could not load pinned messages.'),
    });
  }
  isPinned(messageId: number) {
    return this.pinnedMessages().some((pin) => pin.messageId === messageId);
  }
  togglePin(message: ChatMessage) {
    const chat = this.active();
    if (!chat) return;
    const update = () => this.loadPins(chat.conversationId);
    const failed = () =>
      this.messageError.set('Could not update pinned message.');
    if (this.isPinned(message.messageId)) {
      this.api
        .unpinMessage(chat.conversationId, message.messageId)
        .subscribe({ next: update, error: failed });
    } else {
      this.api
        .pinMessage(chat.conversationId, message.messageId)
        .subscribe({ next: update, error: failed });
    }
  }
  toggleSaved(chat: Conversation) {
    this.api.setSaved(chat.conversationId, !chat.saved).subscribe({
      next: () => {
        this.conversations.update((rows) =>
          rows.map((row) =>
            row.conversationId === chat.conversationId
              ? { ...row, saved: !chat.saved }
              : row,
          ),
        );
        if (this.section() === 'Saved' && chat.saved) this.refresh(true);
      },
      error: () =>
        this.conversationError.set(
          'Could not update saved conversation. Please try again.',
        ),
    });
  }
  toggleConversationPin(chat: Conversation) {
    this.api
      .setConversationPinned(chat.conversationId, !chat.pinned)
      .subscribe({
        next: () =>
          this.conversations.update((rows) =>
            rows
              .map((row) =>
                row.conversationId === chat.conversationId
                  ? { ...row, pinned: !chat.pinned }
                  : row,
              )
              .sort(
                (a, b) =>
                  Number(b.pinned) - Number(a.pinned) ||
                  Date.parse(b.updatedAt) - Date.parse(a.updatedAt),
              ),
          ),
        error: () =>
          this.conversationError.set('Could not update pinned conversation.'),
      });
  }
  deleteConversation(chat: Conversation) {
    if (
      !window.confirm(
        `Delete the conversation with ${chat.firstName} ${chat.lastName} from your list?`,
      )
    )
      return;
    this.closeActionMenu();
    this.api.deleteConversation(chat.conversationId).subscribe({
      next: () => {
        this.messageSubs.get(chat.conversationId)?.();
        this.messageSubs.delete(chat.conversationId);
        if (this.active()?.conversationId === chat.conversationId) {
          this.active.set(null);
          this.messages.set([]);
          this.pinnedMessages.set([]);
          this.stopTyping?.();
          this.stopPins?.();
        }
        this.refresh(this.section() === 'Saved');
      },
      error: () =>
        this.conversationError.set('Could not delete this conversation.'),
    });
  }
  toggleMessageSelection(messageId: number) {
    this.selectedMessageIds.update((ids) =>
      ids.includes(messageId)
        ? ids.filter((id) => id !== messageId)
        : [...ids, messageId],
    );
  }
  cancelMessageSelection() {
    this.selectedMessageIds.set([]);
    this.selectingMessages.set(false);
  }
  deleteSelectedMessages() {
    const chat = this.active(),
      ids = this.selectedMessageIds();
    if (
      !chat ||
      !ids.length ||
      !window.confirm(
        `Delete ${ids.length} selected message${ids.length === 1 ? '' : 's'}?`,
      )
    )
      return;
    this.api.deleteMessages(chat.conversationId, ids).subscribe({
      next: (deleted) => {
        const byId = new Map(
          deleted.map((message) => [message.messageId, message]),
        );
        this.messages.update((rows) =>
          rows.map((message) => byId.get(message.messageId) || message),
        );
        this.cancelMessageSelection();
        this.loadPins(chat.conversationId);
        this.refresh();
      },
      error: () =>
        this.messageError.set('Could not delete the selected messages.'),
    });
  }
  addFiles(files: FileList | null) {
    if (!files) return;
    const additions = Array.from(files).map((file) => ({
      file,
      uploading: false as const,
    }));
    this.pendingFiles.update((rows) => [...rows, ...additions].slice(0, 10));
  }
  removeFile(index: number) {
    this.pendingFiles.update((rows) => rows.filter((_row, i) => i !== index));
  }
  async downloadAttachment(attachment: {
    attachmentId: number;
    originalFilename: string;
  }) {
    try {
      const blob = await firstValueFrom(
        this.api.downloadAttachment(attachment.attachmentId),
      );
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = attachment.originalFilename;
      link.click();
      URL.revokeObjectURL(url);
    } catch {
      this.messageError.set(
        'Could not download this attachment. Please try again.',
      );
    }
  }
  formatBytes(size: number) {
    return size < 1024
      ? `${size} B`
      : size < 1048576
        ? `${(size / 1024).toFixed(1)} KB`
        : `${(size / 1048576).toFixed(1)} MB`;
  }
  private syncLatest(chat: Conversation) {
    this.api.history(chat.conversationId).subscribe({
      next: (page) => {
        if (this.active()?.conversationId !== chat.conversationId) return;
        const latest = [...page.items].reverse();
        this.messages.update((current) => {
          const byId = new Map<number, ChatMessage>();
          [...current, ...latest].forEach((message) =>
            byId.set(message.messageId, message),
          );
          return [...byId.values()].sort((a, b) => a.messageId - b.messageId);
        });
        this.hasOlder.update(
          (hasOlder) => hasOlder || page.nextBefore !== null,
        );
        this.messageError.set('');
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.messageError.set(
          'Could not sync recent messages after reconnecting.',
        );
      },
    });
  }
  loadOlder() {
    const chat = this.active(),
      first = this.messages()[0];
    if (!chat || !first || this.loading()) return;
    this.loading.set(true);
    this.api.history(chat.conversationId, first.messageId).subscribe({
      next: (page) => {
        const el = this.messageList()?.nativeElement;
        const height = el?.scrollHeight ?? 0;
        const top = el?.scrollTop ?? 0;
        this.messages.update((rows) => [...page.items.reverse(), ...rows]);
        this.hasOlder.set(page.nextBefore !== null);
        this.loading.set(false);
        afterNextRender(
          () => {
            if (el) el.scrollTop = top + el.scrollHeight - height;
          },
          { injector: this.injector },
        );
      },
      error: () => {
        this.loading.set(false);
        this.messageError.set(
          'Could not load earlier messages. Please try again.',
        );
      },
    });
  }
  onDraft(value: string) {
    this.draft.set(value);
    const chat = this.active();
    if (chat && Date.now() - this.lastTypingAt > 2000) {
      this.ws.send('/app/message.typing', {
        conversationId: chat.conversationId,
      });
      this.lastTypingAt = Date.now();
    }
  }
  async sendMessage() {
    const chat = this.active(),
      content = this.draft().trim();
    if (
      !chat ||
      (!content && this.pendingFiles().length === 0) ||
      content.length > 4000 ||
      this.sending()
    )
      return;
    this.sending.set(true);
    try {
      const pending = this.pendingFiles();
      for (let i = 0; i < pending.length; i++) {
        if (pending[i].attachmentId) continue;
        this.pendingFiles.update((rows) =>
          rows.map((row, index) =>
            index === i ? { ...row, uploading: true, error: undefined } : row,
          ),
        );
        try {
          const attachment = await firstValueFrom(
            this.api.uploadAttachment(chat.conversationId, pending[i].file),
          );
          this.pendingFiles.update((rows) =>
            rows.map((row, index) =>
              index === i
                ? {
                    ...row,
                    attachmentId: attachment.attachmentId,
                    uploading: false,
                  }
                : row,
            ),
          );
          pending[i] = { ...pending[i], attachmentId: attachment.attachmentId };
        } catch {
          this.pendingFiles.update((rows) =>
            rows.map((row, index) =>
              index === i
                ? { ...row, uploading: false, error: 'Upload failed' }
                : row,
            ),
          );
          this.messageError.set(
            `Could not upload ${pending[i].file.name}. Retry or remove it.`,
          );
          return;
        }
      }
      const ids = pending.flatMap((row) =>
        row.attachmentId ? [row.attachmentId] : [],
      );
      const clientId = crypto.randomUUID();
      const payload = {
        conversationId: chat.conversationId,
        content,
        clientId,
        attachmentIds: ids,
      };
      if (!this.ws.send('/app/message.send', payload)) {
        const message = await firstValueFrom(
          this.api.send(chat.conversationId, content, clientId, ids),
        );
        this.messages.update((rows) =>
          rows.some(
            (m) =>
              m.messageId === message.messageId ||
              m.clientId === message.clientId,
          )
            ? rows
            : [...rows, message],
        );
      }
      this.messageError.set('');
      this.draft.set('');
      this.pendingFiles.set([]);
      this.refresh();
    } catch {
      this.messageError.set('Message could not be sent. Please try again.');
    } finally {
      this.sending.set(false);
    }
  }
  trackMessage(_index: number, message: ChatMessage) {
    return message.messageId || message.clientId;
  }
  ngOnDestroy() {
    this.messageSubs.forEach((stop) => stop());
    window.clearInterval(this.pollTimer);
    this.stopTyping?.();
    this.stopPins?.();
    this.stopPresence?.();
    window.clearTimeout(this.directoryTimer);
    window.clearTimeout(this.typingTimer);
    window.clearTimeout(this.highlightTimer);
    this.ws.disconnect();
  }
}
