package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.util.UUID;

@Entity
@Getter
@Table(name = "dr_alarm_target")
@IdClass(AlarmHistoryDetailPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlarmHistoryDetail {

    @Id
    @Column(name = "alarm_id")
    private Long alarmId;

    @Id
    @Column(name = "user_id")
    private UUID userUuid;

    @Column(name = "result", length = 20)
    private String sendResultCode;

    @Column(name = "resend_count", nullable = false)
    @ColumnDefault("0")
    private Integer resendCount;

    public AlarmHistoryDetail(Long alarmId, UUID userUuid, String sendResultCode) {
        this.alarmId = alarmId;
        this.userUuid = userUuid;
        this.sendResultCode = sendResultCode;
        this.resendCount = 0;
    }
}
