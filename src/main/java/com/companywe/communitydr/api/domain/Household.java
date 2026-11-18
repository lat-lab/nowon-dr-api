package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicInsert;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 거주자 명단 (세대). 가입 대조와 전체 세대 집계에 쓴다 */
@Entity
@Getter
@Table(name = "hshld")
@DynamicInsert
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Household extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "hshld_id")
    private Long householdId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_uuid", nullable = false)
    private Site site;

    @Column(name = "dong", length = 10, nullable = false)
    private String dong;

    @Column(name = "ho", length = 10, nullable = false)
    private String ho;

    @Column(name = "hshld_nm", length = 20, nullable = false)
    private String householdName;

    @Column(name = "mbl_num", length = 100)
    private String mobileNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_uuid")
    private Users user;

    @Column(name = "join_dtm")
    private LocalDateTime joinDateTime;

    @Column(name = "del_flag", nullable = false)
    @ColumnDefault("false")
    private Boolean delFlag;

    /** 가입: 세대에 계정을 연결한다. 한 세대에는 계정 하나만 연결된다. */
    public void join(Users user) {
        this.user = user;
        this.joinDateTime = LocalDateTime.now();
    }

    /** 탈퇴: 세대와 계정의 연결을 끊는다. 세대는 다시 가입할 수 있다. */
    public void leave() {
        this.user = null;
        this.joinDateTime = null;
    }

    public void updateMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }
}
