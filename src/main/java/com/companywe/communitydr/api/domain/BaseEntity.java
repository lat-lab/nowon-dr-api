package com.companywe.communitydr.api.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@EntityListeners(AuditingEntityListener.class)
@MappedSuperclass
public abstract class BaseEntity {

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private String crtUserId;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime crtDateTime;

    @LastModifiedBy
    @Column(name = "updated_by")
    private String uptUserId;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime uptDateTime;
}
