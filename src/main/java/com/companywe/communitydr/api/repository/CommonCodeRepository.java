package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.CommCodePK;
import com.companywe.communitydr.api.domain.CommonCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommonCodeRepository extends JpaRepository<CommonCode, CommCodePK> {
    List<CommonCode> findAllByCommonTypCode_CommTypCdOrderBySortIndexAsc(String commTypCd);
}
