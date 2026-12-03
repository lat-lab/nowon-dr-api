package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** 계정이 지워져도 남도록 그때의 아이디·이름·권한을 함께 적는다 */
@Entity
@Getter
@Table(name = "dr_access_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccessLog {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long logId;

    @Column(name = "user_id")
    private UUID userUuid;

    @Column(name = "login_id", length = 50)
    private String userId;

    @Column(name = "user_name", length = 20)
    private String userName;

    @Column(name = "role", length = 20)
    private String role;

    @Column(name = "action", length = 20)
    private String acesActCd;

    @Column(name = "url", length = 300)
    private String url;

    @Column(name = "method", length = 10)
    private String urlMethod;

    @Column(name = "ip", length = 45)
    private String ip;

    @Column(name = "browser", length = 20)
    private String browser;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime logCrtDateTime;

    @Builder
    public UserAccessLog(String url, String urlMethod, String acesActCd, String ip,
                         String browser, UUID userUuid, String userId, String userName, String role) {
        this.url = url;
        this.urlMethod = urlMethod;
        this.acesActCd = acesActCd;
        this.ip = ip;
        this.browser = browser;
        this.userUuid = userUuid;
        this.userId = userId;
        this.userName = userName;
        this.role = role;
        this.logCrtDateTime = LocalDateTime.now();
    }
}
