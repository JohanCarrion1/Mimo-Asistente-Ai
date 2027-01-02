import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { androidVersion } from '../scripts/android-version.ts';

const config = readFileSync(new URL('../android/version.properties', import.meta.url), 'utf8');
test('successive builds advance both the display version and Android upgrade code', () => {
  assert.deepEqual(androidVersion(config, 1), { name: '1.2.3', code: 1200004 });
  assert.deepEqual(androidVersion(config, 2), { name: '1.2.4', code: 1200005 });
  assert.deepEqual(androidVersion(config, 3), { name: '1.2.5', code: 1200006 });
  assert.ok(androidVersion(config, 15).code > androidVersion(config, 8).code);
  assert.equal(androidVersion(config, 10).name, '1.2.12');
  assert.equal(androidVersion(config, 11).name, '1.2.13');
});
test('re-running one workflow keeps the same reproducible version', () => {
  assert.deepEqual(androidVersion(config, 7), androidVersion(config, 7));
});
test('invalid sequences and Android version overflow are rejected', () => {
  for (const sequence of [NaN, -1, 0, 6.5, Infinity]) assert.throws(() => androidVersion(config, sequence));
  assert.throws(() => androidVersion(config.replace('1200003', '2100000000'), 6));
});
