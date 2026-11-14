import { appendFileSync, mkdirSync, writeFileSync, chmodSync } from 'node:fs';
import { join } from 'node:path';
import { randomUUID, createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';

const fields = ['ANDROID_KEYSTORE_BASE64', 'ANDROID_KEYSTORE_PASSWORD', 'ANDROID_KEY_ALIAS', 'ANDROID_KEY_PASSWORD', 'ANDROID_SIGNING_CERT_SHA256'];
const provided = fields.filter(key => process.env[key]);
if (provided.length > 0 && provided.length !== fields.length) throw new Error('Configuración de firma incompleta: se necesitan el keystore, sus contraseñas, el alias y la huella SHA-256 original.');
const publishable = provided.length === fields.length;
const directory = process.env.RUNNER_TEMP;
if (!directory || !process.env.GITHUB_ENV || !process.env.GITHUB_OUTPUT) throw new Error('Falta el entorno de GitHub Actions');
mkdirSync(directory, { recursive: true });
const file = join(directory, 'mimo-signing.keystore');
const storePassword = publishable ? process.env.ANDROID_KEYSTORE_PASSWORD! : randomUUID();
const keyPassword = publishable ? process.env.ANDROID_KEY_PASSWORD! : storePassword;
const alias = publishable ? process.env.ANDROID_KEY_ALIAS! : 'validation-only';
for (const value of [storePassword, keyPassword]) {
  if (/[\r\n]/.test(value)) throw new Error('Contraseña con saltos de línea no admitida');
  console.log(`::add-mask::${value}`);
}
const commandEnv = { ...process.env, MIMO_STORE_PASSWORD: storePassword, MIMO_KEY_PASSWORD: keyPassword };
function keytool(args: string[]) {
  const result = spawnSync('keytool', args, { env: commandEnv });
  if (result.status !== 0) throw new Error('No se pudo leer o preparar la clave de firma; revisa el alias y las contraseñas.');
  return result.stdout;
}
if (publishable) {
  writeFileSync(file, Buffer.from(process.env.ANDROID_KEYSTORE_BASE64!, 'base64'), { mode: 0o600 });
} else {
  keytool(['-genkeypair', '-keystore', file, '-storetype', 'JKS', '-storepass:env', 'MIMO_STORE_PASSWORD',
    '-keypass:env', 'MIMO_KEY_PASSWORD', '-alias', alias, '-keyalg', 'RSA', '-keysize', '2048', '-validity', '2', '-dname', 'CN=Mimo validation only']);
  console.log('::warning::No hay clave permanente configurada. Se compila solo para validar; NO se publicará un APK instalable.');
}
chmodSync(file, 0o600);
const certificate = keytool(['-exportcert', '-keystore', file, '-storepass:env', 'MIMO_STORE_PASSWORD', '-alias', alias]);
const fingerprint = createHash('sha256').update(certificate).digest('hex').toUpperCase();
if (publishable && fingerprint !== process.env.ANDROID_SIGNING_CERT_SHA256!.replace(/[:\s]/g, '').toUpperCase()) {
  throw new Error('La firma no coincide con la huella SHA-256 esperada. Se bloquea la generación de una actualización incompatible.');
}
// Validate the private key too; exporting a certificate alone does not prove it is usable.
const check = spawnSync('keytool', ['-certreq', '-keystore', file, '-storepass:env', 'MIMO_STORE_PASSWORD',
  '-keypass:env', 'MIMO_KEY_PASSWORD', '-alias', alias], { env: commandEnv });
if (check.status !== 0) throw new Error('La clave privada no está disponible o la contraseña de la clave no es válida.');
for (const [name, value] of Object.entries({
  MIMO_SIGNING_STORE_FILE: file, MIMO_SIGNING_STORE_PASSWORD: storePassword,
  MIMO_SIGNING_KEY_ALIAS: alias, MIMO_SIGNING_KEY_PASSWORD: keyPassword,
  MIMO_SIGNING_CERT_SHA256: fingerprint,
})) {
  if (/[\r\n]/.test(value)) throw new Error('Valor de firma inválido');
  appendFileSync(process.env.GITHUB_ENV, `${name}=${value}\n`);
}
appendFileSync(process.env.GITHUB_OUTPUT, `publishable=${publishable}\n`);
console.log(`Certificado SHA-256: ${fingerprint}`);
