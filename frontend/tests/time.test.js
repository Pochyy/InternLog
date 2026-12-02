import test from 'node:test';
import assert from 'node:assert/strict';
import {
  getDateInTimeZone,
  getTimeInTimeZone,
  getTimePartsInTimeZone
} from '../src/time.js';

test('Manila date crosses the UTC boundary correctly', () => {
  assert.equal(getDateInTimeZone(new Date('2026-12-02T16:30:00Z')), '2026-12-03');
});

test('Manila time is returned in 24-hour HH:MM format', () => {
  assert.equal(getTimeInTimeZone(new Date('2026-12-02T16:30:00Z')), '00:30');
});

test('Manila time parts include seconds for the elapsed timer', () => {
  const parts = getTimePartsInTimeZone(new Date('2026-12-02T16:30:45Z'));
  assert.deepEqual(parts, { hours: 0, minutes: 30, seconds: 45 });
});
