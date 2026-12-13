export const MIMO_APPLICATION_ID = 'com.kai.app';
export const MIMO_RELEASE_CERTIFICATE = '72E7ED96FDED54610AFCEA92DE3608AB3E2911840E6F23B90B921857755CDF82';
export const MIMO_FIRST_RELEASE_VERSION_CODE = 1200000;

// Newer Android build-tools include SDK ranges in signer labels. Match the
// certificate field rather than depending on one presentation of that label.
export function verifyCertificate(output: string, expected: string): string {
  const fingerprints = [...output.matchAll(/certificate SHA-256 digest:[ \t]*([a-fA-F0-9:]+)/g)]
    .map(match => match[1].replace(/:/g, '').toUpperCase());
  const normalized = expected.replace(/[:\s]/g, '').toUpperCase();
  if (!/^[A-F0-9]{64}$/.test(normalized) || !fingerprints.length || fingerprints.some(value => value !== normalized)) {
    throw new Error(`La firma del APK no coincide. Esperada: ${normalized}; encontrada: ${fingerprints.join(', ') || 'ninguna'}`);
  }
  return normalized;
}


export function verifyMimoUpdate(output: string, applicationId: string, versionCode: number): string {
  if (applicationId !== MIMO_APPLICATION_ID || !Number.isSafeInteger(versionCode) || versionCode < MIMO_FIRST_RELEASE_VERSION_CODE) {
    throw new Error('El APK requiere el paquete de Mimo y un código válido para esta serie.');
  }
  return verifyCertificate(output, MIMO_RELEASE_CERTIFICATE);
}
