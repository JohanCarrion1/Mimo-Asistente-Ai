import { readFileSync, appendFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

export function androidVersion(config: string, sequence: number) {
  const values = Object.fromEntries(config.split(/\r?\n/).filter(l => l.includes('=') && !l.trim().startsWith('#')).map(l => l.trim().split('=')));
  const parts = /^(\d+)\.(\d+)\.(\d+)$/.exec(values.versionName || '');
  const baseCode = Number(values.versionCode);
  const start = Number(values.sequenceStart);
  if (!parts || !Number.isSafeInteger(baseCode) || baseCode < 1 || !Number.isSafeInteger(start) || start < 1 ||
      !Number.isSafeInteger(sequence) || sequence < start) throw new Error('Configuración o secuencia de versión inválida');
  const patch = Number(parts[3]) + sequence - start;
  const code = baseCode + sequence;
  if (!Number.isSafeInteger(patch) || code > 2100000000) throw new Error('Versión fuera del rango permitido por Android');
  return { name: `${parts[1]}.${parts[2]}.${patch}`, code };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const version = androidVersion(readFileSync('android/version.properties', 'utf8'), Number(process.env.GITHUB_RUN_NUMBER));
  if (!process.env.GITHUB_ENV) throw new Error('Falta GITHUB_ENV');
  appendFileSync(process.env.GITHUB_ENV, `MIMO_VERSION_NAME=${version.name}\nMIMO_VERSION_CODE=${version.code}\n`);
  console.log(`Mimo ${version.name} (versionCode ${version.code})`);
}
