package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 운영자-사이트 매핑 */
@Entity
@Getter
@Table(name = "users_site_grp")
@IdClass(UsersSiteGroupPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UsersSiteGroup {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_uuid")
    private Users user;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_uuid")
    private Site site;

    @Column(name = "crt_user_id", length = 50, nullable = false)
    private String userId;

    @Column(name = "crt_dtm")
    private LocalDateTime createDateTime;
}
