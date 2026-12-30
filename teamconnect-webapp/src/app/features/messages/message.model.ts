export interface ChatMessage {
  messageId: number;
  conversationId: number;
  senderId: number;
  senderName: string;
  content: string;
  messageType: string;
  createdAt: string;
  clientId?: string | null;
  attachments?: MessageAttachment[];
  deleted?: boolean;
}
export interface MessageAttachment { attachmentId: number; originalFilename: string; contentType: string; size: number; }
export interface MessagePage { items: ChatMessage[]; nextBefore: number | null; }
