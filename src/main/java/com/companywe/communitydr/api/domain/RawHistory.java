package com.companywe.communitydr.api.domain;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 로우데이터 (계측 API 수신 원본). 월 파티션 */
@Entity
@Getter
@Table(name = "raw_hst")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RawHistory {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "raw_hst_id")
    private Long rawHistoryId;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "dvc_id", length = 20)
    private String deviceId;

    @Column(name = "site_uuid", length = 36)
    private String siteUuid;

    @Column(name = "dvc_typ_cd", length = 20)
    private String deviceTypeCode;

    @Type(JsonType.class)
    @Column(name = "data", columnDefinition = "json")
    private Map<String, Object> data = new HashMap<>();

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Builder
    public RawHistory(LocalDateTime timestamp, String deviceId, String siteUuid, String deviceTypeCode,
                      Map<String, Object> data) {
        this.timestamp = timestamp;
        this.deviceId = deviceId;
        this.siteUuid = siteUuid;
        this.deviceTypeCode = deviceTypeCode;
        this.data = data;
        this.createdAt = LocalDateTime.now();
    }
}
