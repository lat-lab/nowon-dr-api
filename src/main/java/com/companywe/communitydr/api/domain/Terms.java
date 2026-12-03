package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

@Entity
@Getter
@Table(name = "dr_terms")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Terms extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long termsId;

    @Column(name = "type", length = 20, nullable = false)
    private String termsTypeCode;

    @Column(name = "version", length = 10, nullable = false)
    private String termsVersion;

    @Column(name = "title", length = 100, nullable = false)
    private String title;

    @Column(name = "content", columnDefinition = "text")
    private String content;

    @Column(name = "required", nullable = false)
    @ColumnDefault("true")
    private Boolean requiredFlag;

    @Column(name = "apply_date")
    private LocalDate applyDate;
}
