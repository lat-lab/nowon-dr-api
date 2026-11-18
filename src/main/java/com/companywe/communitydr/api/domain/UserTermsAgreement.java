package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** 약관 동의 이력 */
@Entity
@Getter
@Table(name = "user_terms_agr")
@IdClass(UserTermsAgreementPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTermsAgreement {

    @Id
    @Column(name = "user_uuid", columnDefinition = "VARCHAR(36)")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID userUuid;

    @Id
    @Column(name = "terms_id")
    private Long termsId;

    @Column(name = "agr_fl", nullable = false)
    private Boolean agreeFlag;

    @Column(name = "agr_dtm")
    private LocalDateTime agreeDateTime;

    public UserTermsAgreement(UUID userUuid, Long termsId, Boolean agreeFlag) {
        this.userUuid = userUuid;
        this.termsId = termsId;
        this.agreeFlag = agreeFlag;
        this.agreeDateTime = LocalDateTime.now();
    }
}
