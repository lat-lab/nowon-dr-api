package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Table(name = "dr_user_terms")
@IdClass(UserTermsAgreementPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTermsAgreement {

    @Id
    @Column(name = "user_id")
    private UUID userUuid;

    @Id
    @Column(name = "terms_id")
    private Long termsId;

    @Column(name = "agreed", nullable = false)
    private Boolean agreeFlag;

    @Column(name = "agreed_at")
    private LocalDateTime agreeDateTime;

    public UserTermsAgreement(UUID userUuid, Long termsId, Boolean agreeFlag) {
        this.userUuid = userUuid;
        this.termsId = termsId;
        this.agreeFlag = agreeFlag;
        this.agreeDateTime = LocalDateTime.now();
    }
}
