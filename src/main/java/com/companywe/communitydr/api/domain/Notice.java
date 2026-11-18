package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicInsert;

/** 공지사항 */
@Entity
@Getter
@Table(name = "notice")
@DynamicInsert
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notice extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notice_id")
    private Long noticeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_uuid", nullable = false)
    private Site site;

    @Column(name = "title", length = 100, nullable = false)
    private String title;

    @Column(name = "cntn", columnDefinition = "text")
    private String content;

    @Column(name = "del_flag", nullable = false)
    @ColumnDefault("false")
    private Boolean delFlag;
}
