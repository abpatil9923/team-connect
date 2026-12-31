import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { Observable } from 'rxjs';
import {
  ChatMessage,
  MessageAttachment,
  MessagePage,
} from '../messages/message.model';

export interface Conversation {
  conversationId: number;
  employeeId: number;
  firstName: string;
  lastName: string;
  profileImageUrl: string | null;
  updatedAt: string;
  lastMessage: ChatMessage | null;
  unreadCount: number;
  online: boolean;
  saved: boolean;
  availabilityStatus: string;
  pinned: boolean;
}
export interface DirectoryPerson {
  employeeId: number;
  firstName: string;
  lastName: string;
  profileImageUrl: string | null;
  designation: string | null;
  online: boolean;
  availabilityStatus: string;
}
export interface EmployeeProfile {
  employeeId: number;
  firstName: string;
  lastName: string;
  email: string;
  departmentName: string | null;
  designation: string | null;
  profileImageUrl: string | null;
  online: boolean;
  availabilityStatus: string;
  availabilityMessage: string | null;
  lastSeenAt: string | null;
}
export interface PinnedMessage {
  conversationId: number;
  messageId: number;
  pinnedBy: number;
  pinnedAt: string;
  message: ChatMessage;
}
export interface PresenceEvent {
  employeeId: number;
  online: boolean;
  availabilityStatus: string;
}
export interface PinEvent {
  conversationId: number;
  messageId: number;
  pinnedBy: number;
  pinned: boolean;
  pinnedAt: string | null;
}

@Injectable({ providedIn: 'root' })
export class DirectChatService {
  private http = inject(HttpClient);
  private api = `${environment.apiBaseUrl}/api`;
  conversations(savedOnly = false) {
    return this.http.get<Conversation[]>(`${this.api}/conversations`, {
      params: { savedOnly },
    });
  }
  setSaved(id: number, saved: boolean) {
    return this.http.put<void>(`${this.api}/conversations/${id}/saved`, {
      saved,
    });
  }
  setConversationPinned(id: number, pinned: boolean) {
    return pinned
      ? this.http.put<void>(`${this.api}/conversations/${id}/pinned`, {})
      : this.http.delete<void>(`${this.api}/conversations/${id}/pinned`);
  }
  deleteConversation(id: number) {
    return this.http.delete<void>(`${this.api}/conversations/${id}`);
  }
  people(query = '') {
    return this.http.get<DirectoryPerson[]>(`${this.api}/employees`, {
      params: { query },
    });
  }
  employeeProfile(employeeId: number) {
    return this.http.get<EmployeeProfile>(
      `${this.api}/employees/${employeeId}`,
    );
  }
  updateEmployeeProfile(
    employeeId: number,
    changes: Record<string, string>,
    file: File | null,
  ) {
    const body = new FormData();
    body.append(
      'data',
      new Blob([JSON.stringify(changes)], { type: 'application/json' }),
    );
    if (file) body.append('file', file);
    return this.http.put<EmployeeProfile>(
      `${this.api}/employees/${employeeId}`,
      body,
    );
  }
  conversation(id: number) {
    return this.http.get<Conversation>(`${this.api}/conversations/${id}`);
  }
  open(employeeId: number) {
    return this.http.post<Conversation>(`${this.api}/conversations/direct`, {
      employeeId,
    });
  }
  history(id: number, before?: number) {
    return this.http.get<MessagePage>(
      `${this.api}/conversations/${id}/messages`,
      { params: { limit: 50, ...(before ? { before } : {}) } },
    );
  }
  send(
    conversationId: number,
    content: string,
    clientId: string,
    attachmentIds: number[] = [],
  ): Observable<ChatMessage> {
    return this.http.post<ChatMessage>(`${this.api}/messages`, {
      conversationId,
      content,
      clientId,
      attachmentIds,
    });
  }
  uploadAttachment(
    conversationId: number,
    file: File,
  ): Observable<MessageAttachment> {
    const body = new FormData();
    body.append('file', file);
    return this.http.post<MessageAttachment>(
      `${this.api}/conversations/${conversationId}/attachments`,
      body,
    );
  }
  downloadAttachment(id: number): Observable<Blob> {
    return this.http.get(`${this.api}/attachments/${id}`, {
      responseType: 'blob',
    });
  }
  read(messageId: number) {
    return this.http.post<void>(`${this.api}/messages/${messageId}/read`, {
      messageId,
    });
  }
  pinnedMessages(conversationId: number) {
    return this.http.get<PinnedMessage[]>(
      `${this.api}/conversations/${conversationId}/pinned-messages`,
    );
  }
  pinMessage(conversationId: number, messageId: number) {
    return this.http.put<PinnedMessage>(
      `${this.api}/conversations/${conversationId}/messages/${messageId}/pin`,
      {},
    );
  }
  unpinMessage(conversationId: number, messageId: number) {
    return this.http.delete<void>(
      `${this.api}/conversations/${conversationId}/messages/${messageId}/pin`,
    );
  }
  deleteMessages(conversationId: number, messageIds: number[]) {
    return this.http.delete<ChatMessage[]>(
      `${this.api}/conversations/${conversationId}/messages`,
      { body: { messageIds } },
    );
  }
}
