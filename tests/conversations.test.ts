import { test } from 'node:test';
import assert from 'node:assert/strict';
import { appendTurn, newConversation, readConversations, writeConversations } from '../src/conversations.ts';

const values = new Map<string, string>();
Object.defineProperty(globalThis, 'localStorage', { configurable: true, value: {
  getItem: (key: string) => values.get(key) ?? null,
  setItem: (key: string, value: string) => values.set(key, value),
}});

test('a late reply stays in its original conversation after switching chats', () => {
  const first = newConversation();
  const second = newConversation();
  let state = appendTurn([first, second], first.id, { role: 'user', text: 'Hola' });
  state = appendTurn(state, first.id, { role: 'kai', text: 'Respuesta tardía' });
  assert.equal(state[0].messages.length, 2);
  assert.deepEqual(state[1].messages, []);
  assert.equal(state[0].title, 'Hola');
  assert.deepEqual(first.messages, []);
});

test('saved chats survive a reload and stay isolated between accounts', () => {
  const state = [newConversation()];
  assert.equal(writeConversations('alice', state), true);
  assert.deepEqual(readConversations('alice'), state);
  assert.deepEqual(readConversations('bob'), []);
});

test('corrupt storage and malformed messages do not crash the app', () => {
  values.set('mimo_conversations:broken', '{');
  assert.deepEqual(readConversations('broken'), []);
  values.set('mimo_conversations:broken', JSON.stringify([
    null, { id: 'x', title: 'x', messages: [null] }, { id: 'y', title: 'y', messages: [{ role: 'system', text: 'x' }] },
  ]));
  assert.deepEqual(readConversations('broken'), []);
});

test('unavailable storage is reported instead of throwing', () => {
  const previous = globalThis.localStorage;
  Object.defineProperty(globalThis, 'localStorage', { configurable: true, get() { throw new Error('denied'); } });
  try {
    assert.equal(writeConversations('alice', []), false);
    assert.deepEqual(readConversations('alice'), []);
  } finally {
    Object.defineProperty(globalThis, 'localStorage', { configurable: true, value: previous });
  }
});
