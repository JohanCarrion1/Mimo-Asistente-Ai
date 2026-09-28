import { useState } from 'react';
import { motion } from 'framer-motion';
import { signInWithPopup, signInWithRedirect, getRedirectResult } from 'firebase/auth';
import { auth, googleProvider, facebookProvider, twitterProvider } from '../firebase';

interface LoginScreenProps {
  onLogin: () => void;
}

export default function LoginScreen({ onLogin }: LoginScreenProps) {
  const [loading, setLoading] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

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

  const handleGoogleLogin = async () => {
    setLoading('google');
    setError(null);
    try {
      await signInWithPopup(auth, googleProvider);
      onLogin();
    } catch (err: any) {
      console.error('Error en login con Google:', err);
      if (err.code === 'auth/popup-closed-by-user') {
        setError('Ventana de inicio de sesión cerrada');
      } else if (err.code === 'auth/cancelled-popup-request') {
        setError('Solicitud de inicio de sesión cancelada');
      } else {
        setError('Error al iniciar sesión con Google. Intenta de nuevo.');
      }
      setLoading(null);
    }
  };

  const handleTwitterLogin = async () => {
    setLoading('twitter');
    setError(null);
    try {
      await signInWithPopup(auth, twitterProvider);
      onLogin();
    } catch (err: any) {
      console.error('Error en login con X:', err);
      if (err.code === 'auth/popup-closed-by-user') {
        setError('Ventana de inicio de sesión cerrada');
      } else if (err.code === 'auth/cancelled-popup-request') {
        setError('Solicitud de inicio de sesión cancelada');
      } else {
        setError('Error al iniciar sesión con X. Intenta de nuevo.');
      }
      setLoading(null);
    }
  };

  const handleFacebookLogin = async () => {
    setLoading('facebook');
    setError(null);
    try {
      await signInWithPopup(auth, facebookProvider);
      onLogin();
    } catch (err: any) {
      console.error('Error en login con Facebook:', err);
      if (err.code === 'auth/popup-closed-by-user') {
        setError('Ventana de inicio de sesión cerrada');
      } else if (err.code === 'auth/cancelled-popup-request') {
        setError('Solicitud de inicio de sesión cancelada');
      } else {
        setError('Error al iniciar sesión con Facebook. Intenta de nuevo.');
      }
      setLoading(null);
    }
  };

  const handleEmailLogin = () => {
    // Login simulado con email de prueba
    onLogin();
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

        {/* Mensaje de error */}
        {error && (
          <motion.div
            initial={{ opacity: 0, y: -10 }}
            animate={{ opacity: 1, y: 0 }}
            className="mb-4 p-4 rounded-2xl bg-red-500/10 border border-red-500/20"
          >
            <p className="text-red-400 text-sm">{error}</p>
          </motion.div>
        )}

        {/* Botones de login */}
        <motion.div variants={itemVariants} className="space-y-3 mb-8">
          {/* Google */}
          <motion.button
            onClick={handleGoogleLogin}
            disabled={loading !== null}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-white hover:bg-gray-100 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading === 'google' ? (
              <svg className="animate-spin h-5 w-5 text-black" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"></circle>
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
              </svg>
            ) : (
              <svg width="20" height="20" viewBox="0 0 24 24">
                <path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4" />
                <path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853" />
                <path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05" />
                <path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335" />
              </svg>
            )}
            <span className="text-black font-semibold text-base">
              {loading === 'google' ? 'Conectando...' : 'Continuar con Google'}
            </span>
          </motion.button>

          {/* X / Twitter */}
          <motion.button
            onClick={handleTwitterLogin}
            disabled={loading !== null}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-black border border-white/20 hover:bg-white/5 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading === 'twitter' ? (
              <svg className="animate-spin h-5 w-5 text-white" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"></circle>
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
              </svg>
            ) : (
              <svg width="18" height="18" viewBox="0 0 24 24" fill="white">
                <path d="M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-5.214-6.817L4.99 21.75H1.68l7.73-8.835L1.254 2.25H8.08l4.713 6.231zm-1.161 17.52h1.833L7.084 4.126H5.117z" />
              </svg>
            )}
            <span className="text-white font-semibold text-base">
              {loading === 'twitter' ? 'Conectando...' : 'Continuar con X'}
            </span>
          </motion.button>

          {/* Facebook */}
          <motion.button
            onClick={handleFacebookLogin}
            disabled={loading !== null}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-[#1877F2] hover:bg-[#166FE5] transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading === 'facebook' ? (
              <svg className="animate-spin h-5 w-5 text-white" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"></circle>
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
              </svg>
            ) : (
              <svg width="20" height="20" viewBox="0 0 24 24" fill="white">
                <path d="M24 12.073c0-6.627-5.373-12-12-12s-12 5.373-12 12c0 5.99 4.388 10.954 10.125 11.854v-8.385H7.078v-3.47h3.047V9.43c0-3.007 1.792-4.669 4.533-4.669 1.312 0 2.686.235 2.686.235v2.953H15.83c-1.491 0-1.956.925-1.956 1.874v2.25h3.328l-.532 3.47h-2.796v8.385C19.612 23.027 24 18.062 24 12.073z" />
              </svg>
            )}
            <span className="text-white font-semibold text-base">
              {loading === 'facebook' ? 'Conectando...' : 'Continuar con Facebook'}
            </span>
          </motion.button>

          {/* Email */}
          <motion.button
            onClick={handleEmailLogin}
            disabled={loading !== null}
            whileTap={{ scale: 0.97 }}
            className="w-full flex items-center justify-center gap-3 py-4 px-6 rounded-2xl bg-[#2A2A2A] hover:bg-[#333333] transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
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
            value="prueba@kai.app"
            readOnly
            className="w-full py-4 px-5 rounded-2xl bg-[#1C1C1E] text-white/70 text-base border border-white/10 focus:outline-none focus:border-[#3B82F6]/50 transition-colors"
          />
        </motion.div>

        {/* Botón de continuar con email de prueba */}
        <motion.button
          variants={itemVariants}
          onClick={handleEmailLogin}
          disabled={loading !== null}
          whileTap={{ scale: 0.97 }}
          className="w-full py-4 rounded-2xl bg-gradient-to-r from-blue-500 to-blue-600 text-white font-semibold text-base hover:from-blue-600 hover:to-blue-700 transition-colors shadow-lg shadow-blue-500/20 disabled:opacity-50 disabled:cursor-not-allowed"
        >
          Continuar con correo de prueba
        </motion.button>

        {/* Texto legal */}
        <motion.p variants={itemVariants} className="text-center text-white/30 text-xs mt-6 px-4">
          Al continuar, aceptas los <span className="text-white/50 underline">Términos de Servicio</span> y la <span className="text-white/50 underline">Política de Privacidad</span> de Kai
        </motion.p>
      </motion.div>
    </div>
  );
}
