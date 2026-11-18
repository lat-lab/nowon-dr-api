package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** 장치 */
@Entity
@Getter
@Table(name = "dvc")
@DynamicInsert
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Device {

    @Id @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "dvc_uuid", columnDefinition = "VARCHAR(36)")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID deviceUuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_uuid", nullable = false)
    private Site site;

    @Column(name = "dvc_id", length = 20, unique = true, nullable = false)
    private String deviceId;

    @Column(name = "dvc_nm", length = 50)
    private String deviceName;

    @Column(name = "dvc_typ_cd", length = 20, nullable = false)
    private String deviceTypeCode;

    @Column(name = "capacity")
    private Float capacity;

    @Column(name = "del_flag", nullable = false)
    @ColumnDefault("false")
    private Boolean delFlag;

    @Column(name = "crt_dtm", nullable = false)
    private LocalDateTime createDateTime;

    @Column(name = "upt_dtm")
    private LocalDateTime updateDateTime;
}
