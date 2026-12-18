package com.ontology.common;

import lombok.Data;
import java.util.List;

@Data
public class PageResult<T> {
    private List<T> items;
    private Pagination pagination;

    @Data
    public static class Pagination {
        private int page;
        private int pageSize;
        private long total;
        private int totalPages;
    }

    public static <T> PageResult<T> of(List<T> items, int page, int pageSize, long total) {
        PageResult<T> result = new PageResult<>();
        result.items = items;
        Pagination p = new Pagination();
        p.setPage(page);
        p.setPageSize(pageSize);
        p.setTotal(total);
        p.setTotalPages(pageSize > 0 ? (int)Math.ceil((double)total/pageSize) : 0);
        result.pagination = p;
        return result;
    }
}
