import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { androidVersion } from '../scripts/android-version.ts';

const config = readFileSync(new URL('../android/version.properties', import.meta.url), 'utf8');
test('successive builds advance both the display version and Android upgrade code', () => {
  assert.deepEqual(androidVersion(config, 6), { name: '1.1.0', code: 1100006 });
  assert.deepEqual(androidVersion(config, 7), { name: '1.1.1', code: 1100007 });
  assert.deepEqual(androidVersion(config, 8), { name: '1.1.2', code: 1100008 });
  assert.ok(androidVersion(config, 15).code > androidVersion(config, 8).code);
  assert.equal(androidVersion(config, 15).name, '1.1.9');
  assert.equal(androidVersion(config, 16).name, '1.1.10');
});
test('re-running one workflow keeps the same reproducible version', () => {
  assert.deepEqual(androidVersion(config, 7), androidVersion(config, 7));
});
test('invalid sequences and Android version overflow are rejected', () => {
  for (const sequence of [NaN, -1, 0, 5, 6.5, Infinity]) assert.throws(() => androidVersion(config, sequence));
  assert.throws(() => androidVersion(config.replace('1100000', '2100000000'), 6));
});
