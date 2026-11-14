import { askKai } from './ai';
import { appendTurn, newConversation, readConversations, writeConversations, type Conversation } from './conversations';
import { useState, useEffect, useRef } from 'react';
import { onAuthStateChanged, signOut, getRedirectResult } from 'firebase/auth';
import { auth, firebaseEnabled } from './firebase';
import { AnimatePresence, motion } from 'framer-motion';
import SplashScreen from './components/SplashScreen';
import LoginScreen from './components/LoginScreen';
import WelcomeScreen from './components/WelcomeScreen';
import PermissionsScreen from './components/PermissionsScreen';
import SettingsScreen from './components/SettingsScreen';

export default function App() {
  const [currentScreen, setCurrentScreen] = useState<'splash' | 'login' | 'welcome' | 'permissions' | 'chat' | 'settings'>('splash');
  const [isDrawerOpen, setIsDrawerOpen] = useState(false);
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [activeId, setActiveId] = useState('');
  const [storageError, setStorageError] = useState(false);
  const messages = conversations.find(c => c.id === activeId)?.messages || [];
  const chatEnd = useRef<HTMLDivElement | null>(null);
  const session = useRef<string | null>(null);
  const pendingRequest = useRef<AbortController | null>(null);

  const activateSession = (id: string | null) => {
    if (session.current === id) return;
    pendingRequest.current?.abort();
    pendingRequest.current = null;
    session.current = id;
    setIsThinking(false);
    setInput('');
    setStorageError(false);
    const saved = id ? readConversations(id) : [];
    const initial = saved.length ? saved : [newConversation()];
    setConversations(id ? initial : []);
    setActiveId(id ? initial[0].id : '');
  };

  useEffect(() => {
    if (session.current) setStorageError(!writeConversations(session.current, conversations));
  }, [conversations]);

  useEffect(() => () => pendingRequest.current?.abort(), []);

  const startConversation = () => {
    const conversation = newConversation();
    setConversations(prev => [conversation, ...prev]);
    setActiveId(conversation.id);
    setIsDrawerOpen(false);
  };
  const [isThinking, setIsThinking] = useState(false);
  useEffect(() => {
    chatEnd.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages.length, isThinking, activeId]);

  const [input, setInput] = useState('');
  const [userEmail, setUserEmail] = useState<string | null>(() => localStorage.getItem('kai_last_user'));
  const hadUser = useRef(false);

  useEffect(() => {
    // Sin Firebase configurado (sin .env) no hay redirect que procesar.
    if (!firebaseEnabled || !auth) return;
    getRedirectResult(auth)
      .then((result) => {
        if (result?.user) {
          console.log("Login exitoso (redirect):", result.user.email);
        }
      })
      .catch((error: any) => {
        console.error("Error en redirect:", error.code, error.message);
      });
  }, []);

  useEffect(() => {
    if (!firebaseEnabled || !auth) return;
    const unsubscribe = onAuthStateChanged(auth, (user) => {
      if (user) {
        activateSession(user.uid);
        hadUser.current = true;
        sessionStorage.removeItem('kai_google_redirect_pending');
        localStorage.setItem('kai_last_user', user.email || user.uid);
        setUserEmail(user.email || user.uid);
        setCurrentScreen(localStorage.getItem('kai_onboarding_done') ? 'chat' : 'welcome');
      } else {
        activateSession(null);
        localStorage.removeItem('kai_last_user');
        setUserEmail(null);
        // Solo se vuelve al splash si había una sesión activa: si el usuario
        // nunca ha iniciado sesión, el flujo manual splash -> login se mantiene.
        if (hadUser.current) setCurrentScreen('splash');
      }
    });
    return unsubscribe;
  }, []);

  const handleSignOut = async () => {
    activateSession(null);
    try {
      if (auth) await signOut(auth);
    } catch (error) {
      console.error("Error al cerrar sesión:", error);
    } finally {
      localStorage.removeItem('kai_onboarding_done');
      localStorage.removeItem('kai_last_user');
      sessionStorage.removeItem('kai_google_redirect_pending');
      setUserEmail(null);
      setIsDrawerOpen(false);
      setCurrentScreen('splash');
    }
  };

  const handleAskKai = async (text: string) => {
    text = text.trim();
    if (!text || pendingRequest.current || !session.current || !activeId) return;
    const controller = new AbortController();
    pendingRequest.current = controller;
    const targetId = activeId;
    const owner = session.current;
    setIsThinking(true);
    setConversations(prev => appendTurn(prev, targetId, { role: 'user', text }));
    try {
      const reply = await askKai(text, messages, controller.signal);
      if (session.current === owner && !controller.signal.aborted) {
        setConversations(prev => appendTurn(prev, targetId, { role: 'kai', text: reply }));
      }
    } catch (error) {
      if (controller.signal.aborted || session.current !== owner) return;
      const detail = error instanceof Error && error.name === 'TimeoutError'
        ? 'La IA tardó demasiado. Intenta de nuevo.'
        : error instanceof Error ? error.message : 'Hubo un error, intenta de nuevo.';
      setConversations(prev => appendTurn(prev, targetId, { role: 'kai', text: detail.slice(0, 200) }));
    } finally {
      if (pendingRequest.current === controller) {
        pendingRequest.current = null;
        setIsThinking(false);
      }
    }
  };

  const handleSubmit = () => {
    const text = input.trim();
    if (!text || isThinking) return;
    setInput('');
    handleAskKai(text);
  };

  // Splash Screen
  if (currentScreen === 'splash') {
    return (
      <AnimatePresence mode="wait">
        <motion.div
          key="splash"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.3 }}
        >
          <SplashScreen onStart={() => setCurrentScreen('login')} />
        </motion.div>
      </AnimatePresence>
    );
  }

  // Login Screen
  if (currentScreen === 'login') {
    return (
      <AnimatePresence mode="wait">
        <motion.div
          key="login"
          initial={{ opacity: 0, x: 20 }}
          animate={{ opacity: 1, x: 0 }}
          exit={{ opacity: 0, x: -20 }}
          transition={{ duration: 0.3, ease: 'easeOut' }}
        >
          <LoginScreen onLogin={() => { activateSession('guest'); setUserEmail('prueba@kai.app'); setCurrentScreen('welcome'); }} />
        </motion.div>
      </AnimatePresence>
    );
  }

  // Welcome Screen
  if (currentScreen === 'welcome') {
    return (
      <AnimatePresence mode="wait">
        <motion.div
          key="welcome"
          initial={{ opacity: 0, x: 20 }}
          animate={{ opacity: 1, x: 0 }}
          exit={{ opacity: 0, x: -20 }}
          transition={{ duration: 0.3, ease: 'easeOut' }}
        >
          <WelcomeScreen onComplete={() => setCurrentScreen('permissions')} />
        </motion.div>
      </AnimatePresence>
    );
  }

  // Permissions Screen
  if (currentScreen === 'permissions') {
    return (
      <AnimatePresence mode="wait">
        <motion.div
          key="permissions"
          initial={{ opacity: 0, x: 20 }}
          animate={{ opacity: 1, x: 0 }}
          exit={{ opacity: 0, x: -20 }}
          transition={{ duration: 0.3, ease: 'easeOut' }}
        >
          <PermissionsScreen onComplete={() => setCurrentScreen('chat')} />
        </motion.div>
      </AnimatePresence>
    );
  }

  // Settings Screen
  if (currentScreen === 'settings') {
    return (
      <AnimatePresence mode="wait">
        <motion.div
          key="settings"
          initial={{ opacity: 0, x: 50 }}
          animate={{ opacity: 1, x: 0 }}
          exit={{ opacity: 0, x: 50 }}
          transition={{ duration: 0.3, ease: 'easeOut' }}
        >
          <SettingsScreen onBack={() => setCurrentScreen('chat')} onSignOut={handleSignOut} userEmail={userEmail} />
        </motion.div>
      </AnimatePresence>
    );
  }

  // Chat Screen
  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.3 }}
      className="h-[100dvh] bg-black flex flex-col font-['Inter',sans-serif] relative overflow-hidden"
    >
      {/* Overlay */}
      <AnimatePresence>
        {isDrawerOpen && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.3 }}
            className="fixed inset-0 bg-black/50 z-40"
            onClick={() => setIsDrawerOpen(false)}
          />
        )}
      </AnimatePresence>

      {/* Drawer */}
      <AnimatePresence>
        {isDrawerOpen && (
          <motion.div
            initial={{ x: '-100%' }}
            animate={{ x: 0 }}
            exit={{ x: '-100%' }}
            transition={{ type: 'spring', damping: 30, stiffness: 300 }}
            className="fixed top-0 left-0 h-full w-80 max-w-[85vw] bg-[#1C1C1E] z-50"
          >
            <DrawerContent conversations={conversations} activeId={activeId} onNewConversation={startConversation} onSelectConversation={(id) => { setActiveId(id); setIsDrawerOpen(false); }} onClose={() => setIsDrawerOpen(false)} onSettings={() => { setIsDrawerOpen(false); setCurrentScreen('settings'); }} onSignOut={handleSignOut} userEmail={userEmail} />
          </motion.div>
        )}
      </AnimatePresence>

      {/* Header */}
      <header className="flex items-center justify-between px-5 pt-5 pb-4">
        {/* Menú hamburguesa */}
        <motion.button
          onClick={() => setIsDrawerOpen(true)}
          whileTap={{ scale: 0.9 }}
          className="p-2 rounded-full hover:bg-white/5 transition-colors"
        >
          <svg
            width="24"
            height="24"
            viewBox="0 0 24 24"
            fill="none"
            stroke="white"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <line x1="3" y1="6" x2="21" y2="6" />
            <line x1="3" y1="12" x2="21" y2="12" />
            <line x1="3" y1="18" x2="21" y2="18" />
          </svg>
        </motion.button>

        {/* Nombre Kai con punto naranja */}
        <div className="flex items-center gap-2">
          <div className="w-2 h-2 rounded-full bg-orange-500" />
          <h1 className="text-white text-lg font-semibold tracking-wide">
            Kai
          </h1>
        </div>

        {/* Botón cerrar/minimizar */}
        <button className="p-2 rounded-full hover:bg-white/5 transition-colors">
          <svg
            width="24"
            height="24"
            viewBox="0 0 24 24"
            fill="none"
            stroke="white"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>
      </header>

      {storageError && <p role="alert" className="px-5 text-amber-300 text-sm">No se pudo guardar el historial en este navegador.</p>}
      {/* Mensajes de Kai */}
      {messages.length > 0 && (
        <section className="flex-1 min-h-0 px-5 py-4 space-y-3 overflow-y-auto">
          {messages.map((m, i) => (
            <motion.div
              key={i}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              className={`flex ${m.role === 'user' ? 'justify-end' : 'justify-start'}`}
            >
              <div className={`px-4 py-2 rounded-2xl text-sm max-w-[80%] ${
                m.role === 'user' ? 'bg-[#3B82F6] text-white' : 'bg-[#2A2A2A] text-white'
              }`}>
                {m.text}
              </div>
            </motion.div>
          ))}
          {isThinking && (
            <div className="flex justify-start">
              <div className="bg-[#2A2A2A] text-white text-sm px-4 py-2 rounded-2xl">
                Kai está pensando...
              </div>
            </div>
          )}
          <div ref={chatEnd} />
        </section>
      )}

      {/* Sección de sugerencias */}
      {messages.length === 0 && <section className="flex-1 min-h-0 px-5 pt-4 overflow-y-auto">
        <p className="text-[#3B82F6] text-sm font-medium mb-3">
          Puede decir
        </p>
        <div className="flex flex-col gap-2.5">
          <SuggestionChip text="¿Cómo está el clima hoy?" onClick={() => handleAskKai("¿Cómo está el clima hoy?")} />
          <SuggestionChip text="¿Qué hora es en Ciudad de México?" onClick={() => handleAskKai("¿Qué hora es en Ciudad de México?")} />
          <SuggestionChip text="Configura el modo No molestar de 11 PM a 6 AM" onClick={() => handleAskKai("Configura el modo No molestar de 11 PM a 6 AM")} />
        </div>
      </section>}

      {/* Input bar */}
      <div className="px-4 pb-6 pt-4">
        <div className="flex items-center bg-[#2A2A2A] rounded-full px-2 py-2 gap-2">
          {/* Botón enviar */}
          <button
            disabled={isThinking}
            aria-label="Enviar mensaje"
            onClick={handleSubmit}
            className="flex-shrink-0 w-10 h-10 rounded-full bg-[#3B82F6] flex items-center justify-center"
          >
            <svg
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="white"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <line x1="22" y1="2" x2="11" y2="13" />
              <polygon points="22 2 15 22 11 13 2 9 22 2" />
            </svg>
          </button>

          {/* Campo de texto */}
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') handleSubmit();
            }}
            placeholder="Escribirle a Kai"
            className="flex-1 bg-transparent text-white text-sm pl-2 outline-none placeholder:text-white/40"
          />

          {/* Ícono de micrófono */}
          <button className="flex-shrink-0 p-2.5 rounded-full hover:bg-white/5 transition-colors">
            <svg
              width="22"
              height="22"
              viewBox="0 0 24 24"
              fill="none"
              stroke="white"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z" />
              <path d="M19 10v2a7 7 0 0 1-14 0v-2" />
              <line x1="12" y1="19" x2="12" y2="22" />
              <line x1="8" y1="22" x2="16" y2="22" />
            </svg>
          </button>
        </div>
      </div>
    </motion.div>
  );
}

