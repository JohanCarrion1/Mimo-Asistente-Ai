import { test } from 'node:test';
import assert from 'node:assert/strict';
import { verifyCertificate } from '../scripts/apk-signature.ts';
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
