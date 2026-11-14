import { test } from 'node:test';
import assert from 'node:assert/strict';
import { askKai, savedApiKey, saveGeminiApiKey, saveAiProvider, GEMINI_API_KEY_STORAGE, AI_PROVIDER_STORAGE } from '../src/ai.ts';

const values = new Map<string, string>();
Object.defineProperty(globalThis, 'localStorage', { value: {
  getItem: (key: string) => values.get(key) ?? null,
  setItem: (key: string, value: string) => values.set(key, value),
  removeItem: (key: string) => values.delete(key),
}});

test('legacy API key migrates before provider changes; keys stay separate', () => {
  values.clear();
  values.set(AI_PROVIDER_STORAGE, 'gemini');
  values.set(GEMINI_API_KEY_STORAGE, 'legacy-key');
  saveAiProvider('mistral');
  assert.equal(savedApiKey(), '');
  saveGeminiApiKey('mistral-key');
  saveAiProvider('gemini');
  assert.equal(savedApiKey(), 'legacy-key');
  saveAiProvider('mistral');
  assert.equal(savedApiKey(), 'mistral-key');
  saveGeminiApiKey('');
  assert.equal(savedApiKey(), '');
});

test('a missing key gives an actionable error', async () => {
  values.clear();
  saveAiProvider('mistral');
  await assert.rejects(askKai('Hola'), /Falta la API key/);
});

test('provider requests include previous turns and respect session cancellation', async () => {
  values.clear();
  saveAiProvider('mistral');
  saveGeminiApiKey('test-key');
  const original = globalThis.fetch;
  const controller = new AbortController();
  let signal: AbortSignal | null | undefined;
  globalThis.fetch = async (_url, init) => {
    signal = init?.signal;
    const body = JSON.parse(String(init?.body));
    assert.deepEqual(body.messages.slice(1), [
      { role: 'user', content: 'Primero' },
      { role: 'assistant', content: 'Respuesta' },
      { role: 'user', content: 'Después' },
    ]);
    return new Response(JSON.stringify({ choices: [{ message: { content: ' Bien ' } }] }));
  };
  try {
    assert.equal(await askKai('Después', [{ role: 'user', text: 'Primero' }, { role: 'kai', text: 'Respuesta' }], controller.signal), 'Bien');
    assert.equal(signal?.aborted, false);
    controller.abort();
    assert.equal(signal?.aborted, true);
  } finally {
    globalThis.fetch = original;
  }
});
