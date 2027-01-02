package com.ruoyi.zhishan.listen;

import java.util.List;

/** 倾诉师列表筛选/排序/分页查询参数（TK-032；DCF-010）。 */
public class ListeningQuery {
    private String sort;
    private String gender;
    private String ageRange;
    private List<String> specialties;
    private int offset;
    private int limit;

    public String getSort() { return sort; }
    public void setSort(String sort) { this.sort = sort; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getAgeRange() { return ageRange; }
    public void setAgeRange(String ageRange) { this.ageRange = ageRange; }
    public List<String> getSpecialties() { return specialties; }
    public void setSpecialties(List<String> specialties) { this.specialties = specialties; }
    public int getOffset() { return offset; }
    public void setOffset(int offset) { this.offset = offset; }
    public int getLimit() { return limit; }
    public void setLimit(int limit) { this.limit = limit; }
}