import { useEffect, useRef, useState, type FormEvent } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import {
  createUserWithEmailAndPassword, sendPasswordResetEmail, signInWithEmailAndPassword, signInWithPopup,
} from 'firebase/auth';
import { auth, googleProvider } from '../firebase';
import { GEMINI_API_KEY_STORAGE, saveGeminiApiKey, getProvider, saveAiProvider, providerInfo, type AiProvider } from '../ai';

const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function authMessage(error: unknown) {
  const code = (error as { code?: string } | null)?.code;
  switch (code) {
    case 'auth/invalid-email': return 'Escribe un correo electrónico válido.';
    case 'auth/invalid-credential':
    case 'auth/user-not-found':
    case 'auth/wrong-password': return 'El correo o la contraseña son incorrectos.';
    case 'auth/email-already-in-use': return 'Ese correo ya tiene cuenta. Elige Iniciar sesión.';
    case 'auth/weak-password':
    case 'auth/password-does-not-meet-requirements': return 'La contraseña no cumple los requisitos de la cuenta.';
    case 'auth/user-disabled': return 'Esta cuenta está deshabilitada.';
    case 'auth/popup-closed-by-user':
    case 'auth/cancelled-popup-request': return 'Se canceló el inicio de sesión con Google.';
    case 'auth/popup-blocked': return 'Permite las ventanas emergentes para iniciar sesión con Google.';
    case 'auth/unauthorized-domain':
    case 'auth/operation-not-allowed': return 'Este método de acceso no está habilitado en Firebase.';
    case 'auth/network-request-failed': return 'Revisa tu conexión e inténtalo de nuevo.';
    case 'auth/too-many-requests': return 'Hubo demasiados intentos. Espera un momento antes de volver a probar.';
    default: return 'No pudimos completar la solicitud. Inténtalo de nuevo.';
  }
}

