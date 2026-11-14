import type { ChatTurn } from './ai';

export interface Conversation {
  id: string;
  title: string;
  messages: ChatTurn[];
}

export function newConversation(): Conversation {
  return { id: crypto.randomUUID(), title: 'Nueva conversación', messages: [] };
}

export function appendTurn(conversations: Conversation[], id: string, turn: ChatTurn): Conversation[] {
  return conversations.map(conversation => conversation.id === id ? {
    ...conversation,
    title: conversation.messages.length === 0 && turn.role === 'user' ? turn.text.slice(0, 40) : conversation.title,
    messages: [...conversation.messages, turn],
  } : conversation);
}

// Browser storage can be unavailable, full, or contain data from an older build.
export function readConversations(user: string): Conversation[] {
  try {
    const parsed: unknown = JSON.parse(localStorage.getItem(`mimo_conversations:${user}`) || '[]');
    if (!Array.isArray(parsed)) return [];
    return parsed.filter((c): c is Conversation => c && typeof c.id === 'string' &&
      typeof c.title === 'string' && Array.isArray(c.messages) && c.messages.every((m: ChatTurn) =>
        m && (m.role === 'user' || m.role === 'kai') && typeof m.text === 'string'));
  } catch {
    return [];
  }
}

export function writeConversations(user: string, conversations: Conversation[]): boolean {
  try {
    localStorage.setItem(`mimo_conversations:${user}`, JSON.stringify(conversations));
    return true;
  } catch {
    return false;
  }
}
