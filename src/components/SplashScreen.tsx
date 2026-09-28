import { useEffect, useState } from 'react';

export default function SplashScreen() {
  const [isVisible, setIsVisible] = useState(false);

  useEffect(() => {
    // Activar animación de entrada
    setTimeout(() => setIsVisible(true), 100);
  }, []);

  return (
    <div className="min-h-screen bg-black flex items-center justify-center">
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
    </div>
  );
}
