package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/** 사이트(수용가) */
@Entity
@Getter
@Table(name = "site")
@DynamicInsert
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Site extends BaseEntity {

    @Id @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "site_uuid", columnDefinition = "VARCHAR(36)")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID siteUuid;

    @Column(name = "site_id", length = 12)
    private String siteId;

    @Column(name = "site_nm", length = 50, nullable = false)
    private String siteName;

    @Column(name = "zip_addr", length = 200, nullable = false)
    private String zipAddr;

    @Column(name = "str_addr", length = 200)
    private String strAddr;

    @Column(name = "dtl_addr", length = 100)
    private String dtlAddr;

    @Column(name = "tel_num", length = 15)
    private String telNum;

    @Column(name = "del_flag", nullable = false)
    @ColumnDefault("false")
    private Boolean delFlag;
}
