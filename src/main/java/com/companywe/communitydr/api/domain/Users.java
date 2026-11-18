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
}
