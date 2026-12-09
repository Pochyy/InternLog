package com.internlog.common;

import org.springframework.http.HttpStatus;

public final class PageParams {
    private PageParams() {
    }

    public static int page(int page) {
        if (page < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "page must be a positive integer.");
        }
        return page;
    }

    public static int limit(int limit, int max) {
        if (limit < 1 || limit > max) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "limit must be between 1 and " + max + ".");
        }
        return limit;
    }
}
