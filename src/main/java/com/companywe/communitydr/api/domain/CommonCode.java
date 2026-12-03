package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 화면 선택값과 상태 코드. typeCode 가 코드 묶음이다 (예: EVENT_STATUS) */
@Entity
@Getter
@Table(name = "dr_code")
@IdClass(CommCodePK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonCode extends BaseTimeEntity {

    @Id
    @Column(name = "type", length = 20)
    private String typeCode;

    @Id
    @Column(name = "code", length = 20)
    private String commCd;

    @Column(name = "name", length = 50)
    private String commCdNm;

    @Column(name = "value", length = 50, nullable = false)
    private String commCdVal;

    @Column(name = "sort_index")
    private Integer sortIndex;
}
