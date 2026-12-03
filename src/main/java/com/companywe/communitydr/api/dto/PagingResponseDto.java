package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** ems 와 같은 모양 */
@Getter
@AllArgsConstructor
public class PagingResponseDto<T> {
    private T result;
    private int total;
}
