package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

/** 공통코드 유형 */
@Entity
@Getter
@Table(name = "comm_typ_cd")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonTypCode extends BaseTimeEntity {

    @Id
    @Column(name = "comm_typ_cd", length = 20)
    private String commTypCd;

    @Column(name = "comm_typ_cd_nm", length = 20, nullable = false)
    private String commTypCdNm;

    @Column(name = "comm_typ_cd_desc", length = 100)
    private String commTypCdDesc;
}
