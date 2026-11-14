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
