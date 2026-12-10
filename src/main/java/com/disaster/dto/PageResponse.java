package com.disaster.dto;

import java.util.List;

/**
 * Standard paged response: the slice, its position and the total.
 * Used by every list endpoint that supports paging.
 */
public class PageResponse<T> {

    private final List<T> items;
    private final int page;
    private final int size;
    private final long totalItems;
    private final int totalPages;
    private final boolean hasNext;
    private final boolean hasPrevious;
    private final String sort;

    public PageResponse(List<T> items, int page, int size, long totalItems, String sort) {
        this.items = items;
        this.page = page;
        this.size = size;
        this.totalItems = totalItems;
        this.totalPages = size > 0 ? (int) Math.ceil((double) totalItems / size) : 0;
        this.hasNext = page + 1 < totalPages;
        this.hasPrevious = page > 0;
        this.sort = sort;
    }

    public List<T> getItems() { return items; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public long getTotalItems() { return totalItems; }
    public int getTotalPages() { return totalPages; }
    public boolean isHasNext() { return hasNext; }
    public boolean isHasPrevious() { return hasPrevious; }
    public String getSort() { return sort; }
}
