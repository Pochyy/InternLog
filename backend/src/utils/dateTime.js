const DAY_NAMES = [
  'Sunday',
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday'
];

function pad2(value) {
  return String(value).padStart(2, '0');
}

function formatDateUTC(date) {
  return `${date.getUTCFullYear()}-${pad2(date.getUTCMonth() + 1)}-${pad2(
    date.getUTCDate()
  )}`;
}

function parseDateParts(value) {
  if (typeof value !== 'string') {
    throw new TypeError('Date value must be a string.');
  }

  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) {
    throw new RangeError(`Invalid date string: ${value}`);
  }

  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const date = new Date(Date.UTC(year, month - 1, day));

  if (
    date.getUTCFullYear() !== year ||
    date.getUTCMonth() !== month - 1 ||
    date.getUTCDate() !== day
  ) {
    throw new RangeError(`Invalid calendar date: ${value}`);
  }

  return { year, month, day, date };
}

/**
 * Returns YYYY-MM-DD for the given instant in the requested time zone.
 * Using formatToParts avoids locale-dependent separator output.
 */
function getDateInTimeZone(date = new Date(), timeZone = 'Asia/Manila') {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(date);

  const values = {};
  for (const part of parts) {
    if (part.type !== 'literal') {
      values[part.type] = part.value;
    }
  }

  return `${values.year}-${values.month}-${values.day}`;
}

function isValidDateString(value) {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return false;
  }

  try {
    parseDateParts(value);
    return true;
  } catch {
    return false;
  }
}

function isValidTimeString(value) {
  return typeof value === 'string' && /^([01]\d|2[0-3]):[0-5]\d$/.test(value);
}

function timeToMinutes(value) {
  if (!isValidTimeString(value)) {
    throw new RangeError(`Invalid time string: ${value}`);
  }

  const [hours, minutes] = value.split(':').map(Number);
  return hours * 60 + minutes;
}

function minutesToHours(minutes) {
  return Math.round((Number(minutes) / 60) * 100) / 100;
}

function addDays(dateString, days) {
  const { date } = parseDateParts(dateString);
  date.setUTCDate(date.getUTCDate() + Number(days));
  return formatDateUTC(date);
}

function getDayName(dateString) {
  const { date } = parseDateParts(dateString);
  return DAY_NAMES[date.getUTCDay()];
}

/**
 * Monday-based week start. Sunday belongs to the week that began the prior Monday.
 */
function getWeekStart(dateString) {
  const { date } = parseDateParts(dateString);
  const daysSinceMonday = (date.getUTCDay() + 6) % 7;
  date.setUTCDate(date.getUTCDate() - daysSinceMonday);
  return formatDateUTC(date);
}

function compareDateStrings(a, b) {
  if (a === b) return 0;
  return a < b ? -1 : 1;
}

module.exports = {
  DAY_NAMES,
  getDateInTimeZone,
  isValidDateString,
  isValidTimeString,
  timeToMinutes,
  minutesToHours,
  addDays,
  getDayName,
  getWeekStart,
  compareDateStrings
};
