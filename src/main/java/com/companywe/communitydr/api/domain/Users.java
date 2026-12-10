package com.companywe.communitydr.api.domain;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.constant.PermissionCd;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** DR 계정 (주민 + 운영자). 기존 서비스의 "user" 와 별개인 dr_user 테이블. 한 세대에 계정이 여러 개일 수 있다 */
@Entity
@Getter
@Table(name = "dr_user")
@DynamicInsert
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Users extends BaseEntity {

    @Id @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id")
    private UUID userUuid;

    /** PermissionCd 의 이름 */
    @Column(name = "role", length = 20, nullable = false)
    private String role;

    @Column(name = "login_id", length = 50, unique = true, nullable = false)
    private String userId;

    @Column(name = "password", length = 100)
    private String pwd;

    @Column(name = "name", length = 20, nullable = false)
    private String userName;

    @Column(name = "phone", length = 15)
    private String mobileNumber;

    @Column(name = "email", length = 50)
    private String email;

    @Column(name = "login_type", length = 20, nullable = false)
    @ColumnDefault("'EMAIL'")
    private String loginTypeCode;

    @Column(name = "kakao_id", length = 30)
    private String kakaoId;

    @Column(name = "nickname", length = 30)
    private String nickName;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    /** 주민은 사는 건물, 건물 운영자는 맡은 건물. 통합 운영자는 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id")
    private Site site;

    /** 운영자는 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id")
    private Section section;

    /** PENDING 확인 중 / APPROVED 승인 / REJECTED 반려 / WITHDRAWN 탈퇴 */
    @Column(name = "status", length = 20, nullable = false)
    private String statusCode;

    @Column(name = "join_route", length = 20)
    private String joinRouteCode;

    /** HEAD 세대주 / MEMBER 세대원. 운영자와 구분을 받기 전에 가입한 계정은 null */
    @Column(name = "household_role", length = 10)
    private String householdRoleCode;

    /** 승인 또는 반려한 운영자 */
    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedDateTime;

    @Column(name = "reject_reason", length = 200)
    private String rejectReason;

    @Column(name = "notify_enabled", nullable = false)
    @ColumnDefault("true")
    private Boolean notiUseFlag;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginDateTime;

    @Column(name = "password_reset_at")
    private LocalDateTime pwdResetDateTime;

    @Column(name = "deleted_at")
    private LocalDateTime delDateTime;

    @Builder
    public Users(String role, String userId, String pwd, String userName, String mobileNumber,
                 String email, String loginTypeCode, String kakaoId, String nickName, LocalDate birthDate,
                 Site site, Section section, String statusCode, String joinRouteCode, String householdRoleCode) {
        this.role = role;
        this.userId = userId;
        this.pwd = pwd;
        this.userName = userName;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.loginTypeCode = loginTypeCode;
        this.kakaoId = kakaoId;
        this.nickName = nickName;
        this.birthDate = birthDate;
        this.site = site;
        this.section = section;
        this.statusCode = statusCode;
        this.joinRouteCode = joinRouteCode;
        this.householdRoleCode = householdRoleCode;
        this.notiUseFlag = true;
        this.pwdResetDateTime = LocalDateTime.now();
        if (CommCd.UserStat.APPROVED.equals(statusCode)) {
            this.approvedDateTime = LocalDateTime.now();
        }
    }

    public PermissionCd getPermissionCd() {
        return PermissionCd.ofName(role);
    }

    public boolean isMember() {
        return PermissionCd.MEMBER.name().equals(role);
    }

    public boolean isApproved() {
        return CommCd.UserStat.APPROVED.equals(statusCode);
    }

    public boolean isDeleted() {
        return delDateTime != null;
    }

    public void updatePwd(String pwd) {
        this.pwd = pwd;
        this.pwdResetDateTime = LocalDateTime.now();
    }

    public void updateLastLoginDateTime() {
        this.lastLoginDateTime = LocalDateTime.now();
    }

    public void approve(UUID operatorUuid) {
        this.statusCode = CommCd.UserStat.APPROVED;
        this.approvedBy = operatorUuid;
        this.approvedDateTime = LocalDateTime.now();
        this.rejectReason = null;
    }

    public void reject(UUID operatorUuid, String rejectReason) {
        this.statusCode = CommCd.UserStat.REJECTED;
        this.approvedBy = operatorUuid;
        this.approvedDateTime = LocalDateTime.now();
        this.rejectReason = rejectReason;
    }

    /** 같은 아이디·카카오 계정으로 다시 가입할 수 있게 아이디를 바꾸고 카카오 번호를 지운다. 세대 연결은 기록으로 남긴다 */
    public void withdraw() {
        this.statusCode = CommCd.UserStat.WITHDRAWN;
        this.delDateTime = LocalDateTime.now();
        this.userId = "withdrawn:" + this.userUuid;
        this.kakaoId = null;
    }

    public void updateHouseholdRole(String householdRoleCode) {
        this.householdRoleCode = householdRoleCode;
    }

    public void updateNotiUseFlag(Boolean notiUseFlag) {
        this.notiUseFlag = notiUseFlag;
    }
}
