package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** 사용자 (참여자 + 운영자) */
@Entity
@Getter
@Table(name = "users")
@DynamicInsert
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Users extends BaseEntity {

    @Id @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "user_uuid", columnDefinition = "VARCHAR(36)")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID userUuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "p_id")
    private Permission permission;

    @Column(name = "user_id", length = 50, unique = true, nullable = false)
    private String userId;

    @Column(name = "pwd", length = 100)
    private String pwd;

    @Column(name = "user_nm", length = 20, nullable = false)
    private String userName;

    @Column(name = "mbl_num", length = 15)
    private String mobileNumber;

    @Column(name = "email", length = 50)
    private String email;

    @Column(name = "login_typ_cd", length = 20, nullable = false)
    @ColumnDefault("'EMAIL'")
    private String loginTypeCode;

    @Column(name = "kakao_id", length = 30)
    private String kakaoId;

    @Column(name = "nick_nm", length = 30)
    private String nickName;

    @Column(name = "age_grp_cd", length = 20)
    private String ageGroupCode;

    @Column(name = "noti_use_fl", nullable = false)
    @ColumnDefault("true")
    private Boolean notiUseFlag;

    @Column(name = "last_login_dtm")
    private LocalDateTime lastLoginDateTime;

    @Column(name = "pwd_reset_dtm")
    private LocalDateTime pwdResetDateTime;

    @Column(name = "del_flag", nullable = false)
    @ColumnDefault("false")
    private Boolean delFlag;

    @Column(name = "del_dtm")
    private LocalDateTime delDateTime;

    @Builder
    public Users(Permission permission, String userId, String pwd, String userName, String mobileNumber,
                 String email, String loginTypeCode, String kakaoId, String nickName, String ageGroupCode) {
        this.permission = permission;
        this.userId = userId;
        this.pwd = pwd;
        this.userName = userName;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.loginTypeCode = loginTypeCode;
        this.kakaoId = kakaoId;
        this.nickName = nickName;
        this.ageGroupCode = ageGroupCode;
        this.notiUseFlag = true;
        this.delFlag = false;
        this.pwdResetDateTime = LocalDateTime.now();
    }

    public void updatePwd(String pwd) {
        this.pwd = pwd;
        this.pwdResetDateTime = LocalDateTime.now();
    }

    public void updateLastLoginDateTime() {
        this.lastLoginDateTime = LocalDateTime.now();
    }

    /** 탈퇴. 같은 아이디·카카오 계정으로 다시 가입할 수 있도록 아이디와 카카오 번호를 비운다. */
    public void withdraw() {
        this.delFlag = true;
        this.delDateTime = LocalDateTime.now();
        this.userId = "withdrawn:" + this.userUuid;
        this.kakaoId = null;
    }

    public void updateNotiUseFlag(Boolean notiUseFlag) {
        this.notiUseFlag = notiUseFlag;
    }
}
