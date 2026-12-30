import { Injectable, signal } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import { SessionService } from '../../auth';
import { environment } from '../../../environments/environment';

interface ManagedSubscription {
  receive: (frame: IMessage) => void;
  subscription?: StompSubscription;
}

@Injectable({ providedIn: 'root' })
export class ChatWebSocketService {
  readonly connected = signal(false);
  readonly connectionVersion = signal(0);
  private client?: Client;
  private subscriptions = new Map<string, ManagedSubscription>();

  constructor(private session: SessionService) {}

  connect() {
    if (this.client?.active || !this.session.token) return;
    const base = new URL(environment.apiBaseUrl || location.origin, location.origin);
    base.protocol = base.protocol === 'https:' ? 'wss:' : 'ws:';
    base.pathname = `${base.pathname.replace(/\/$/, '')}/ws`;
    this.client = new Client({
      brokerURL: base.toString(),
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      connectHeaders: { Authorization: `Bearer ${this.session.token}` },
      onConnect: () => {
        this.connected.set(true);
        this.connectionVersion.update(version => version + 1);
        this.connectionVersion.update(version => version + 1);
        this.subscriptions.forEach((entry, destination) => this.attach(destination, entry));
      },
      onWebSocketClose: () => {
        this.connected.set(false);
        this.subscriptions.forEach(entry => { entry.subscription = undefined; });
      },
      onStompError: () => this.connected.set(false),
    });
    this.client.activate();
  }

  private attach(destination: string, entry: ManagedSubscription) {
    if (!this.client?.connected || entry.subscription) return;
    entry.subscription = this.client.subscribe(destination, entry.receive);
  }

  subscribe<T>(destination: string, next: (value: T) => void) {
    const entry: ManagedSubscription = {
      receive: frame => next(JSON.parse(frame.body) as T),
    };
    this.subscriptions.set(destination, entry);
    this.attach(destination, entry);
    return () => {
      if (this.subscriptions.get(destination) !== entry) return;
      entry.subscription?.unsubscribe();
      this.subscriptions.delete(destination);
    };
  }

  send(destination: string, body: unknown) {
    if (!this.client?.connected) return false;
    try {
      this.client.publish({ destination, body: JSON.stringify(body) });
      return true;
    } catch {
      return false;
    }
  }

  disconnect() {
    this.subscriptions.forEach(entry => entry.subscription?.unsubscribe());
    this.subscriptions.clear();
    void this.client?.deactivate();
    this.client = undefined;
    this.connected.set(false);
  }
}
