export default function App() {
  return (
    <div className="min-h-screen bg-black flex flex-col font-['Inter',sans-serif]">
      {/* Header */}
      <header className="flex items-center justify-between px-5 pt-5 pb-4">
        {/* Menú hamburguesa */}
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
            <line x1="3" y1="6" x2="21" y2="6" />
            <line x1="3" y1="12" x2="21" y2="12" />
            <line x1="3" y1="18" x2="21" y2="18" />
          </svg>
        </button>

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

      {/* Sección de sugerencias */}
      <section className="px-5 pt-4">
        <p className="text-[#3B82F6] text-sm font-medium mb-3">
          Puede decir
        </p>
        <div className="flex flex-col gap-2.5">
          <SuggestionChip text="¿Cómo está el clima hoy?" />
          <SuggestionChip text="¿Qué hora es en Ciudad de México?" />
          <SuggestionChip text="Configura el modo No molestar de 11 PM a 6 AM" />
        </div>
      </section>

      {/* Espacio vacío */}
      <div className="flex-1" />

      {/* Input bar */}
      <div className="px-4 pb-6 pt-4">
        <div className="flex items-center bg-[#2A2A2A] rounded-full px-2 py-2 gap-2">
          {/* Ícono circular azul (micrófono/enviar) */}
          <button className="flex-shrink-0 w-10 h-10 rounded-full bg-[#3B82F6] flex items-center justify-center">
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
              <path d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z" />
              <path d="M19 10v2a7 7 0 0 1-14 0v-2" />
              <line x1="12" y1="19" x2="12" y2="22" />
            </svg>
          </button>

          {/* Placeholder */}
          <span className="flex-1 text-white/40 text-sm pl-2">
            Escribirle a Kai
          </span>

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
    </div>
  );
}

function SuggestionChip({ text }: { text: string }) {
  return (
    <button className="bg-[#2A2A2A] text-white text-sm px-4 py-3 rounded-2xl text-left w-full hover:bg-[#333333] transition-colors">
      {text}
    </button>
  );
}
