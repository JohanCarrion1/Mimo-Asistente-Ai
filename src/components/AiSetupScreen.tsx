import { useEffect, useRef, useState, type FormEvent } from 'react';
import { detectProvider, PROVIDERS, readProfile, verifyAndSaveProfile, type AiProtocol, type AiProvider } from '../ai';

export default function AiSetupScreen({ onConfigured, onBack }: {
  onConfigured: () => void;
  onBack?: () => void;
}) {
  const [profile, setProfile] = useState(readProfile);
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const request = useRef<AbortController | null>(null);
  const detected = detectProvider(profile.key.trim());
  useEffect(() => () => request.current?.abort(), []);

  function select(provider: AiProvider, keepKey = false) {
    const saved = readProfile(provider);
    setProfile(keepKey ? { ...saved, key: profile.key } : saved);
    setNotice('');
  }

  async function connect(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (request.current) return;
    const controller = new AbortController();
    request.current = controller;
    setBusy(true);
    setNotice('');
    try {
      await verifyAndSaveProfile(profile, controller.signal);
      onConfigured();
    } catch (error) {
      if (!controller.signal.aborted) {
        setNotice(error instanceof TypeError
          ? 'El navegador no pudo contactar al proveedor. Revisa la conexión y que la API admita solicitudes web. También puedes usar Mimo en Android.'
          : error instanceof Error ? error.message : 'No se pudo conectar con el proveedor.');
      }
    } finally {
      request.current = null;
      if (!controller.signal.aborted) setBusy(false);
    }
  }

  const field = 'w-full rounded-xl border border-white/20 bg-[#202125] px-4 py-3 text-white';
  return (
    <main className="min-h-screen bg-black px-5 py-12 text-white">
      <div className="mx-auto max-w-lg">
        {onBack && <button type="button" className="mb-6 text-blue-300" onClick={onBack}>Volver</button>}
        <h1 className="mb-7 text-3xl font-semibold">Ingresa tu clave API</h1>
        <form onSubmit={connect} noValidate aria-busy={busy}>
          <fieldset className="space-y-5" disabled={busy}>
            <label className="block space-y-2"> <span className="block">Proveedor</span>
              <select className={field} value={profile.provider} onChange={event => select(event.target.value as AiProvider)}>
                {Object.entries(PROVIDERS).map(([id, info]) => <option key={id} value={id}>{info.label}</option>)}
              </select>
            </label>
            <label className="block space-y-2"> <span className="block">Clave API</span>
              <input className={field} type="password" autoComplete="off" spellCheck={false} value={profile.key}
                onChange={event => setProfile({ ...profile, key: event.target.value })} />
            </label>
            {detected && detected !== profile.provider && profile.provider !== 'custom' && (
              <button type="button" className="text-blue-300" onClick={() => select(detected, true)}>Usar {PROVIDERS[detected].label} con esta clave</button>
            )}
            <details open={profile.provider === 'custom' || undefined}>
              <summary className="cursor-pointer text-white/80">Modelo y endpoint</summary>
              <div className="mt-4 space-y-4">
                {profile.provider === 'custom' && <label className="block space-y-2"> <span className="block">Formato de la API</span>
                  <select className={field} value={profile.protocol} onChange={event => setProfile({ ...profile, protocol: event.target.value as AiProtocol })}>
                    <option value="openai">Compatible con OpenAI</option>
                    <option value="gemini">Gemini</option>
                    <option value="anthropic">Anthropic</option>
                  </select>
                </label>}
                <label className="block space-y-2"> <span className="block">Modelo</span>
                  <input className={field} spellCheck={false} value={profile.model} onChange={event => setProfile({ ...profile, model: event.target.value })} />
                </label>
                <label className="block space-y-2"> <span className="block">Endpoint HTTPS</span>
                  <input className={field} type="url" spellCheck={false} value={profile.endpoint} onChange={event => setProfile({ ...profile, endpoint: event.target.value })} />
                </label>
              </div>
            </details>
            <p className="text-sm text-white/65">La clave se guarda en este navegador. Mimo envía una solicitud breve al proveedor para comprobar la conexión.</p>
            <button className="w-full rounded-xl bg-blue-600 px-4 py-3 font-semibold disabled:opacity-60" type="submit">
              {busy ? 'Comprobando…' : 'Conectar y continuar'}
            </button>
          </fieldset>
          {notice && <p className="mt-4 text-red-300" role="alert">{notice}</p>}
        </form>
      </div>
    </main>
  );
}
