import { useState } from 'react';
import { motion } from 'framer-motion';

interface WelcomeScreenProps {
  onComplete: () => void;
}

export default function WelcomeScreen({ onComplete }: WelcomeScreenProps) {
  const [showLangSelector, setShowLangSelector] = useState(false);
  const [selectedLang, setSelectedLang] = useState('Español (Latinoamérica)');

  const handleStart = () => {
    localStorage.setItem('kai_onboarding_done', 'true');
    onComplete();
  };

  const containerVariants = {
    hidden: { opacity: 0 },
    visible: {
      opacity: 1,
      transition: {
        staggerChildren: 0.15,
        delayChildren: 0.2,
      },
    },
  };

  const itemVariants = {
    hidden: { opacity: 0, y: 20 },
    visible: {
      opacity: 1,
      y: 0,
      transition: { duration: 0.5, ease: 'easeOut' },
    },
  };

  const languages = [
    'Español (Latinoamérica)',
    'Español (España)',
    'English (US)',
    'English (UK)',
    'Português (Brasil)',
    'Français',
    'Deutsch',
    'Italiano',
  ];

  return (
    <div className="min-h-screen bg-black flex flex-col font-['Inter',sans-serif] relative">
      {/* Selector de idioma - arriba a la derecha */}
      <div className="px-5 pt-5">
        <button
          onClick={() => setShowLangSelector(!showLangSelector)}
          className="flex items-center gap-2 ml-auto px-3 py-1.5 rounded-full bg-white/5 hover:bg-white/10 transition-colors"
        >
          <svg
            width="14"
            height="14"
            viewBox="0 0 24 24"
            fill="none"
            stroke="white"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <circle cx="12" cy="12" r="10" />
            <line x1="2" y1="12" x2="22" y2="12" />
            <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
          </svg>
          <span className="text-white/70 text-xs">Idioma de Kai: {selectedLang}</span>
          <svg
            width="12"
            height="12"
            viewBox="0 0 24 24"
            fill="none"
            stroke="white"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <polyline points="6 9 12 15 18 9" />
          </svg>
        </button>

        {/* Dropdown de idiomas */}
        {showLangSelector && (
          <div className="absolute top-14 right-5 bg-[#1C1C1E] rounded-2xl shadow-2xl border border-white/10 overflow-hidden z-50 min-w-[260px]">
            <div className="p-2">
              {languages.map((lang) => (
                <button
                  key={lang}
                  onClick={() => {
                    setSelectedLang(lang);
                    setShowLangSelector(false);
                  }}
                  className={`w-full text-left px-4 py-2.5 rounded-xl text-sm transition-colors ${
                    selectedLang === lang
                      ? 'bg-[#3B82F6]/20 text-[#3B82F6]'
                      : 'text-white/70 hover:bg-white/5'
                  }`}
                >
                  {lang}
                </button>
              ))}
            </div>
          </div>
        )}
      </div>

      {/* Contenido principal */}
      <motion.div
        variants={containerVariants}
        initial="hidden"
        animate="visible"
        className="flex-1 flex flex-col items-center justify-center px-8 -mt-10"
      >
        {/* Nombre grande */}
        <motion.div variants={itemVariants} className="relative mb-10">
          <h1 className="text-7xl font-bold bg-gradient-to-br from-blue-400 via-blue-500 to-purple-500 bg-clip-text text-transparent">
            Kai
          </h1>
          {/* Punto naranja decorativo */}
          <div className="absolute -top-1 -right-3 w-3 h-3 rounded-full bg-orange-500" />
        </motion.div>

        {/* Bloques de información */}
        <div className="w-full max-w-md space-y-8">
          <motion.div variants={itemVariants}>
          <InfoBlock
            icon={
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#3B82F6" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <circle cx="11" cy="11" r="8" />
                <line x1="21" y1="21" x2="16.65" y2="16.65" />
              </svg>
            }
            title="Pregúntale cualquier cosa a Kai"
            description="Encuentra información en la web, en aplicaciones y en tu teléfono. Resuelve problemas de forma rápida y sencilla con soluciones personalizadas."
          />

          <InfoBlock
            icon={
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#3B82F6" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
              </svg>
            }
            title="Chatea con naturalidad"
            description="Habla como lo haces normalmente. Kai es lo suficientemente inteligente, adaptable y conversacional para entenderte y responder."
          />

          <InfoBlock
            icon={
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#3B82F6" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            }
            title="Kai está aquí para ayudarte"
            description="Kai siempre está listo. Simplemente presiona el botón o habla para comenzar. Disfruta de una experiencia inteligente y fluida."
          />
          </motion.div>
        </div>
      </motion.div>

      {/* Botón de continuar */}
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5, delay: 0.6 }}
        className="px-8 pb-10 pt-4"
      >
        <motion.button
          onClick={handleStart}
          whileTap={{ scale: 0.97 }}
          className="w-full py-4 rounded-2xl bg-gradient-to-r from-blue-500 to-blue-600 text-white font-semibold text-base hover:from-blue-600 hover:to-blue-700 transition-colors shadow-lg shadow-blue-500/20"
        >
          Comenzar
        </motion.button>
        <p className="text-center text-white/30 text-xs mt-3">
          Al continuar, aceptas los términos y condiciones de Kai
        </p>
      </motion.div>
    </div>
  );
}

function InfoBlock({
  icon,
  title,
  description,
}: {
  icon: React.ReactNode;
  title: string;
  description: string;
}) {
  return (
    <div className="flex gap-4">
      <div className="flex-shrink-0 w-11 h-11 rounded-2xl bg-[#3B82F6]/10 flex items-center justify-center">
        {icon}
      </div>
      <div className="flex-1">
        <h3 className="text-white font-semibold text-base mb-1">{title}</h3>
        <p className="text-white/50 text-sm leading-relaxed">{description}</p>
      </div>
    </div>
  );
}
