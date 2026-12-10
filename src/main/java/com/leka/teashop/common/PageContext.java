package com.leka.teashop.common;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@AllArgsConstructor
public class PageContext {

    private Integer pageNo;
    private Integer pageSize;
    private String sortField;
    private String sortDirection;

    public PageContext(Integer pageNo, Integer pageSize) {
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }
}
