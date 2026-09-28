import { motion } from 'framer-motion';

interface PermissionsScreenProps {
  onComplete: () => void;
}

export default function PermissionsScreen({ onComplete }: PermissionsScreenProps) {
  const containerVariants = {
    hidden: { opacity: 0 },
    visible: {
      opacity: 1,
      transition: {
        staggerChildren: 0.08,
        delayChildren: 0.1,
      },
    },
  };

  const itemVariants = {
    hidden: { opacity: 0, y: 15 },
    visible: {
      opacity: 1,
      y: 0,
      transition: { duration: 0.4, ease: 'easeOut' },
    },
  };

  const requestPermissions = async () => {
    // Solicitar permisos reales del navegador
    const permissionRequests = [];

    // Micrófono
    if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
      permissionRequests.push(
        navigator.mediaDevices.getUserMedia({ audio: true }).catch(() => {})
      );
    }

    // Cámara
    if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
      permissionRequests.push(
        navigator.mediaDevices.getUserMedia({ video: true }).catch(() => {})
      );
    }

    // Ubicación
    if (navigator.geolocation) {
      permissionRequests.push(
        new Promise<void>((resolve) => {
          navigator.geolocation.getCurrentPosition(
            () => resolve(),
            () => resolve()
          );
        })
      );
    }

    // Esperar a que se completen todas las solicitudes (o fallen)
    await Promise.allSettled(permissionRequests);

    // Navegar al chat sin importar el resultado
    onComplete();
  };

  const permissions = [
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z" />
          <path d="M19 10v2a7 7 0 0 1-14 0v-2" />
          <line x1="12" y1="19" x2="12" y2="22" />
        </svg>
      ),
      title: "Micrófono",
      description: "Se usa para escuchar comandos de voz",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
          <line x1="16" y1="2" x2="16" y2="6" />
          <line x1="8" y1="2" x2="8" y2="6" />
          <line x1="3" y1="10" x2="21" y2="10" />
        </svg>
      ),
      title: "Calendario",
      description: "Se usa para revisar tu agenda y crear eventos",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z" />
          <circle cx="12" cy="13" r="4" />
        </svg>
      ),
      title: "Cámara",
      description: "Se usa para capturar imágenes y videos",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
          <circle cx="9" cy="7" r="4" />
          <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
          <path d="M16 3.13a4 4 0 0 1 0 7.75" />
        </svg>
      ),
      title: "Contactos",
      description: "Se usa para hacer llamadas y guardar contactos",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" />
          <circle cx="12" cy="10" r="3" />
        </svg>
      ),
      title: "Ubicación",
      description: "Se usa para recomendar lugares cercanos",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z" />
        </svg>
      ),
      title: "Teléfono",
      description: "Se usa para hacer y responder llamadas",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <rect x="3" y="3" width="18" height="18" rx="2" ry="2" />
          <circle cx="8.5" cy="8.5" r="1.5" />
          <polyline points="21 15 16 10 5 21" />
        </svg>
      ),
      title: "Fotos y videos",
      description: "Se usa para acceder a imágenes y videos",
    },
    {
      icon: (
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M9 18V5l12-2v13" />
          <circle cx="6" cy="18" r="3" />
          <circle cx="18" cy="16" r="3" />
        </svg>
      ),
      title: "Música y audio",
      description: "Se usa para controlar audio y música",
    },
  ];

  return (
    <div className="min-h-screen bg-black flex flex-col font-['Inter',sans-serif] px-6 py-8">
      {/* Título */}
      <motion.div
        initial={{ opacity: 0, y: -20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5, ease: 'easeOut' }}
        className="text-center mb-10"
      >
        <h1 className="text-white text-3xl font-bold">Kai usa estos permisos</h1>
      </motion.div>

      {/* Lista de permisos */}
      <motion.div
        variants={containerVariants}
        initial="hidden"
        animate="visible"
        className="flex-1 space-y-1 overflow-y-auto"
      >
        {permissions.map((permission, index) => (
          <motion.div
            key={index}
            variants={itemVariants}
            className="flex items-start gap-4 py-4"
          >
            <div className="flex-shrink-0 w-11 h-11 rounded-2xl bg-white/5 flex items-center justify-center">
              {permission.icon}
            </div>
            <div className="flex-1">
              <h3 className="text-white font-semibold text-base mb-0.5">
                {permission.title}
              </h3>
              <p className="text-white/50 text-sm leading-relaxed">
                {permission.description}
              </p>
            </div>
          </motion.div>
        ))}
      </motion.div>

      {/* Botón Continuar */}
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5, delay: 0.6 }}
        className="pt-6"
      >
        <motion.button
          onClick={requestPermissions}
          whileTap={{ scale: 0.97 }}
          className="w-full py-4 rounded-2xl bg-gradient-to-r from-blue-500 to-blue-600 text-white font-semibold text-base hover:from-blue-600 hover:to-blue-700 transition-colors shadow-lg shadow-blue-500/20"
        >
          Continuar
        </motion.button>
      </motion.div>
    </div>
  );
}