function SuggestionChip({ text, onClick }: { text: string; onClick?: () => void }) {
  return (
    <motion.button onClick={onClick}
      whileTap={{ scale: 0.97 }}
      className="bg-[#2A2A2A] text-white text-sm px-4 py-3 rounded-2xl text-left w-full hover:bg-[#333333] transition-colors"
    >
      {text}
    </motion.button>
  );
}

function DrawerContent({ onClose, onSettings, onSignOut, userEmail, conversations, activeId, onNewConversation, onSelectConversation }: {
  onClose: () => void; onSettings: () => void; onSignOut: () => void; userEmail: string | null;
  conversations: Conversation[]; activeId: string; onNewConversation: () => void; onSelectConversation: (id: string) => void;
}) {
  const [conversationsExpanded, setConversationsExpanded] = useState(true);



  return (
    <div className="h-full flex flex-col overflow-y-auto">
      {/* Header del drawer */}
      <div className="flex items-center justify-between px-5 pt-6 pb-4">
        <h2 className="text-white/70 text-lg font-medium">Kai</h2>
        <div className="flex items-center gap-3">
          {/* Ícono de ajustes con punto naranja */}
          <button onClick={onSettings} className="p-2 rounded-full hover:bg-white/5 transition-colors relative">
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="white"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <circle cx="12" cy="12" r="3" />
              <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z" />
            </svg>
            <div className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-orange-500" />
          </button>

          {/* Ícono de nueva conversación */}
          <button onClick={onNewConversation} aria-label="Nueva conversación" className="p-2 rounded-full hover:bg-white/5 transition-colors">
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="white"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
              <line x1="12" y1="8" x2="12" y2="14" />
              <line x1="9" y1="11" x2="15" y2="11" />
            </svg>
          </button>

          {/* Botón cerrar */}
          <button
            onClick={onClose}
            className="p-2 rounded-full hover:bg-white/5 transition-colors"
          >
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="white"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <line x1="18" y1="6" x2="6" y2="18" />
              <line x1="6" y1="6" x2="18" y2="18" />
            </svg>
          </button>
        </div>
      </div>

      {/* Sección Avisos */}
      <button className="flex items-center gap-3 px-5 py-3 hover:bg-white/5 transition-colors">
        <svg
          width="20"
          height="20"
          viewBox="0 0 24 24"
          fill="none"
          stroke="white"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M3 11l18-5v12L3 14v-3z" />
          <path d="M11.6 16.8a3 3 0 1 1-5.8-1.6" />
        </svg>
        <span className="text-white text-sm">Avisos</span>
      </button>

      {/* Botón Conversación nueva (destacado) */}
      <button onClick={onNewConversation} className="flex items-center gap-3 px-5 py-3 mx-3 my-2 rounded-xl bg-[#3B82F6]/20 hover:bg-[#3B82F6]/30 transition-colors">
        <svg
          width="20"
          height="20"
          viewBox="0 0 24 24"
          fill="none"
          stroke="#3B82F6"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
          <line x1="12" y1="8" x2="12" y2="14" />
          <line x1="9" y1="11" x2="15" y2="11" />
        </svg>
        <span className="text-[#3B82F6] text-sm font-medium">Conversación nueva</span>
      </button>

      {/* Sección Conversaciones */}
      <div className="mt-4">
        <button
          onClick={() => setConversationsExpanded(!conversationsExpanded)}
          className="flex items-center justify-between w-full px-5 py-3 hover:bg-white/5 transition-colors"
        >
          <span className="text-white/70 text-sm font-medium">Conversaciones</span>
          <svg
            width="16"
            height="16"
            viewBox="0 0 24 24"
            fill="none"
            stroke="white"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
            className={`transition-transform duration-200 ${conversationsExpanded ? 'rotate-180' : ''}`}
          >
            <polyline points="6 9 12 15 18 9" />
          </svg>
        </button>

        {/* Lista de historial */}
        {conversationsExpanded && (
          <div className="pb-4">
            {conversations.map((conversation) => (
              <button
                key={conversation.id}
                onClick={() => onSelectConversation(conversation.id)}
                aria-current={conversation.id === activeId}
                className="flex items-center w-full px-5 py-2.5 hover:bg-white/5 transition-colors text-left"
              >
                <span className="text-white/60 text-sm truncate">{conversation.title}</span>
              </button>
            ))}
          </div>
        )}
      </div>

      {/* Sesión activa */}
      {userEmail && (
        <div className="mt-auto px-3 pb-4">
          <div className="px-3 py-2 mb-2">
            <p className="text-white/40 text-xs truncate">{userEmail}</p>
          </div>
          <button
            onClick={onSignOut}
            className="w-full flex items-center gap-3 px-5 py-3 rounded-xl text-white/60 hover:text-white hover:bg-white/5 transition-colors"
          >
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
              <polyline points="16 17 21 12 16 7" />
              <line x1="21" y1="12" x2="9" y2="12" />
            </svg>
            <span className="text-sm">Cerrar sesión</span>
          </button>
        </div>
      )}
    </div>
  );
}

