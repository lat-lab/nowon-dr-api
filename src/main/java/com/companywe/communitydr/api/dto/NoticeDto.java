package com.companywe.communitydr.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

/** 공지사항. 목록에서는 content 를 내보내지 않는다 */
@Getter
@Builder
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NoticeDto {
    private Long noticeId;
    private String title;
    private String content;
    private LocalDate createdDate;
    /** 최근 7일 안에 올라온 공지 */
    private Boolean isNew;
}
