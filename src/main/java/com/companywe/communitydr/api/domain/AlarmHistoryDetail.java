package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/** 알람 수신자별 결과 */
@Entity
@Getter
@Table(name = "alarm_hst_dtl")
@IdClass(AlarmHistoryDetailPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlarmHistoryDetail {

    @Id
    @Column(name = "alarm_id")
    private Long alarmId;

    @Id
    @Column(name = "user_uuid", columnDefinition = "VARCHAR(36)")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID userUuid;

    @Column(name = "send_rslt_cd", length = 20)
    private String sendResultCode;

    @Column(name = "resend_cnt", nullable = false)
    @ColumnDefault("0")
    private Integer resendCount;

    public AlarmHistoryDetail(Long alarmId, UUID userUuid, String sendResultCode) {
        this.alarmId = alarmId;
        this.userUuid = userUuid;
        this.sendResultCode = sendResultCode;
        this.resendCount = 0;
    }
}
