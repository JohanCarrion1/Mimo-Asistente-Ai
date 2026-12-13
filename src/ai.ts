/// <reference types="vite/client" />

export type AiProvider = 'gemini' | 'openrouter' | 'mistral' | 'openai' | 'nvidia' | 'anthropic' | 'custom';
export type AiProtocol = 'openai' | 'gemini' | 'anthropic';
export type ChatTurn = { role: 'user' | 'kai'; text: string };
export type AiProfile = { provider: AiProvider; key: string; protocol: AiProtocol; endpoint: string; model: string };
type ProviderInfo = Omit<AiProfile, 'provider' | 'key'> & { label: string };

export const PROVIDERS: Record<AiProvider, ProviderInfo> = {
  gemini: { label: 'Gemini', protocol: 'gemini', endpoint: 'https://generativelanguage.googleapis.com/v1beta', model: 'gemini-flash-latest' },
  openrouter: { label: 'OpenRouter', protocol: 'openai', endpoint: 'https://openrouter.ai/api/v1', model: 'openrouter/free' },
  mistral: { label: 'Mistral', protocol: 'openai', endpoint: 'https://api.mistral.ai/v1', model: 'mistral-small-latest' },
  openai: { label: 'OpenAI', protocol: 'openai', endpoint: 'https://api.openai.com/v1', model: 'gpt-4.1-mini' },
  nvidia: { label: 'NVIDIA', protocol: 'openai', endpoint: 'https://integrate.api.nvidia.com/v1', model: 'meta/llama-3.3-70b-instruct' },
  anthropic: { label: 'Anthropic', protocol: 'anthropic', endpoint: 'https://api.anthropic.com/v1', model: 'claude-sonnet-4-5' },
  custom: { label: 'Otra API', protocol: 'openai', endpoint: '', model: '' },
};

const SYSTEM = 'Eres Mimo, un asistente conversacional. Responde brevemente en el idioma del usuario. Si no conoces la respuesta, dilo.';
export const GEMINI_API_KEY_STORAGE = 'kai_api_key';
export const AI_PROVIDER_STORAGE = 'kai_ai_provider';
const VERIFIED = 'mimo_verified_ai';

export function getProvider(): AiProvider {
  const saved = localStorage.getItem(AI_PROVIDER_STORAGE);
  return saved && Object.prototype.hasOwnProperty.call(PROVIDERS, saved) ? saved as AiProvider : 'gemini';
}

export function savedApiKey(provider: AiProvider = getProvider()): string {
  const legacy = localStorage.getItem(GEMINI_API_KEY_STORAGE)?.trim();
  if (legacy) {
    localStorage.setItem(`${GEMINI_API_KEY_STORAGE}:${getProvider()}`, legacy);
    localStorage.removeItem(GEMINI_API_KEY_STORAGE);
  }
  return localStorage.getItem(`${GEMINI_API_KEY_STORAGE}:${provider}`)?.trim() || '';
}

export function saveAiProvider(provider: AiProvider) {
  savedApiKey();
  localStorage.setItem(AI_PROVIDER_STORAGE, provider);
}

export function saveGeminiApiKey(key: string) {
  const storageKey = `${GEMINI_API_KEY_STORAGE}:${getProvider()}`;
  if (key.trim()) localStorage.setItem(storageKey, key.trim());
  else localStorage.removeItem(storageKey);
  localStorage.removeItem(GEMINI_API_KEY_STORAGE);
}

export function readProfile(provider = getProvider()): AiProfile {
  const defaults = PROVIDERS[provider];
  let details: Partial<AiProfile> = {};
  try { details = JSON.parse(localStorage.getItem(`mimo_ai:${provider}`) || '{}') || {}; } catch {}
  return {
    provider, key: savedApiKey(provider),
    endpoint: typeof details.endpoint === 'string' ? details.endpoint : defaults.endpoint,
    model: typeof details.model === 'string' ? details.model : defaults.model,
    protocol: provider === 'custom' && (details.protocol === 'gemini' || details.protocol === 'anthropic') ? details.protocol : defaults.protocol,
  };
}

export function hasVerifiedProfile() {
  return localStorage.getItem(VERIFIED) === getProvider() && Boolean(savedApiKey());
}

export function forgetProfile() {
  localStorage.removeItem(VERIFIED);
  saveGeminiApiKey('');
}

export function detectProvider(key: string): AiProvider | undefined {
  if (key.startsWith('nvapi-')) return 'nvidia';
  if (key.startsWith('sk-or-')) return 'openrouter';
  if (key.startsWith('sk-ant-')) return 'anthropic';
  if (key.startsWith('AIza')) return 'gemini';
  if (key.startsWith('sk-proj-') || key.startsWith('sk-svcacct-')) return 'openai';
}

