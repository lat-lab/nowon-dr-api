package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

/** 공통코드 */
@Entity
@Getter
@Table(name = "comm_cd")
@IdClass(CommCodePK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonCode extends BaseTimeEntity {

    @Id
    @Column(name = "comm_cd", length = 20)
    private String commCd;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comm_typ_cd")
    private CommonTypCode commonTypCode;

    @Column(name = "comm_cd_nm", length = 50)
    private String commCdNm;

    @Column(name = "comm_cd_val", length = 50, nullable = false)
    private String commCdVal;

    @Column(name = "sort_index")
    private Integer sortIndex;
}
