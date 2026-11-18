package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.ResetPasswordResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.util.HashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 운영자의 참여자(거주자) 관리 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminHouseholdService {
    private final HouseholdRepository householdRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    /**
     * 비밀번호 초기화: 임시 비밀번호를 만들어 저장하고 운영자에게 한 번 보여 준다.
     * 저장은 다른 비밀번호와 같이 MD5 → BCrypt. 기존 로그인은 끊는다.
     */
    @Transactional
    public ResetPasswordResponseDto resetPassword(Long householdId) {
        Household household = householdRepository.findByHouseholdIdAndDelFlagFalse(householdId)
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_HOUSEHOLD));
        Users user = household.getUser();
        if (user == null || Boolean.TRUE.equals(user.getDelFlag())) {
            throw new UserException(ErrorCode.NOT_FOUND_USER);
        }

        String tempPassword = HashUtil.randomPassword(10);
        user.updatePwd(passwordEncoder.encode(HashUtil.md5Hex(tempPassword)));
        tokenService.revoke(user);
        return ResetPasswordResponseDto.builder().tempPassword(tempPassword).build();
    }
}
