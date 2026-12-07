const DEFAULT_PAGE_SIZE = 50;
const DEFAULT_REPORT_PAGE_SIZE = 100;
const MAX_PAGE_SIZE = 200;

function parsePagination(query = {}, options = {}) {
  const defaultLimit = options.defaultLimit || DEFAULT_PAGE_SIZE;
  const maxLimit = options.maxLimit || MAX_PAGE_SIZE;

  const page = query.page === undefined ? 1 : Number(query.page);
  const limit = query.limit === undefined ? defaultLimit : Number(query.limit);

  if (!Number.isInteger(page) || page < 1) {
    throw new RangeError('page must be a positive integer.');
  }

  if (!Number.isInteger(limit) || limit < 1 || limit > maxLimit) {
    throw new RangeError(`limit must be between 1 and ${maxLimit}.`);
  }

  return { page, limit, offset: (page - 1) * limit };
}

function buildPagination(page, limit, total) {
  const totalPages = Math.max(1, Math.ceil(total / limit));
  return {
    page,
    limit,
    total,
    total_pages: totalPages,
    has_more: page < totalPages
  };
}

module.exports = {
  DEFAULT_PAGE_SIZE,
  DEFAULT_REPORT_PAGE_SIZE,
  MAX_PAGE_SIZE,
  parsePagination,
  buildPagination
};
