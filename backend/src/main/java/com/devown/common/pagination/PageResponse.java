package com.devown.common.pagination;

import java.util.List;

public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> of(List<T> content, PageParams params, long totalElements) {
        int totalPages = (int) Math.ceil(totalElements / (double) params.size());
        return new PageResponse<>(content, params.page(), params.size(), totalElements, totalPages);
    }
}
