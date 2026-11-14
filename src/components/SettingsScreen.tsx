import { useState, useEffect } from 'react';
import { motion } from 'framer-motion';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

interface SettingsScreenProps {
  onBack: () => void;
  onSignOut: () => void;
  userEmail: string | null;
}

export default function SettingsScreen({ onBack, onSignOut, userEmail }: SettingsScreenProps) {
  const [sonicResponse, setSonicResponse] = useState(true);
  const [useWhileLocked, setUseWhileLocked] = useState(true);
  const [fullVoiceResponses, setFullVoiceResponses] = useState(true);
  const [receiveNews, setReceiveNews] = useState(false);
  const [installPrompt, setInstallPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [isInstalled, setIsInstalled] = useState(false);

  useEffect(() => {
    const onBeforeInstallPrompt = (event: Event) => {
      event.preventDefault();
      setInstallPrompt(event as BeforeInstallPromptEvent);
    };
    const onInstalled = () => {
      setIsInstalled(true);
      setInstallPrompt(null);
    };

    window.addEventListener('beforeinstallprompt', onBeforeInstallPrompt);
    window.addEventListener('appinstalled', onInstalled);

    if (window.matchMedia('(display-mode: standalone)').matches) {
      setIsInstalled(true);
    }

    return () => {
      window.removeEventListener('beforeinstallprompt', onBeforeInstallPrompt);
      window.removeEventListener('appinstalled', onInstalled);
    };
  }, []);

  const handleInstall = async () => {
    if (!installPrompt) return;
    await installPrompt.prompt();
    const choice = await installPrompt.userChoice;
    if (choice.outcome === 'accepted') {
      setIsInstalled(true);
    }
    setInstallPrompt(null);
  };

  return (
    <div className="min-h-screen bg-black flex flex-col font-['Inter',sans-serif]">
      {/* Header */}
      <header className="flex items-center gap-4 px-5 pt-5 pb-4">
        <button
          onClick={onBack}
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
            <polyline points="15 18 9 12 15 6" />
          </svg>
        </button>
        <h1 className="text-white text-xl font-semibold">Ajustes de Kai</h1>
      </header>

      {/* Contenido */}
      <div className="flex-1 overflow-y-auto px-5 pb-8">
        {/* Sección Cuenta */}
        <div className="bg-[#1C1C1E] rounded-2xl p-5 mb-4">
          <div className="flex items-center gap-4">
            <div className="w-12 h-12 rounded-full bg-gradient-to-br from-blue-500 to-purple-600 flex items-center justify-center">
              <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                <circle cx="12" cy="7" r="4" />
              </svg>
            </div>
            <div className="flex-1">
              <p className="text-white/60 text-sm">Cuenta</p>
              <p className="text-white font-medium">{userEmail || 'Invitado'}</p>
            </div>
          </div>
        </div>

        {/* Sección Voz */}
        <div className="bg-[#1C1C1E] rounded-2xl mb-4">
          <SettingsItem
            title="Registro de voz"
            onClick={() => {}}
          />
          <SettingsItem
            title="Idioma y estilo de voz"
            onClick={() => {}}
          />
          <SettingsToggleItem
            title="Respuesta sonora"
            enabled={sonicResponse}
            onChange={setSonicResponse}
          />
          <SettingsToggleItem
            title="Usar mientras está bloqueado"
            enabled={useWhileLocked}
            onChange={setUseWhileLocked}
          />
          <SettingsToggleItem
            title="Respuestas de voz completas"
            enabled={fullVoiceResponses}
            onChange={setFullVoiceResponses}
          />
        </div>

        {/* Sección Dispositivo */}
        <div className="bg-[#1C1C1E] rounded-2xl mb-4">
          <SettingsItem
            title="Ajustes del botón lateral"
            onClick={() => {}}
          />
          <SettingsItem
            title="Desvincular dispositivo"
            onClick={() => {}}
          />
        </div>

        {/* Sección Privacidad */}
        <div className="bg-[#1C1C1E] rounded-2xl mb-4">
          <SettingsItem
            title="Ajustes de privacidad"
            onClick={() => {}}
          />
          <SettingsItem
            title="Aviso de privacidad"
            onClick={() => {}}
          />
          <SettingsToggleItem
            title="Recibir novedades y ofertas"
            enabled={receiveNews}
            onChange={setReceiveNews}
          />
          <SettingsItem
            title="Permisos"
            onClick={() => {}}
          />
        </div>

        {/* Sección Inferior */}
        <div className="bg-[#1C1C1E] rounded-2xl">
          <SettingsItem
            title={isInstalled ? 'Kai instalado' : 'Instalar Kai'}
            onClick={handleInstall}
          />
          <SettingsItem
            title="Salir de Kai"
            onClick={onSignOut}
          />
          <SettingsItem
            title="Acerca de Kai"
            onClick={() => {}}
          />
          <SettingsItem
            title="Contáctenos"
            onClick={() => {}}
          />
        </div>
      </div>
    </div>
  );
}

function SettingsItem({
  title,
  onClick,
}: {
  title: string;
  onClick: () => void;
}) {
  return (
    <motion.button
      onClick={onClick}
      whileTap={{ scale: 0.98 }}
      className="w-full flex items-center justify-between px-5 py-4 hover:bg-white/5 transition-colors border-b border-white/5 last:border-b-0"
    >
      <span className="text-white text-base">{title}</span>
      <svg
        width="16"
        height="16"
        viewBox="0 0 24 24"
        fill="none"
        stroke="white"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
        opacity="0.3"
      >
        <polyline points="9 18 15 12 9 6" />
      </svg>
    </motion.button>
  );
}

function SettingsToggleItem({
  title,
  enabled,
  onChange,
}: {
  title: string;
  enabled: boolean;
  onChange: (value: boolean) => void;
}) {
  return (
    <div className="flex items-center justify-between px-5 py-4 border-b border-white/5 last:border-b-0">
      <span className="text-white text-base">{title}</span>
      <button
        onClick={() => onChange(!enabled)}
        className={`relative w-12 h-7 rounded-full transition-colors duration-200 ${
          enabled ? 'bg-[#3B82F6]' : 'bg-white/20'
        }`}
      >
        <motion.div
          layout
          transition={{ type: 'spring', stiffness: 500, damping: 30 }}
          className={`absolute top-0.5 w-6 h-6 rounded-full bg-white shadow-md ${
            enabled ? 'left-5' : 'left-0.5'
          }`}
        />
      </button>
    </div>
  );
}

