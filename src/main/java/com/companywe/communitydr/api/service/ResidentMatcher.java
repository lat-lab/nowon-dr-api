package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 사전 등록 명단 대조: 고른 세대의 명단에 이름과 생년월일이 모두 같은 줄이 있는지 본다 */
@Component
@RequiredArgsConstructor
public class ResidentMatcher {
    private final ResidentRepository residentRepository;

    /** 맞는 줄이 없으면 비어 있다(관리사무소 확인 경로, 오류가 아니다). 맞는 줄에 이미 다른 계정이 연결돼 있으면 ALREADY_JOINED_RESIDENT */
    public Optional<Resident> match(UUID sectionUuid, String userName, LocalDate birthDate) {
        // 같은 줄로 두 사람이 동시에 가입하지 못하게 세대의 명단을 잠그고 읽는다
        List<Resident> matched = residentRepository.findAllBySectionForUpdate(sectionUuid).stream()
                .filter(resident -> isSamePerson(resident, userName, birthDate))
                .toList();
        if (matched.isEmpty()) return Optional.empty();

        return Optional.of(matched.stream()
                .filter(resident -> resident.getUser() == null)
                .findFirst()
                .orElseThrow(() -> new UserException(ErrorCode.ALREADY_JOINED_RESIDENT)));
    }

    /** 이름(공백 무시)과 생년월일이 모두 같아야 한다. 한쪽이라도 비어 있으면 같지 않다 */
    public boolean isSamePerson(Resident resident, String name, LocalDate birthDate) {
        String inputName = compact(name);
        boolean nameMatched = !inputName.isEmpty() && inputName.equals(compact(resident.getResidentName()));
        boolean birthMatched = birthDate != null && birthDate.equals(resident.getBirthDate());
        return nameMatched && birthMatched;
    }

    /** 01012345678 → 010-1234-5678 (dr_user.phone 은 15자) */
    public static String formatMobile(String mobileNumber) {
        String digits = MobileNumberCipher.normalize(mobileNumber);
        if (digits.length() == 11) return digits.substring(0, 3) + "-" + digits.substring(3, 7) + "-" + digits.substring(7);
        if (digits.length() == 10) return digits.substring(0, 3) + "-" + digits.substring(3, 6) + "-" + digits.substring(6);
        return digits.length() > 15 ? digits.substring(0, 15) : digits;
    }

    private static String compact(String value) {
        return value == null ? "" : value.replaceAll("\\s+", "");
    }
}
