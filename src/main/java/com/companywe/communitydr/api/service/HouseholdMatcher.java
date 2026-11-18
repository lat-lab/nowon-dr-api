package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 가입 인증: 관리사무소 거주자 명단과 이름, 동·호수, 전화번호 세 가지가 모두 맞는지 대조한다.
 * 일반 가입과 카카오 가입이 같이 쓴다.
 */
@Component
@RequiredArgsConstructor
public class HouseholdMatcher {
    private final HouseholdRepository householdRepository;
    private final MobileNumberCipher mobileNumberCipher;

    /**
     * @return 명단과 일치하고 아직 가입하지 않은 세대
     * @throws UserException HOUSEHOLD_NOT_MATCHED (어느 항목이 틀렸는지는 알려 주지 않는다),
     *                       ALREADY_JOINED_HOUSEHOLD (한 세대에는 계정 하나만)
     */
    public Household match(UUID siteUuid, String dong, String ho, String userName, String mobileNumber) {
        Household household = householdRepository
                .findBySite_SiteUuidAndDongAndHoAndDelFlagFalse(siteUuid, trim(dong), trim(ho))
                .orElseThrow(() -> new UserException(ErrorCode.HOUSEHOLD_NOT_MATCHED));

        String inputName = trim(userName);
        String inputMobile = MobileNumberCipher.normalize(mobileNumber);
        String listMobile = MobileNumberCipher.normalize(mobileNumberCipher.decrypt(household.getMobileNumber()));

        boolean nameMatched = !inputName.isEmpty() && inputName.equals(trim(household.getHouseholdName()));
        boolean mobileMatched = !inputMobile.isEmpty() && inputMobile.equals(listMobile);
        if (!nameMatched || !mobileMatched) {
            throw new UserException(ErrorCode.HOUSEHOLD_NOT_MATCHED);
        }

        // 명단과 맞는 사람에게만 "이미 가입된 세대"라고 알려 준다
        if (household.getUser() != null) {
            throw new UserException(ErrorCode.ALREADY_JOINED_HOUSEHOLD);
        }
        return household;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