function normalizeEndpoint(profile: AiProfile) {
  let url: URL;
  try { url = new URL(profile.endpoint); } catch { throw new Error('Ingresa un endpoint HTTPS válido.'); }
  if (url.protocol !== 'https:' || url.username || url.password || url.hash) throw new Error('Ingresa un endpoint HTTPS sin credenciales ni fragmentos.');
  const path = url.pathname.replace(/\/+$/, '');
  if (profile.protocol === 'gemini' && ['', '/v1beta', '/v1beta/models'].includes(path)) {
    const model = encodeURIComponent(profile.model.replace(/^models\//, ''));
    url.pathname = `/v1beta/models/${model}:generateContent`;
  } else if (profile.protocol === 'anthropic' && ['', '/v1'].includes(path)) {
    url.pathname = '/v1/messages';
  } else if (profile.protocol === 'openai' && ['', '/v1', '/api/v1'].includes(path)) {
    url.pathname = `${path || '/v1'}/chat/completions`;
  }
  const recognized = detectProvider(profile.key);
  if (recognized) {
    const recipient = Object.entries(PROVIDERS).find(([, info]) => info.endpoint && new URL(info.endpoint).host === url.host)?.[0];
    if ((profile.provider !== 'custom' && profile.provider !== recognized) || (recipient && recipient !== recognized)) {
      throw new Error(`La clave corresponde a ${PROVIDERS[recognized].label}. Revisa el proveedor y el endpoint.`);
    }
  }
  return url;
}

export async function verifyAndSaveProfile(draft: AiProfile, signal?: AbortSignal) {
  const profile = { ...draft, key: draft.key.trim(), model: draft.model.trim(), endpoint: draft.endpoint.trim() };
  await complete(profile, 'Responde OK', [], signal);
  signal?.throwIfAborted();
  saveAiProvider(profile.provider);
  saveGeminiApiKey(profile.key);
  const { model, endpoint, protocol } = profile;
  localStorage.setItem(`mimo_ai:${profile.provider}`, JSON.stringify({ model, endpoint, protocol }));
  localStorage.setItem(VERIFIED, profile.provider);
}

export function askKai(message: string, history: ChatTurn[] = [], signal?: AbortSignal): Promise<string> {
  return complete(readProfile(), message, history, signal);
}

async function complete(profile: AiProfile, message: string, history: ChatTurn[], signal?: AbortSignal) {
  if (!profile.key) throw new Error('Falta la API key. Ingresa tu clave en Configuración de IA.');
  if (/[^\x21-\x7E]/.test(profile.key)) throw new Error('Copia únicamente la clave API, sin espacios.');
  if (!profile.model) throw new Error('Ingresa el modelo indicado por tu proveedor.');
  const url = normalizeEndpoint(profile);
  const headers: Record<string, string> = { 'Content-Type': 'application/json' };
  const turns = [...history.slice(-10), { role: 'user', text: message }];
  const messages = turns.map(turn => ({ role: turn.role === 'kai' ? 'assistant' : 'user', content: turn.text }));
  let body: object;
  if (profile.protocol === 'gemini') {
    headers['x-goog-api-key'] = profile.key;
    body = {
      systemInstruction: { parts: [{ text: SYSTEM }] },
      contents: turns.map(turn => ({ role: turn.role === 'kai' ? 'model' : 'user', parts: [{ text: turn.text }] })),
      generationConfig: { maxOutputTokens: 512 },
    };
  } else if (profile.protocol === 'anthropic') {
    headers['x-api-key'] = profile.key;
    headers['anthropic-version'] = '2023-06-01';
    body = { model: profile.model, messages, system: SYSTEM, max_tokens: 512 };
  } else {
    headers.Authorization = `Bearer ${profile.key}`;
    body = { model: profile.model, messages: [{ role: 'system', content: SYSTEM }, ...messages], max_tokens: 512 };
  }

  const timeout = AbortSignal.timeout(60000);
  const response = await fetch(url, {
    signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
    redirect: 'error', method: 'POST', headers, body: JSON.stringify(body),
  });
  if (!response.ok) {
    if (response.status === 401 || response.status === 403) throw new Error('El proveedor rechazó la clave o el acceso al modelo.');
    if (response.status === 429) throw new Error('El proveedor alcanzó su límite de uso.');
    if (response.status === 404) throw new Error('El proveedor no encontró el modelo o el endpoint.');
    throw new Error(`El proveedor devolvió un error (${response.status}).`);
  }
  const data = await response.json();
  const text = profile.protocol === 'gemini'
    ? data.candidates?.[0]?.content?.parts?.filter((part: { thought?: boolean }) => !part.thought).map((part: { text?: string }) => part.text).join('')
    : profile.protocol === 'anthropic'
      ? data.content?.filter((part: { type: string }) => part.type === 'text').map((part: { text: string }) => part.text).join('')
      : data.choices?.[0]?.message?.content;
  if (typeof text !== 'string' || !text.trim()) throw new Error('El modelo no devolvió texto. Revisa el modelo o el formato de API.');
  return text.trim();
}
