import { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'framer-motion';

interface LoginScreenProps {
  onLogin: () => void;
}

import { signInWithRedirect, getRedirectResult, GoogleAuthProvider, signInWithEmailAndPassword, createUserWithEmailAndPassword } from 'firebase/auth';
import { auth, firebaseEnabled } from '../firebase';
import { GEMINI_API_KEY_STORAGE, saveGeminiApiKey, getProvider, saveAiProvider, providerInfo, type AiProvider } from '../ai';

const GOOGLE_REDIRECT_PENDING_KEY = 'kai_google_redirect_pending';
const TEST_EMAIL = 'prueba@kai.app';

export default function LoginScreen({ onLogin }: LoginScreenProps) {
  const [showToast, setShowToast] = useState(false);
  const [toastMessage, setToastMessage] = useState('Kai conectado');
  const [email, setEmail] = useState(TEST_EMAIL);
  const [password, setPassword] = useState('');
  const [apiKey, setApiKey] = useState(() => localStorage.getItem(GEMINI_API_KEY_STORAGE) || '');
  const [aiProvider, setAiProvider] = useState<AiProvider>(() => getProvider());
  const [isAuthenticating, setIsAuthenticating] = useState(false);

  const persistApiKey = () => {
    saveGeminiApiKey(apiKey);
  };

  useEffect(() => {
    if (!firebaseEnabled || !auth) return;
    const redirectWasPending = sessionStorage.getItem(GOOGLE_REDIRECT_PENDING_KEY) === 'true';
    getRedirectResult(auth)
      .then((result) => {
        sessionStorage.removeItem(GOOGLE_REDIRECT_PENDING_KEY);
        if (result?.user) {
          // La navegación la resuelve el listener de App, que decide entre
          // 'welcome' y 'chat' según la bandera de onboarding.
          console.log("Login exitoso:", result.user.email);
        } else if (redirectWasPending) {
          // El redirect llegó pero Firebase no devolvió resultado: se perdió
          // porque el contexto no es seguro (http por IP) o el usuario canceló.
          console.warn(
            "Google Auth: se inició un redirect pero no hay resultado. " +
            "Verifica que la app se sirva por HTTPS o en localhost."
          );
        }
      })
      .catch((error: any) => {
        sessionStorage.removeItem(GOOGLE_REDIRECT_PENDING_KEY);
        console.error("Error en redirect:", error.code, error.message);
      });
  }, []);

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

  const showToastMessage = (message = 'Kai conectado') => {
    setToastMessage(message);
    setShowToast(true);
    setTimeout(() => setShowToast(false), 4000);
  };

  const handleGoogleLogin = async () => {
    if (!firebaseEnabled || !auth) {
      showToastMessage('Firebase no está configurado en este build. Usa el correo de prueba.');
      return;
    }
    persistApiKey();
    try {
      const provider = new GoogleAuthProvider();
      provider.addScope('email');
      provider.addScope('profile');
      // Flag para detectar el regreso del redirect en Android.
      sessionStorage.setItem(GOOGLE_REDIRECT_PENDING_KEY, 'true');
      await signInWithRedirect(auth, provider);
    } catch (error: any) {
      sessionStorage.removeItem(GOOGLE_REDIRECT_PENDING_KEY);
      console.error("Error en login con Google:", error.code, error.message);
      showToastMessage(
        error.code === 'auth/popup-blocked'
          ? 'El navegador bloqueó el inicio de sesión. Prueba con el correo electrónico.'
          : 'No pudimos iniciar sesión con Google. Prueba con el correo electrónico.'
      );
    }
  };

  const authenticateWithEmail = async () => {
    if (!firebaseEnabled || !auth) {
      showToastMessage('Firebase no está configurado en este build. Usa el correo de prueba.');
      return;
    }
    if (isAuthenticating) return;
    if (!email.trim() || !password) {
      showToastMessage('Escribe tu correo y tu contraseña.');
      return;
    }
    persistApiKey();

    setIsAuthenticating(true);
    try {
      try {
        await signInWithEmailAndPassword(auth, email.trim(), password);
      } catch (error: any) {
        // Si la cuenta no existe todavía, se registra en el mismo paso.
        if (error.code === 'auth/user-not-found' || error.code === 'auth/invalid-credential') {
          await createUserWithEmailAndPassword(auth, email.trim(), password);
        } else {
          throw error;
        }
      }
      setPassword('');
    } catch (error: any) {
      console.error("Error en login con email:", error.code, error.message);
      const message =
        error.code === 'auth/invalid-credential'
          ? 'Correo o contraseña incorrectos.'
          : error.code === 'auth/email-already-in-use'
            ? 'Ese correo ya tiene cuenta. Inicia sesión con tu contraseña.'
            : 'No pudimos iniciar sesión con correo. Intenta de nuevo.';
      showToastMessage(message);
    } finally {
      setIsAuthenticating(false);
    }
  };

  // TODO: Conectar OAuth de X/Twitter
  const handleXLogin = () => {
    // Placeholder para implementar autenticación con X/Twitter
    // Aquí se conectará la API de X OAuth
    showToastMessage();
  };

  // TODO: Conectar OAuth de Facebook
  const handleFacebookLogin = () => {
    // Placeholder para implementar autenticación con Facebook
    // Aquí se conectará la API de Facebook OAuth
    showToastMessage();
  };

  // Autenticación real con Firebase Auth usando el correo y contraseña de abajo
  const handleEmailLogin = () => {
    authenticateWithEmail();
  };

  // Si el campo sigue con el correo de prueba y no hay contraseña, mantiene el
  // login simulado de siempre; con cualquier otro correo usa Firebase Auth.
  const handleTestEmailLogin = () => {
    persistApiKey();
    if (email.trim() === TEST_EMAIL && !password) {
      localStorage.setItem('kai_last_user', email.trim() || TEST_EMAIL);
      onLogin();
      return;
    }
    authenticateWithEmail();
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
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-white hover:bg-gray-100 transition-colors"
          >
            <svg width="20" height="20" viewBox="0 0 24 24">
              <path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4" />
              <path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853" />
              <path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05" />
              <path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335" />
            </svg>
            <span className="text-black font-semibold text-base">Continuar con Google</span>
          </motion.button>

          {/* X / Twitter */}
          <motion.button
            onClick={handleXLogin}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-black border border-white/20 hover:bg-white/5 transition-colors"
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="white">
              <path d="M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-5.214-6.817L4.99 21.75H1.68l7.73-8.835L1.254 2.25H8.08l4.713 6.231zm-1.161 17.52h1.833L7.084 4.126H5.117z" />
            </svg>
            <span className="text-white font-semibold text-base">Continuar con X</span>
          </motion.button>

          {/* Facebook */}
          <motion.button
            onClick={handleFacebookLogin}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-[#1877F2] hover:bg-[#166FE5] transition-colors"
          >
            <svg width="20" height="20" viewBox="0 0 24 24" fill="white">
              <path d="M24 12.073c0-6.627-5.373-12-12-12s-12 5.373-12 12c0 5.99 4.388 10.954 10.125 11.854v-8.385H7.078v-3.47h3.047V9.43c0-3.007 1.792-4.669 4.533-4.669 1.312 0 2.686.235 2.686.235v2.953H15.83c-1.491 0-1.956.925-1.956 1.874v2.25h3.328l-.532 3.47h-2.796v8.385C19.612 23.027 24 18.062 24 12.073z" />
            </svg>
            <span className="text-white font-semibold text-base">Continuar con Facebook</span>
          </motion.button>

          {/* Email */}
          <motion.button
            onClick={handleEmailLogin}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-[#2A2A2A] hover:bg-[#333333] transition-colors"
          >
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z" />
              <polyline points="22,6 12,13 2,6" />
            </svg>
            <span className="text-white font-semibold text-base">Continuar con correo electrónico</span>
          </motion.button>
        </motion.div>

        {/* Separador */}
        <motion.div variants={itemVariants} className="flex items-center gap-4 mb-6">
          <div className="flex-1 h-px bg-white/10" />
          <span className="text-white/40 text-sm">O continúa con correo de prueba</span>
          <div className="flex-1 h-px bg-white/10" />
        </motion.div>

        {/* Campo de email de prueba */}
        <motion.div variants={itemVariants} className="mb-4">
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            autoComplete="email"
            placeholder={TEST_EMAIL}
            className="w-full py-4 px-5 rounded-2xl bg-[#1C1C1E] text-white/70 text-base border border-white/10 focus:outline-none focus:border-[#3B82F6]/50 transition-colors"
          />
        </motion.div>

        {/* Campo de contraseña para login real con Firebase Auth */}
        <motion.div variants={itemVariants} className="mb-4">
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            placeholder="Tu contraseña"
            className="w-full py-4 px-5 rounded-2xl bg-[#1C1C1E] text-white/70 text-base border border-white/10 focus:outline-none focus:border-[#3B82F6]/50 transition-colors"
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
                onClick={() => { setAiProvider(p); saveAiProvider(p); }}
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
            placeholder={`API key de ${providerInfo(aiProvider).label} (${providerInfo(aiProvider).keyUrl})`}
            className="w-full py-4 px-5 rounded-2xl bg-[#1C1C1E] text-white/70 text-base border border-white/10 focus:outline-none focus:border-[#3B82F6]/50 transition-colors"
          />
          <p className="text-white/30 text-xs mt-2 px-1 leading-relaxed">
            Pega tu API key de {providerInfo(aiProvider).label} (gratis en {providerInfo(aiProvider).keyUrl}). Se guarda solo en este dispositivo y es lo que usa Kai para responder.
          </p>
        </motion.div>

        {/* Botón de continuar con email de prueba - ÚNICO que navega */}
        <motion.button
          variants={itemVariants}
          onClick={handleTestEmailLogin}
          whileTap={{ scale: 0.97 }}
          className="w-full py-4 rounded-2xl bg-gradient-to-r from-blue-500 to-blue-600 text-white font-semibold text-base hover:from-blue-600 hover:to-blue-700 transition-colors shadow-lg shadow-blue-500/20"
        >
          Continuar con correo de prueba
        </motion.button>

        {/* Texto legal */}
        <motion.p variants={itemVariants} className="text-center text-white/30 text-xs mt-6 px-4">
          Al continuar, aceptas los <span className="text-white/50 underline">Términos de Servicio</span> y la <span className="text-white/50 underline">Política de Privacidad</span> de Kai
        </motion.p>
      </motion.div>

      {/* Toast de notificación */}
      <AnimatePresence>
        {showToast && (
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
              <p className="text-white text-sm font-medium">
                {toastMessage}
              </p>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
