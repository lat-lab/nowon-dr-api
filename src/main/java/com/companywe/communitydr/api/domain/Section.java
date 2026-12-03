package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.util.UUID;

/** 호(세대). 기존 section 테이블을 읽기만 한다. "세대"는 건물인 동 아래에 있고 이름이 "…호"인 줄이다 (공용 구역은 세대가 아니다) */
@Entity
@Getter
@Immutable
@Table(name = "section")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Section {

    public static final String DONG_SUFFIX = "동";
    public static final String HO_SUFFIX = "호";

    @Id
    @Column(name = "id")
    private UUID sectionUuid;

    @Column(name = "name", length = 100, nullable = false)
    private String sectionName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private SectionGroup group;

    public String getDong() {
        return strip(group.getGroupName(), DONG_SUFFIX);
    }

    public String getHo() {
        return strip(sectionName, HO_SUFFIX);
    }

    public Site getSite() {
        return group.getSite();
    }

    private static String strip(String value, String suffix) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.endsWith(suffix) ? trimmed.substring(0, trimmed.length() - suffix.length()) : trimmed;
    }
}
