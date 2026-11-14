import { existsSync, mkdirSync, readFileSync, writeFileSync, chmodSync } from 'node:fs';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';

// Development identity only. It must never be used for the production package.
const directory = join(process.env.RUNNER_TEMP!, 'mimo-preview-signing');
const keystore = join(directory, 'preview.jks');
const certFile = join(directory, 'certificate.sha256');
mkdirSync(directory, { recursive: true });
function keytool(args: string[]) {
  const result = spawnSync('keytool', args);
  if (result.status !== 0) throw new Error('No se pudo leer la firma de Mimo Pruebas');
  return result.stdout;
}
if (!existsSync(keystore)) {
  if (process.env.GITHUB_RUN_NUMBER !== '1') throw new Error('Falta la firma de pruebas conservada. No se creará otra identidad: restaurar la caché o migrar la clave a Secrets.');
  keytool(['-genkeypair', '-keystore', keystore, '-storetype', 'JKS', '-storepass', 'android', '-keypass', 'android',
    '-alias', 'androiddebugkey', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '3650', '-dname', 'CN=Mimo Preview Development']);
  chmodSync(keystore, 0o600);
  const cert = keytool(['-exportcert', '-keystore', keystore, '-storepass', 'android', '-alias', 'androiddebugkey']);
  writeFileSync(certFile, createHash('sha256').update(cert).digest('hex').toUpperCase());
}
if (!existsSync(certFile)) throw new Error('Falta la huella guardada de la firma de pruebas');
const prepare = spawnSync(process.execPath, ['scripts/prepare-signing.ts'], {
  env: { ...process.env, ANDROID_KEYSTORE_BASE64: readFileSync(keystore).toString('base64'), ANDROID_KEYSTORE_PASSWORD: 'android',
    ANDROID_KEY_ALIAS: 'androiddebugkey', ANDROID_KEY_PASSWORD: 'android', ANDROID_SIGNING_CERT_SHA256: readFileSync(certFile, 'utf8').trim() },
  stdio: 'inherit',
});
if (prepare.status !== 0) throw new Error('La identidad de Mimo Pruebas no coincide con su huella guardada');
