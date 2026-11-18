package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/** 사이트 DR 설정 */
@Entity
@Getter
@Table(name = "site_dr_cfg")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SiteDrConfig extends BaseTimeEntity {

    @Id
    @Column(name = "site_uuid", columnDefinition = "VARCHAR(36)")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID siteUuid;

    @Column(name = "bdgt_crdt")
    private Long budgetCredit;

    @Column(name = "fclt_cap_kw")
    private Double facilityCapacityKw;

    @Column(name = "base_pwr_kw")
    private Double basePowerKw;

    @Column(name = "cbl_typ_cd", length = 20)
    private String cblTypeCode;

    @Column(name = "spnsr_txt", length = 200)
    private String sponsorText;

    @Column(name = "inq_nm", length = 50)
    private String inquiryName;

    @Column(name = "inq_tel", length = 20)
    private String inquiryTel;

    @Column(name = "inq_email", length = 50)
    private String inquiryEmail;
}
