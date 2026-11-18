package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

/** 약관 */
@Entity
@Getter
@Table(name = "terms")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Terms extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "terms_id")
    private Long termsId;

    @Column(name = "terms_typ_cd", length = 20, nullable = false)
    private String termsTypeCode;

    @Column(name = "terms_ver", length = 10, nullable = false)
    private String termsVersion;

    @Column(name = "title", length = 100, nullable = false)
    private String title;

    @Column(name = "cntn", columnDefinition = "text")
    private String content;

    @Column(name = "req_fl", nullable = false)
    @ColumnDefault("true")
    private Boolean requiredFlag;

    @Column(name = "apply_dt")
    private LocalDate applyDate;
}
