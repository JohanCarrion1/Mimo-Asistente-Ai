import { readdirSync, copyFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
import { MIMO_APPLICATION_ID, verifyCertificate, verifyMimoUpdate } from './apk-signature.ts';

const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT;
if (!sdk) throw new Error('Falta Android SDK');
const apk = 'android/app/build/outputs/apk/debug/app-debug.apk';
const tools = readdirSync(join(sdk, 'build-tools')).sort((a, b) => a.localeCompare(b, undefined, { numeric: true })).at(-1);
if (!tools) throw new Error('Falta Android build-tools');
function run(command: string, args: string[]) {
  const result = spawnSync(command, args, { encoding: 'utf8' });
  if (result.status !== 0) throw new Error(`No se pudo verificar el APK: ${command}`);
  return result.stdout.trim();
}
const info = run(join(sdk, 'build-tools', tools, 'aapt'), ['dump', 'badging', apk]);
const pkg = /^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'/m.exec(info);
if (!pkg || pkg[1] !== MIMO_APPLICATION_ID || pkg[2] !== process.env.MIMO_VERSION_CODE || pkg[3] !== process.env.MIMO_VERSION_NAME) {
  throw new Error('El APK no tiene el paquete o la versión esperados');
}
const signature = run(join(sdk, 'build-tools', tools, 'apksigner'), ['verify', '--verbose', '--print-certs', apk]);
const publishable = process.env.MIMO_PUBLISHABLE === 'true';
const fingerprint = publishable
  ? verifyMimoUpdate(signature, pkg[1], Number(pkg[2]))
  : verifyCertificate(signature, process.env.MIMO_SIGNING_CERT_SHA256 || '');
if (publishable) {
  mkdirSync('dist-android', { recursive: true });
  copyFileSync(apk, `dist-android/Mimo-${pkg[3]}.apk`);
  writeFileSync('dist-android/version.json', JSON.stringify({ applicationId: pkg[1], versionCode: Number(pkg[2]), versionName: pkg[3], certificateSha256: fingerprint }, null, 2));
}
console.log(`APK verificado: Mimo ${pkg[3]} (${pkg[2]}), firma ${fingerprint}`);
