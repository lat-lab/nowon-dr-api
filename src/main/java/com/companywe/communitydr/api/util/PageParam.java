package com.companywe.communitydr.api.util;

import com.companywe.xergy.commons.Pagination;
import com.companywe.xergy.commons.PagingUtil;

/** 목록 조회의 page(0부터), limit 인자를 안전한 범위로 맞춘다 */
public final class PageParam {
    private static final int MAX_LIMIT = 100;

    private PageParam() {}

    public static Pagination of(int page, int limit) {
        return PagingUtil.toPagination(Math.max(page, 0), Math.min(Math.max(limit, 1), MAX_LIMIT));
    }
}
