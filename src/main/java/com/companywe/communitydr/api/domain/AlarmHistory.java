package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 알람 발송 이력 */
@Entity
@Getter
@Table(name = "alarm_hst")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlarmHistory {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "alarm_id")
    private Long alarmId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evt_id")
    private DrEvent event;

    @Column(name = "alarm_typ_cd", length = 20, nullable = false)
    private String alarmTypeCode;

    @Column(name = "chnl_cd", length = 20, nullable = false)
    private String channelCode;

    @Column(name = "send_dtm", nullable = false)
    private LocalDateTime sendDateTime;

    @Column(name = "trgt_cnt")
    private Integer targetCount;

    @Column(name = "succ_cnt")
    private Integer successCount;

    @Column(name = "fail_cnt")
    private Integer failCount;

    @Column(name = "rmk", length = 200)
    private String remark;

    @Builder
    public AlarmHistory(DrEvent event, String alarmTypeCode, String channelCode, LocalDateTime sendDateTime,
                        Integer targetCount, Integer successCount, Integer failCount, String remark) {
        this.event = event;
        this.alarmTypeCode = alarmTypeCode;
        this.channelCode = channelCode;
        this.sendDateTime = sendDateTime;
        this.targetCount = targetCount;
        this.successCount = successCount;
        this.failCount = failCount;
        this.remark = remark;
    }
}
