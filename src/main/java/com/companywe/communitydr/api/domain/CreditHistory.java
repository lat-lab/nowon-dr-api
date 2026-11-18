package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 크레딧 원장 */
@Entity
@Getter
@Table(name = "crdt_hst")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CreditHistory extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "crdt_id")
    private Long creditId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_uuid", nullable = false)
    private Users user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evt_id")
    private DrEvent event;

    @Column(name = "crdt_typ_cd", length = 20, nullable = false)
    private String creditTypeCode;

    @Column(name = "crdt_amt", nullable = false)
    private Integer creditAmount;

    @Column(name = "crdt_stat_cd", length = 20, nullable = false)
    private String creditStatusCode;

    @Column(name = "crdt_dt", nullable = false)
    private LocalDate creditDate;

    @Column(name = "cfm_dtm")
    private LocalDateTime confirmDateTime;

    @Column(name = "pay_dtm")
    private LocalDateTime payDateTime;

    @Column(name = "pay_user_id", length = 50)
    private String payUserId;

    @Builder
    public CreditHistory(Users user, DrEvent event, String creditTypeCode, Integer creditAmount,
                         String creditStatusCode, LocalDate creditDate, LocalDateTime confirmDateTime) {
        this.user = user;
        this.event = event;
        this.creditTypeCode = creditTypeCode;
        this.creditAmount = creditAmount;
        this.creditStatusCode = creditStatusCode;
        this.creditDate = creditDate;
        this.confirmDateTime = confirmDateTime;
    }
}
