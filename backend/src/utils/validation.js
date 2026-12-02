function trimString(value) {
  return typeof value === 'string' ? value.trim() : '';
}

function isNonEmptyString(value, min = 1, max = Infinity) {
  if (typeof value !== 'string') return false;
  const length = value.trim().length;
  return length >= min && length <= max;
}

function isIntegerInRange(value, min, max) {
  if (value === undefined || value === null || value === '') return false;
  const number = Number(value);
  return Number.isInteger(number) && number >= min && number <= max;
}

function escapeLike(value) {
  return String(value).replace(/[\\%_]/g, '\\$&');
}

module.exports = {
  trimString,
  isNonEmptyString,
  isIntegerInRange,
  escapeLike
};
