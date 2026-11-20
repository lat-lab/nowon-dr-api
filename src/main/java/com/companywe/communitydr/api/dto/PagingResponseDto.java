package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 페이지 단위 목록 응답 (ems 와 같은 모양) */
@Getter
@AllArgsConstructor
public class PagingResponseDto<T> {
    private T result;
    private int total;
}
