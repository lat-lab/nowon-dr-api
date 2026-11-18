package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 접속 기록 */
@Entity
@Getter
@Table(name = "user_aces_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccessLog {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    @Column(name = "url", length = 300)
    private String url;

    @Column(name = "url_mthd", length = 10)
    private String urlMethod;

    @Column(name = "aces_act_cd", length = 20)
    private String acesActCd;

    @Column(name = "ip", length = 45)
    private String ip;

    @Column(name = "brws", length = 20)
    private String browser;

    @Column(name = "user_id", length = 50)
    private String userId;

    @Column(name = "user_nm", length = 20)
    private String userName;

    @Column(name = "p_id")
    private Long pId;

    @Column(name = "p_nm", length = 20)
    private String pName;

    @Column(name = "log_crt_dtm", updatable = false)
    private LocalDateTime logCrtDateTime;

    @Builder
    public UserAccessLog(String url, String urlMethod, String acesActCd, String ip,
                         String browser, String userId, String userName, Long pId, String pName) {
        this.url = url;
        this.urlMethod = urlMethod;
        this.acesActCd = acesActCd;
        this.ip = ip;
        this.browser = browser;
        this.userId = userId;
        this.userName = userName;
        this.pId = pId;
        this.pName = pName;
        this.logCrtDateTime = LocalDateTime.now();
    }
}
