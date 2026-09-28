import { useEffect, useState } from 'react';

interface SplashScreenProps {
  onStart: () => void;
}

export default function SplashScreen({ onStart }: SplashScreenProps) {
  const [isVisible, setIsVisible] = useState(false);
  const [showButton, setShowButton] = useState(false);

  useEffect(() => {
    // Activar animación de entrada del icono
    setTimeout(() => setIsVisible(true), 100);
    
    // Mostrar el botón después de 1 segundo
    setTimeout(() => setShowButton(true), 1000);
  }, []);

  return (
    <div className="min-h-screen bg-black flex items-center justify-center">
      <div className="flex flex-col items-center gap-10">
        {/* Texto BIENVENIDO */}
        <h2
          className={`text-white text-xl font-semibold tracking-[0.2em] uppercase transition-all duration-700 ease-out ${
            isVisible ? 'opacity-100 translate-y-0' : 'opacity-0 -translate-y-2'
          }`}
        >
          BIENVENIDO
        </h2>

        <div
          className={`transition-all duration-700 ease-out ${
            isVisible ? 'opacity-100 scale-100' : 'opacity-0 scale-75'
          }`}
        >
          {/* Icono de la aplicación */}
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
        </div>

        {/* Texto descriptivo */}
        <p
          className={`text-white/70 text-base font-light tracking-wide transition-all duration-700 delay-300 ${
            isVisible ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-2'
          }`}
        >
          Tu asistente inteligente
        </p>

        {/* Botón Empezar */}
        <button
          onClick={onStart}
          className={`px-12 py-4 rounded-full bg-gradient-to-r from-blue-500 to-blue-600 text-white font-semibold text-base hover:from-blue-600 hover:to-blue-700 transition-all duration-500 active:scale-[0.98] shadow-lg shadow-blue-500/20 ${
            showButton ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-4'
          }`}
        >
          Empezar
        </button>
      </div>
    </div>
  );
}
