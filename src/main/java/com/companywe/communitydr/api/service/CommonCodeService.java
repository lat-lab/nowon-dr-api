package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.CommonCode;
import com.companywe.communitydr.api.repository.CommonCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommonCodeService {
    private final CommonCodeRepository commonCodeRepository;

    /** 코드 → 이름 (정렬 순서대로) */
    public Map<String, String> names(String typeCode) {
        Map<String, String> names = new LinkedHashMap<>();
        for (CommonCode code : codes(typeCode)) {
            names.put(code.getCommCd(), code.getCommCdNm());
        }
        return names;
    }

    /** typeCode 는 코드 묶음 이름(CommCd.Typ) */
    public List<CommonCode> codes(String typeCode) {
        return commonCodeRepository.findAllByTypeCodeOrderBySortIndexAsc(typeCode);
    }
}