export default function LoginScreen() {
  const [notice, setNotice] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [registering, setRegistering] = useState(false);
  const [apiKey, setApiKey] = useState(() => localStorage.getItem(GEMINI_API_KEY_STORAGE) || '');
  const [aiProvider, setAiProvider] = useState<AiProvider>(() => getProvider());
  const [busy, setBusy] = useState(false);
  const requestPending = useRef(false);

  useEffect(() => {
    if (!notice) return;
    const timer = window.setTimeout(() => setNotice(''), 6500);
    return () => window.clearTimeout(timer);
  }, [notice]);

  const runAuthAction = async (action: () => Promise<void>) => {
    if (requestPending.current) return;
    requestPending.current = true;
    setBusy(true);
    setNotice('');
    try {
      await action();
    } catch (error) {
      setNotice(authMessage(error));
    } finally {
      requestPending.current = false;
      setBusy(false);
    }
  };

  const saveAiSettings = () => {
    saveGeminiApiKey(apiKey);
    saveAiProvider(aiProvider);
  };

  const handleGoogleLogin = () => {
    if (!auth || !googleProvider) {
      setNotice('El inicio de sesión con Google no está configurado.');
      return;
    }
    const firebaseAuth = auth;
    const provider = googleProvider;
    void runAuthAction(async () => {
      await signInWithPopup(firebaseAuth, provider);
      saveAiSettings();
    });
  };

  const submitEmail = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const address = email.trim();
    if (!emailPattern.test(address)) {
      setNotice('Escribe un correo electrónico válido.');
      return;
    }
    if (!password.trim() || (registering && password.length < 6)) {
      setNotice(registering ? 'Usa una contraseña de al menos 6 caracteres.' : 'Escribe tu contraseña.');
      return;
    }
    if (!auth) {
      setNotice('El inicio de sesión no está configurado en esta versión.');
      return;
    }
    const firebaseAuth = auth;
    void runAuthAction(async () => {
      if (registering) await createUserWithEmailAndPassword(firebaseAuth, address, password);
      else await signInWithEmailAndPassword(firebaseAuth, address, password);
      saveAiSettings();
      setPassword('');
    });
  };

  const resetPassword = () => {
    const address = email.trim();
    if (!emailPattern.test(address)) {
      setNotice('Escribe un correo electrónico válido para recuperar tu contraseña.');
      return;
    }
    if (!auth) {
      setNotice('El inicio de sesión no está configurado en esta versión.');
      return;
    }
    const firebaseAuth = auth;
    void runAuthAction(async () => {
      try {
        await sendPasswordResetEmail(firebaseAuth, address);
      } catch (error) {
        if ((error as { code?: string } | null)?.code !== 'auth/user-not-found') throw error;
      }
      setNotice('Si hay una cuenta con ese correo, recibirás un enlace para recuperar la contraseña.');
    });
  };

  const containerVariants = {
    hidden: { opacity: 0 },
    visible: {
      opacity: 1,
      transition: {
        staggerChildren: 0.1,
        delayChildren: 0.1,
      },
    },
  };

  const itemVariants = {
    hidden: { opacity: 0, y: 20 },
    visible: {
      opacity: 1,
      y: 0,
      transition: { duration: 0.4, ease: 'easeOut' },
    },
  };

  return (
    <div className="min-h-screen bg-black flex items-center justify-center font-['Inter',sans-serif] px-6 py-8">
      <motion.div
        variants={containerVariants}
        initial="hidden"
        animate="visible"
        className="w-full max-w-md"
      >
        {/* Header con icono y nombre */}
        <motion.div variants={itemVariants} className="flex items-center gap-3 mb-12">
          {/* Icono pequeño de Kai */}
          <div className="w-12 h-12 rounded-[14px] bg-gradient-to-br from-blue-500 via-blue-600 to-purple-600 flex items-center justify-center shadow-lg">
            <svg width="28" height="28" viewBox="0 0 64 64" fill="none">
              <path d="M20 16L20 48" stroke="white" strokeWidth="5" strokeLinecap="round" />
              <path d="M20 32L40 16" stroke="white" strokeWidth="5" strokeLinecap="round" />
              <path d="M20 32L40 48" stroke="white" strokeWidth="5" strokeLinecap="round" />
              <circle cx="44" cy="20" r="2.5" fill="white" opacity="0.8" />
            </svg>
          </div>
          <h1 className="text-white text-2xl font-bold">Kai</h1>
        </motion.div>

        {/* Título y subtítulo */}
        <motion.div variants={itemVariants} className="mb-10">
          <h2 className="text-white text-3xl font-bold mb-3">Inicia sesión en Kai</h2>
          <p className="text-white/60 text-base">Elige cómo quieres continuar</p>
        </motion.div>

        {/* Botones de login */}
        <motion.div variants={itemVariants} className="space-y-3 mb-8">
          {/* Google */}
          <motion.button
            onClick={handleGoogleLogin}
            disabled={busy || !auth}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-white hover:bg-gray-100 transition-colors disabled:opacity-50"
          >
            <svg width="20" height="20" viewBox="0 0 24 24">
              <path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4" />
              <path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853" />
              <path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05" />
              <path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335" />
            </svg>
            <span className="text-black font-semibold text-base">Continuar con Google</span>
          </motion.button>

        </motion.div>

        {!auth && <p role="status" className="mb-5 text-sm text-amber-300">Esta versión aún no está conectada a Firebase.</p>}

        <form onSubmit={submitEmail} noValidate aria-busy={busy}>
          <motion.div variants={itemVariants} className="mb-4">
            <label htmlFor="login-email" className="mb-2 block text-sm text-white/70">Correo electrónico</label>
            <input
              id="login-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
              required
              disabled={busy}
              className="w-full rounded-2xl border border-white/10 bg-[#1C1C1E] px-5 py-4 text-white focus:outline-none focus:border-blue-500"
            />
          </motion.div>

          <motion.div variants={itemVariants} className="mb-4">
            <label htmlFor="login-password" className="mb-2 block text-sm text-white/70">Contraseña</label>
            <input
              id="login-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete={registering ? 'new-password' : 'current-password'}
              required
              disabled={busy}
              className="w-full rounded-2xl border border-white/10 bg-[#1C1C1E] px-5 py-4 text-white focus:outline-none focus:border-blue-500"
            />
          </motion.div>

          {/* Proveedor de IA: Gemini, OpenRouter o Mistral */}
          <motion.div variants={itemVariants} className="mb-4">
            <p className="text-white/40 text-xs mb-2 px-1">Proveedor de IA</p>
            <div className="grid grid-cols-3 gap-2">
              {(['gemini', 'openrouter', 'mistral'] as AiProvider[]).map((p) => (
                <button
                  key={p}
                  type="button"
                  onClick={() => setAiProvider(p)}
                  disabled={busy}
                  className={`py-3 px-2 rounded-xl text-sm font-semibold border transition-colors ${
                    aiProvider === p
                      ? 'bg-[#3B82F6] text-white border-[#3B82F6]'
                      : 'bg-[#1C1C1E] text-white/60 border-white/10 hover:bg-white/5'
                  }`}
                >
                  {p === 'gemini' ? 'Gemini' : p === 'openrouter' ? 'OpenRouter' : 'Mistral'}
                </button>
              ))}
            </div>
          </motion.div>

          {/* Campo de API key para hablar con Kai */}
          <motion.div variants={itemVariants} className="mb-4">
            <input
              type="password"
              value={apiKey}
              onChange={(e) => setApiKey(e.target.value)}
              autoComplete="off"
              aria-label="Clave del proveedor de IA"
              disabled={busy}
              placeholder={`API key de ${providerInfo(aiProvider).label} (${providerInfo(aiProvider).keyUrl})`}
              className="w-full py-4 px-5 rounded-2xl bg-[#1C1C1E] text-white/70 text-base border border-white/10 focus:outline-none focus:border-[#3B82F6]/50 transition-colors"
            />
            <p className="text-white/30 text-xs mt-2 px-1 leading-relaxed">
              Opcional para iniciar sesión. Para usar el chat, pega tu clave de {providerInfo(aiProvider).label} (gratis en {providerInfo(aiProvider).keyUrl}). Se guarda solo en este dispositivo y es lo que usa Kai para responder.
            </p>
          </motion.div>

          <motion.button
            variants={itemVariants}
            type="submit"
            disabled={busy}
            className="w-full rounded-2xl bg-gradient-to-r from-blue-500 to-blue-600 py-4 font-semibold text-white disabled:opacity-50"
          >
            {busy ? 'Espera un momento…' : registering ? 'Crear cuenta' : 'Iniciar sesión'}
          </motion.button>
          <div className="mt-4 flex flex-wrap justify-between gap-3 text-sm text-blue-300">
            <button type="button" disabled={busy} onClick={() => { setRegistering(!registering); setNotice(''); }}>
              {registering ? 'Ya tengo cuenta' : 'Crear una cuenta'}
            </button>
            {!registering && <button type="button" disabled={busy} onClick={resetPassword}>Olvidé mi contraseña</button>}
          </div>
        </form>

        {/* Texto legal */}
        <motion.p variants={itemVariants} className="text-center text-white/30 text-xs mt-6 px-4">
          Al continuar, aceptas los <span className="text-white/50 underline">Términos de Servicio</span> y la <span className="text-white/50 underline">Política de Privacidad</span> de Kai
        </motion.p>
      </motion.div>

      {/* Toast de notificación */}
      <AnimatePresence>
        {notice && (
          <motion.div
            initial={{ opacity: 0, y: 50, scale: 0.9 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 20, scale: 0.95 }}
            transition={{ type: 'spring', stiffness: 400, damping: 30 }}
            className="fixed bottom-8 left-1/2 -translate-x-1/2 z-50"
          >
            <div className="flex items-center gap-3 px-5 py-3.5 rounded-2xl bg-[#1C1C1E] border border-white/10 shadow-2xl">
              <div className="flex-shrink-0 w-8 h-8 rounded-full bg-blue-500/20 flex items-center justify-center">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#3B82F6" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <circle cx="12" cy="12" r="10" />
                  <line x1="12" y1="16" x2="12" y2="12" />

                </svg>
              </div>
              <p role="status" className="text-white text-sm font-medium">
                {notice}
              </p>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
