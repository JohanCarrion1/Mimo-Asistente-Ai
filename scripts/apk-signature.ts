export const MIMO_APPLICATION_ID = 'com.kai.app';
export const MIMO_ORIGINAL_CERTIFICATE = '6AC1D20FFC3DFF31D58C409165060D740F621098DC4407ADFA8AB514F45FC5EE';
export const MIMO_ORIGINAL_VERSION_CODE = 1;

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
  if (applicationId !== MIMO_APPLICATION_ID || !Number.isSafeInteger(versionCode) || versionCode <= MIMO_ORIGINAL_VERSION_CODE) {
    throw new Error('La actualización requiere el paquete original de Mimo y un código de versión mayor.');
  }
  return verifyCertificate(output, MIMO_ORIGINAL_CERTIFICATE);
}
