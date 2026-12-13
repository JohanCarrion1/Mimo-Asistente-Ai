import { test } from 'node:test';
import assert from 'node:assert/strict';
import { MIMO_ORIGINAL_CERTIFICATE, verifyCertificate, verifyMimoUpdate } from '../scripts/apk-signature.ts';
const fingerprint = 'AB'.repeat(32);
test('certificate verification handles old and new apksigner output labels', () => {
  for (const label of ['Signer #1', 'Signer #1 (minSdkVersion=24, maxSdkVersion=2147483647)', 'Signer (minSdkVersion=26, maxSdkVersion=35)']) {
    assert.equal(verifyCertificate(`${label} certificate SHA-256 digest: ${fingerprint.toLowerCase()}\n`, fingerprint), fingerprint);
  }
});
test('certificate mismatch, additional unknown signer, and missing certificate are rejected', () => {
  assert.throws(() => verifyCertificate('Verified', fingerprint));
  assert.throws(() => verifyCertificate(`Signer #1 certificate SHA-256 digest: ${'CD'.repeat(32)}`, fingerprint));
  assert.throws(() => verifyCertificate(`Signer #1 certificate SHA-256 digest: ${fingerprint}\nSigner #2 certificate SHA-256 digest: ${'CD'.repeat(32)}`, fingerprint));
});

test('an update must use the installed app package, original certificate, and a higher version code', () => {
  const original = `Signer #1 certificate SHA-256 digest: ${MIMO_ORIGINAL_CERTIFICATE}`;
  assert.equal(verifyMimoUpdate(original, 'com.kai.app', 1100006), MIMO_ORIGINAL_CERTIFICATE);
  assert.throws(() => verifyMimoUpdate(original, 'com.kai.app.preview', 1100006));
  assert.throws(() => verifyMimoUpdate(original, 'com.kai.app', 1));
  assert.throws(() => verifyMimoUpdate(`Signer #1 certificate SHA-256 digest: ${fingerprint}`, 'com.kai.app', 1100006));
});
