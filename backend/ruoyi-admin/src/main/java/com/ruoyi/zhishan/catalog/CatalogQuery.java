package com.ruoyi.zhishan.catalog;

import java.time.LocalDateTime;

/** 咨询师列表 / 搜索查询条件（CatalogMapper 动态 SQL 使用；提供 getter 以兼容 MyBatis 属性访问）。 */
public class CatalogQuery {
    public String category;
    public String city;
    public String mode;
    public String quickTag;
    public String sort = "RECOMMEND";
    public String keyword;
    public LocalDateTime now;
    public LocalDateTime nowPlus2h;
    public LocalDateTime todayEnd;
    public int limit = 10;
    public int offset = 0;

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getQuickTag() { return quickTag; }
    public void setQuickTag(String quickTag) { this.quickTag = quickTag; }
    public String getSort() { return sort; }
    public void setSort(String sort) { this.sort = sort; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getNow() { return now; }
    public void setNow(LocalDateTime now) { this.now = now; }
    public LocalDateTime getNowPlus2h() { return nowPlus2h; }
    public void setNowPlus2h(LocalDateTime nowPlus2h) { this.nowPlus2h = nowPlus2h; }
    public LocalDateTime getTodayEnd() { return todayEnd; }
    public void setTodayEnd(LocalDateTime todayEnd) { this.todayEnd = todayEnd; }
    public int getLimit() { return limit; }
    public void setLimit(int limit) { this.limit = limit; }
    public int getOffset() { return offset; }
    public void setOffset(int offset) { this.offset = offset; }
}