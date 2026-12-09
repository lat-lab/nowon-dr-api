package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 크레딧 원장. 크레딧은 세대(section)에 쌓이고, user 는 계기가 된 사람(가입한 사람, 참여를 누른 사람)이다 */
@Entity
@Getter
@Table(name = "dr_credit")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CreditHistory extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long creditId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private Users user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private DrEvent event;

    @Column(name = "type", length = 20, nullable = false)
    private String creditTypeCode;

    @Column(name = "amount", nullable = false)
    private Integer creditAmount;

    /** SETTLING 정산 중 / WAITING 지급 대기 / PAID 지급 완료 */
    @Column(name = "status", length = 20, nullable = false)
    private String creditStatusCode;

    @Column(name = "credit_date", nullable = false)
    private LocalDate creditDate;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmDateTime;

    @Column(name = "paid_at")
    private LocalDateTime payDateTime;

    @Column(name = "paid_by", length = 50)
    private String payUserId;

    /** 연속 참여 크레딧을 받은 연속 참여 횟수 (3, 6, 9, 12 …). 한 번 받은 단계는 다시 주지 않는다 */
    @Column(name = "streak_count")
    private Integer streakCount;

    @Builder
    public CreditHistory(Section section, Users user, DrEvent event, String creditTypeCode, Integer creditAmount,
                         String creditStatusCode, LocalDate creditDate, LocalDateTime confirmDateTime,
                         LocalDateTime payDateTime, Integer streakCount) {
        this.section = section;
        this.user = user;
        this.event = event;
        this.creditTypeCode = creditTypeCode;
        this.creditAmount = creditAmount;
        this.creditStatusCode = creditStatusCode;
        this.creditDate = creditDate;
        this.confirmDateTime = confirmDateTime;
        this.payDateTime = payDateTime;
        this.streakCount = streakCount;
    }
}
