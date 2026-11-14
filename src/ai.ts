/// <reference types="vite/client" />

export type AiProvider = 'gemini' | 'openrouter' | 'mistral';

export interface AiProviderInfo {
  label: string;
  keyUrl: string;
  endpoint: string;
  model: string;
}

const PROVIDERS: Record<AiProvider, AiProviderInfo> = {
  gemini: {
    label: 'Gemini',
    keyUrl: 'aistudio.google.com',
    endpoint: 'https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent',
    model: 'gemini-3.5-flash',
  },
  openrouter: {
    label: 'OpenRouter',
    keyUrl: 'openrouter.ai/keys',
    endpoint: 'https://openrouter.ai/api/v1/chat/completions',
    model: 'qwen/qwen3.8-27b:free',
  },
  mistral: {
    label: 'Mistral',
    keyUrl: 'console.mistral.ai',
    endpoint: 'https://api.mistral.ai/v1/chat/completions',
    model: 'mistral-small-latest',
  },
};

const SYSTEM_PROMPT = `Eres Kai, un asistente inteligente, cálido y con personalidad propia.
Reglas:
- Responde siempre en el idioma del usuario.
- Sé breve y natural (máx 2-3 frases), como si hablaras en voz alta.
- Si no sabes algo, dilo con honestidad y ofrece una alternativa.
- Puedes sugerir acciones (clima, recordatorios, agenda).`;

export type ChatTurn = { role: 'user' | 'kai'; text: string };

export const GEMINI_API_KEY_STORAGE = 'kai_api_key';
export const AI_PROVIDER_STORAGE = 'kai_ai_provider';

export function isAiProvider(value: unknown): value is AiProvider {
  return value === 'gemini' || value === 'openrouter' || value === 'mistral';
}

export function getProvider(): AiProvider {
  const saved = localStorage.getItem(AI_PROVIDER_STORAGE);
  return isAiProvider(saved) ? saved : 'gemini';
}

export function saveAiProvider(provider: AiProvider) {
  savedApiKey();
  localStorage.setItem(AI_PROVIDER_STORAGE, provider);
}

export function providerInfo(provider: AiProvider): AiProviderInfo {
  return PROVIDERS[provider];
}

export function savedApiKey(provider: AiProvider = getProvider()): string {
  // Migrate the old shared key to its selected provider before switching.
  const legacy = localStorage.getItem(GEMINI_API_KEY_STORAGE)?.trim();
  if (legacy) {
    localStorage.setItem(`${GEMINI_API_KEY_STORAGE}:${getProvider()}`, legacy);
    localStorage.removeItem(GEMINI_API_KEY_STORAGE);
  }
  return localStorage.getItem(`${GEMINI_API_KEY_STORAGE}:${provider}`)?.trim() || '';
}

function getApiKey(): string {
  const provider = getProvider();
  return savedApiKey(provider) || (provider === 'gemini' ? import.meta.env?.VITE_GEMINI_API_KEY || '' : '');
}

export function saveGeminiApiKey(key: string) {
  const storageKey = `${GEMINI_API_KEY_STORAGE}:${getProvider()}`;
  if (key.trim()) localStorage.setItem(storageKey, key.trim());
  else localStorage.removeItem(storageKey);
  localStorage.removeItem(GEMINI_API_KEY_STORAGE);
}

export async function askKai(message: string, history: ChatTurn[] = [], signal?: AbortSignal): Promise<string> {
  const provider = getProvider();
  const info = PROVIDERS[provider];
  const API_KEY = getApiKey();
  if (!API_KEY) throw new Error('Falta la API key: pégala en el inicio de sesión.');

  if (provider === 'gemini') {
    return askGemini(API_KEY, message, history, signal);
  }

  // OpenRouter y Mistral usan la API de chat al estilo OpenAI.
  const messages = [
    { role: 'system', content: SYSTEM_PROMPT },
    ...history.slice(-10).map(t => ({ role: t.role === 'kai' ? 'assistant' : 'user', content: t.text })),
    { role: 'user', content: message },
  ];

  const res = await fetch(info.endpoint, {
    signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(60000)]) : AbortSignal.timeout(60000),
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${API_KEY}` },
    body: JSON.stringify({ model: info.model, messages, temperature: 0.8, max_tokens: 300 }),
  });
  if (!res.ok) throw new Error(`${info.label} ${res.status}: ${await res.text()}`);
  const data = await res.json();
  return data.choices?.[0]?.message?.content?.trim() || 'No te entendí, ¿puedes repetirlo?';
}

async function askGemini(API_KEY: string, message: string, history: ChatTurn[], signal?: AbortSignal): Promise<string> {
  const contents = [
    ...history.slice(-10).map(t => ({ role: t.role === 'kai' ? 'model' : 'user', parts: [{ text: t.text }] })),
    { role: 'user', parts: [{ text: message }] },
  ];

  const res = await fetch(PROVIDERS.gemini.endpoint, {
    signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(60000)]) : AbortSignal.timeout(60000),
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'x-goog-api-key': API_KEY },
    body: JSON.stringify({
      systemInstruction: { parts: [{ text: SYSTEM_PROMPT }] },
      contents,
      generationConfig: { temperature: 0.8, maxOutputTokens: 300 },
    }),
  });
  if (!res.ok) throw new Error(`Gemini ${res.status}: ${await res.text()}`);
  const data = await res.json();
  return data.candidates?.[0]?.content?.parts?.[0]?.text?.trim() || 'No te entendí, ¿puedes repetirlo?';
}

