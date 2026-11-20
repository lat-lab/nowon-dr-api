package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.dto.AdminHouseholdDto;
import com.companywe.communitydr.api.repository.query.AdminHouseholdQueryRepository;
import com.companywe.communitydr.api.util.ExcelUtil;
import com.companywe.xergy.commons.Pagination;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** 운영자의 참여자(거주자) 관리 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminHouseholdService {
    private final HouseholdRepository householdRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final OperatorSiteService operatorSiteService;
    private final AdminHouseholdQueryRepository adminHouseholdQueryRepository;

    /** 참여자 리스트 (REQ-14-01): 거주자 명단 전체. 가입한 세대는 크레딧과 참여 횟수를 함께 보여 준다 */
    public AdminHouseholdDto getHouseholds(String keyword, String joined, Pagination pagination) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        int totalCount = adminHouseholdQueryRepository.count(siteUuid, null, AdminHouseholdQueryRepository.ALL);
        int joinedCount = adminHouseholdQueryRepository.count(siteUuid, null, AdminHouseholdQueryRepository.JOINED);
        return AdminHouseholdDto.builder()
                .totalCount(totalCount)
                .joinedCount(joinedCount)
                .joinRate(totalCount == 0 ? 0.0 : Math.round(joinedCount * 1000.0 / totalCount) / 10.0)
                .result(adminHouseholdQueryRepository.findAll(siteUuid, keyword, joined, pagination.getOffset(), pagination.getLimit()))
                .total(adminHouseholdQueryRepository.count(siteUuid, keyword, joined))
                .build();
    }

    /** 검색 조건에 맞는 세대 전부를 엑셀 파일로 만든다 */
    public byte[] exportHouseholds(String keyword, String joined) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        List<List<Object>> rows = new ArrayList<>();
        for (AdminHouseholdDto.ItemDto item : adminHouseholdQueryRepository.findAll(siteUuid, keyword, joined, null, null)) {
            rows.add(Arrays.asList(
                    item.getHouseholdName(),
                    item.getDong() + "동 " + item.getHo() + "호",
                    item.getJoined() ? "가입" : "미가입",
                    item.getExpectedCredit(),
                    item.getTotalCredit(),
                    item.getParticipationCount()));
        }
        return ExcelUtil.write("참여자 관리",
                List.of("세대주 이름", "동·호수", "Community DR 가입 여부", "예상 적립 크레딧(원)", "누적 적립 크레딧(원)", "이벤트 참여 횟수"),
                rows);
    }

    /**
     * 비밀번호 초기화: 임시 비밀번호를 만들어 저장하고 운영자에게 한 번 보여 준다.
     * 저장은 다른 비밀번호와 같이 MD5 → BCrypt. 기존 로그인은 끊는다.
     */
    @Transactional
    public ResetPasswordResponseDto resetPassword(Long householdId) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        Household household = householdRepository.findByHouseholdIdAndDelFlagFalse(householdId)
                .filter(h -> h.getSite().getSiteUuid().equals(siteUuid))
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
