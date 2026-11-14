import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { androidVersion } from '../scripts/android-version.ts';

const config = readFileSync(new URL('../android/version.properties', import.meta.url), 'utf8');
test('successive builds advance both the display version and Android upgrade code', () => {
  assert.deepEqual(androidVersion(config, 3), { name: '1.1.0', code: 1100003 });
  assert.deepEqual(androidVersion(config, 4), { name: '1.1.1', code: 1100004 });
  assert.deepEqual(androidVersion(config, 5), { name: '1.1.2', code: 1100005 });
  assert.ok(androidVersion(config, 12).code > androidVersion(config, 5).code);
  assert.equal(androidVersion(config, 12).name, '1.1.9');
  assert.equal(androidVersion(config, 13).name, '1.1.10');
});
test('re-running one workflow keeps the same reproducible version', () => {
  assert.deepEqual(androidVersion(config, 4), androidVersion(config, 4));
});
test('invalid sequences and Android version overflow are rejected', () => {
  for (const sequence of [NaN, -1, 0, 2, 3.5, Infinity]) assert.throws(() => androidVersion(config, sequence));
  assert.throws(() => androidVersion(config.replace('1100000', '2100000000'), 3));
});
