package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "dr_alarm")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlarmHistory {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long alarmId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private DrEvent event;

    @Column(name = "type", length = 20, nullable = false)
    private String alarmTypeCode;

    @Column(name = "channel", length = 20, nullable = false)
    private String channelCode;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sendDateTime;

    @Column(name = "target_count")
    private Integer targetCount;

    @Column(name = "success_count")
    private Integer successCount;

    @Column(name = "fail_count")
    private Integer failCount;

    @Column(name = "remark", length = 200)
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
