package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.dto.HouseholdOptionsResponseDto;
import com.companywe.communitydr.api.repository.HouseholdRepository;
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
    private final HouseholdRepository householdRepository;
    private final MobileNumberCipher mobileNumberCipher;

    /** 가입 화면의 동·호수 선택 목록. 이름과 전화번호는 내보내지 않는다. */
    public HouseholdOptionsResponseDto getDongHoOptions(UUID siteUuid) {
        List<Household> households = new ArrayList<>(householdRepository.findAllBySite_SiteUuidAndDelFlagFalse(siteUuid));
        households.sort(Comparator.comparing((Household h) -> numberFirst(h.getDong()))
                .thenComparing(h -> numberFirst(h.getHo())));

        Map<String, List<String>> byDong = new LinkedHashMap<>();
        for (Household household : households) {
            byDong.computeIfAbsent(household.getDong(), key -> new ArrayList<>()).add(household.getHo());
        }

        List<HouseholdOptionsResponseDto.DongDto> dongs = new ArrayList<>();
        byDong.forEach((dong, hos) -> dongs.add(new HouseholdOptionsResponseDto.DongDto(dong, hos)));
        return HouseholdOptionsResponseDto.builder().dongs(dongs).build();
    }

    /**
     * 명단에 평문으로 들어 있는 전화번호를 암호화한다. 서버가 기동할 때 실행한다.
     * (명단은 SQL 로 넣기 때문에 처음에는 평문이다)
     */
    @Transactional
    public int encryptPlainMobileNumbers() {
        int count = 0;
        for (Household household : householdRepository.findAll()) {
            String mobileNumber = household.getMobileNumber();
            if (mobileNumber != null && !mobileNumber.isBlank() && !mobileNumberCipher.isEncrypted(mobileNumber)) {
                household.updateMobileNumber(mobileNumberCipher.encrypt(mobileNumber));
                count++;
            }
        }
        if (count > 0) log.info("[household] 명단 전화번호 {}건을 암호화했습니다.", count);
        return count;
    }

    // "101" 과 "1001" 을 숫자 크기대로 정렬하기 위한 키
    private static String numberFirst(String value) {
        return value != null && value.matches("\\d+") ? String.format("%010d", Long.parseLong(value)) : String.valueOf(value);
    }
}
