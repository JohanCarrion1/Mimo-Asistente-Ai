import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, readFileSync, writeFileSync, rmSync } from 'node:fs';
import { join } from 'node:path';
import { tmpdir } from 'node:os';
import { spawnSync } from 'node:child_process';

const fields = ['ANDROID_KEYSTORE_BASE64', 'ANDROID_KEYSTORE_PASSWORD', 'ANDROID_KEY_ALIAS', 'ANDROID_KEY_PASSWORD', 'ANDROID_SIGNING_CERT_SHA256'];
test('signing validates key continuity, blocks a wrong fingerprint, and never publishes temporary keys', () => {
  const directory = mkdtempSync(join(tmpdir(), 'mimo-signing-test-'));
  const envFile = join(directory, 'env');
  const outputFile = join(directory, 'output');
  const env = { ...process.env, RUNNER_TEMP: directory, GITHUB_ENV: envFile, GITHUB_OUTPUT: outputFile };
  for (const key of fields) delete env[key];
  const run = (extra = {}) => spawnSync(process.execPath, ['scripts/prepare-signing.ts'], { env: { ...env, ...extra }, encoding: 'utf8' });
  try {
    assert.equal(run().status, 0);
    assert.equal(readFileSync(outputFile, 'utf8').trim(), 'publishable=false');
    const values = Object.fromEntries(readFileSync(envFile, 'utf8').trim().split('\n').map(l => { const i = l.indexOf('='); return [l.slice(0, i), l.slice(i + 1)]; }));
    const permanent = {
      ANDROID_KEYSTORE_BASE64: readFileSync(values.MIMO_SIGNING_STORE_FILE).toString('base64'),
      ANDROID_KEYSTORE_PASSWORD: values.MIMO_SIGNING_STORE_PASSWORD,
      ANDROID_KEY_ALIAS: values.MIMO_SIGNING_KEY_ALIAS,
      ANDROID_KEY_PASSWORD: values.MIMO_SIGNING_KEY_PASSWORD,
      ANDROID_SIGNING_CERT_SHA256: values.MIMO_SIGNING_CERT_SHA256,
    };
    writeFileSync(outputFile, '');
    assert.equal(run({ ANDROID_KEY_ALIAS: 'incomplete' }).status, 1);
    assert.equal(run({ ...permanent, ANDROID_SIGNING_CERT_SHA256: '0'.repeat(64) }).status, 1);
    assert.equal(readFileSync(outputFile, 'utf8'), '');
    assert.equal(run(permanent).status, 0);
    assert.equal(readFileSync(outputFile, 'utf8').trim(), 'publishable=true');
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
});
