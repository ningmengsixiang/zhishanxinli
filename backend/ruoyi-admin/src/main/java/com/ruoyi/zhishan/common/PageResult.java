package com.ruoyi.zhishan.common;

import java.util.List;

public record PageResult<T>(List<T> items, long total, int page, int pageSize) {
    public PageResult { if (page<1 || pageSize<1 || pageSize>100) throw new IllegalArgumentException("invalid pagination"); items=List.copyOf(items); }
    public static <T> PageResult<T> of(List<T> all, int page, int pageSize) {
        if (page<1 || pageSize<1 || pageSize>100) throw new IllegalArgumentException("invalid pagination");
        long from=(long)(page-1)*pageSize; int start=from>=all.size()?all.size():(int)from; int end=Math.min(start+pageSize, all.size());
        return new PageResult<>(all.subList(start,end), all.size(), page, pageSize);
    }
    public boolean hasNext() { return (long)page*pageSize < total; }
}
