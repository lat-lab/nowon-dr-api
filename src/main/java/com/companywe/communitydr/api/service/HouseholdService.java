package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.dto.HouseholdOptionsResponseDto;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HouseholdService {
    private final SectionRepository sectionRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final ResidentRepository residentRepository;
    private final MobileNumberCipher mobileNumberCipher;

    /** 가입 화면의 동·호 목록. 명단이 아니라 건물의 모든 세대에서 만든다(명단에 없는 사람도 가입 신청을 할 수 있다) */
    public HouseholdOptionsResponseDto getDongHoOptions(UUID siteUuid) {
        // 절전 캠페인을 하지 않는 건물의 동·호는 내보내지 않는다
        if (!siteDrConfigRepository.existsById(siteUuid)) {
            return HouseholdOptionsResponseDto.builder().dongs(List.of()).build();
        }

        List<Section> sections = new ArrayList<>(sectionRepository.findHouseholds(siteUuid));
        sections.sort(Comparator.comparing((Section s) -> numberFirst(s.getDong()))
                .thenComparing(s -> numberFirst(s.getHo())));

        Map<String, List<String>> byDong = new LinkedHashMap<>();
        for (Section section : sections) {
            byDong.computeIfAbsent(section.getDong(), key -> new ArrayList<>()).add(section.getHo());
        }

        List<HouseholdOptionsResponseDto.DongDto> dongs = new ArrayList<>();
        byDong.forEach((dong, hos) -> dongs.add(new HouseholdOptionsResponseDto.DongDto(dong, hos)));
        return HouseholdOptionsResponseDto.builder().dongs(dongs).build();
    }

    /** 서버가 기동할 때 실행한다 (명단을 SQL 로 넣으면 전화번호가 평문이다) */
    @Transactional
    public int encryptPlainMobileNumbers() {
        int count = 0;
        for (Resident resident : residentRepository.findAll()) {
            String mobileNumber = resident.getMobileNumber();
            if (mobileNumber != null && !mobileNumber.isBlank() && !mobileNumberCipher.isEncrypted(mobileNumber)) {
                resident.updateMobileNumber(mobileNumberCipher.encrypt(mobileNumber));
                count++;
            }
        }
        if (count > 0) log.info("[resident] 명단 전화번호 {}건을 암호화했습니다.", count);
        return count;
    }

    // "101" 과 "1001" 을 숫자 크기대로 정렬하기 위한 키
    private static String numberFirst(String value) {
        return value != null && value.matches("\\d+") ? String.format("%010d", Long.parseLong(value)) : String.valueOf(value);
    }
}
