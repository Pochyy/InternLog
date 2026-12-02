export const APP_TIMEZONE = import.meta.env?.VITE_APP_TIMEZONE || 'Asia/Manila';

function formatParts(date, timeZone) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23'
  }).formatToParts(date);

  const values = {};
  for (const part of parts) {
    if (part.type !== 'literal') {
      values[part.type] = part.value;
    }
  }
  return values;
}

export function getDateInTimeZone(date = new Date(), timeZone = APP_TIMEZONE) {
  const parts = formatParts(date, timeZone);
  return `${parts.year}-${parts.month}-${parts.day}`;
}

export function getTimePartsInTimeZone(date = new Date(), timeZone = APP_TIMEZONE) {
  const parts = formatParts(date, timeZone);
  return {
    hours: Number(parts.hour),
    minutes: Number(parts.minute),
    seconds: Number(parts.second)
  };
}

export function getTimeInTimeZone(date = new Date(), timeZone = APP_TIMEZONE) {
  const { hours, minutes } = getTimePartsInTimeZone(date, timeZone);
  return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}`;
}
