import { motion } from 'framer-motion';

interface SplashScreenProps {
  onStart: () => void;
}

export default function SplashScreen({ onStart }: SplashScreenProps) {
  return (
    <div className="min-h-screen bg-black flex items-center justify-center">
      <div className="flex flex-col items-center gap-10">
        {/* Texto BIENVENIDO */}
        <motion.h2
          initial={{ opacity: 0, y: -20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.6, ease: 'easeOut' }}
          className="text-white text-xl font-semibold tracking-[0.2em] uppercase"
        >
          BIENVENIDO
        </motion.h2>

        {/* Icono de la aplicación */}
        <motion.div
          initial={{ opacity: 0, scale: 0.75 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{ duration: 0.6, ease: 'easeOut', delay: 0.1 }}
        >
          <div className="relative w-32 h-32 rounded-[28px] bg-gradient-to-br from-blue-500 via-blue-600 to-purple-600 flex items-center justify-center shadow-2xl">
            {/* Efecto de brillo */}
            <div className="absolute inset-0 rounded-[28px] bg-gradient-to-br from-white/20 to-transparent" />
            
            {/* Letra K estilizada */}
            <svg
              width="64"
              height="64"
              viewBox="0 0 64 64"
              fill="none"
              className="relative z-10"
            >
              {/* K moderna y abstracta */}
              <path
                d="M20 16L20 48"
                stroke="white"
                strokeWidth="5"
                strokeLinecap="round"
              />
              <path
                d="M20 32L40 16"
                stroke="white"
                strokeWidth="5"
                strokeLinecap="round"
              />
              <path
                d="M20 32L40 48"
                stroke="white"
                strokeWidth="5"
                strokeLinecap="round"
              />
              {/* Detalle decorativo */}
              <circle cx="44" cy="20" r="2.5" fill="white" opacity="0.8" />
            </svg>
          </div>
        </motion.div>

        {/* Texto descriptivo */}
        <motion.p
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.6, ease: 'easeOut', delay: 0.3 }}
          className="text-white/70 text-base font-light tracking-wide"
        >
          Tu asistente inteligente
        </motion.p>

        {/* Botón Empezar */}
        <motion.button
          onClick={onStart}
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.6, ease: 'easeOut', delay: 0.5 }}
          whileTap={{ scale: 0.95 }}
          className="px-12 py-4 rounded-full bg-gradient-to-r from-blue-500 to-blue-600 text-white font-semibold text-base hover:from-blue-600 hover:to-blue-700 transition-colors duration-200 shadow-lg shadow-blue-500/20"
        >
          Empezar
        </motion.button>
      </div>
    </div>
  );
}
