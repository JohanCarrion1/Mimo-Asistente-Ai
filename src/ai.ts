/// <reference types="vite/client" />

const MODEL = 'gemini-3.5-flash';
const URL_GEMINI = `https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent`;

const SYSTEM_PROMPT = `Eres Kai, un asistente inteligente, cálido y con personalidad propia.
Reglas:
- Responde siempre en el idioma del usuario.
- Sé breve y natural (máx 2-3 frases), como si hablaras en voz alta.
- Si no sabes algo, dilo con honestidad y ofrece una alternativa.
- Puedes sugerir acciones (clima, recordatorios, agenda).`;

export type ChatTurn = { role: 'user' | 'kai'; text: string };

export const GEMINI_API_KEY_STORAGE = 'kai_api_key';

function getApiKey(): string {
  const saved = localStorage.getItem(GEMINI_API_KEY_STORAGE)?.trim() || '';
  return saved || import.meta.env.VITE_GEMINI_API_KEY || '';
}

export function saveGeminiApiKey(key: string) {
  const trimmed = key.trim();
  if (trimmed) {
    localStorage.setItem(GEMINI_API_KEY_STORAGE, trimmed);
  } else {
    localStorage.removeItem(GEMINI_API_KEY_STORAGE);
  }
}

export async function askKai(message: string, history: ChatTurn[] = []): Promise<string> {
  const API_KEY = getApiKey();
  if (!API_KEY) throw new Error('Falta la API de Gemini: pégala en el inicio de sesión.');
  const contents = [
    ...history.slice(-10).map(t => ({ role: t.role === 'kai' ? 'model' : 'user', parts: [{ text: t.text }] })),
    { role: 'user', parts: [{ text: message }] },
  ];

  const res = await fetch(URL_GEMINI, {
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
