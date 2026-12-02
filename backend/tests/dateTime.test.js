const test = require('node:test');
const assert = require('node:assert/strict');
const {
  getDateInTimeZone,
  isValidDateString,
  isValidTimeString,
  timeToMinutes,
  minutesToHours,
  addDays,
  getDayName,
  getWeekStart
} = require('../src/utils/dateTime');

test('Manila date crosses the UTC boundary correctly', () => {
  assert.equal(getDateInTimeZone(new Date('2026-12-02T16:30:00Z')), '2026-12-03');
});

test('rejects impossible calendar dates', () => {
  assert.equal(isValidDateString('2026-02-30'), false);
  assert.equal(isValidDateString('2026-12-02'), true);
});

test('validates 24-hour times', () => {
  assert.equal(isValidTimeString('08:00'), true);
  assert.equal(isValidTimeString('24:00'), false);
  assert.equal(isValidTimeString('8:00'), false);
});

test('converts times to minutes and back to hours', () => {
  assert.equal(timeToMinutes('08:30'), 510);
  assert.equal(minutesToHours(510), 8.5);
});

test('adds days across year boundaries', () => {
  assert.equal(addDays('2026-12-31', 1), '2027-01-01');
});

test('computes day names and Monday week starts', () => {
  assert.equal(getDayName('2026-12-02'), 'Wednesday');
  assert.equal(getWeekStart('2026-12-02'), '2026-11-30');
});
