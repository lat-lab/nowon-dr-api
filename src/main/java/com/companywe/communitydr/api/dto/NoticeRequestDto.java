package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 공지사항 추가·수정 */
@Getter
@NoArgsConstructor
public class NoticeRequestDto {
    private String title;
    private String content;
}
