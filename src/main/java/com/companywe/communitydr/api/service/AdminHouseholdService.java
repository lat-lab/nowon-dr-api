package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.AdminHouseholdDto;
import com.companywe.communitydr.api.dto.HouseholdRoleRequestDto;
import com.companywe.communitydr.api.dto.ResetPasswordResponseDto;
import com.companywe.communitydr.api.dto.SignupRejectRequestDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.repository.query.AdminHouseholdQueryRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import com.companywe.communitydr.api.util.ExcelUtil;
import com.companywe.communitydr.api.util.HashUtil;
import com.companywe.xergy.commons.Pagination;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** 운영자의 참여자(가입자) 관리: 계정 목록, 가입 승인·반려, 반려된 가입 삭제, 비밀번호 초기화 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminHouseholdService {
    /** dr_user.reject_reason 의 길이 */
    private static final int REJECT_REASON_MAX = 200;
    private static final DateTimeFormatter EXCEL_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UsersRepository usersRepository;
    private final SectionRepository sectionRepository;
    private final ResidentRepository residentRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final SignupService signupService;
    private final HouseholdHeadGuard householdHeadGuard;
    private final OperatorSiteService operatorSiteService;
    private final AdminHouseholdQueryRepository adminHouseholdQueryRepository;

    /** 참여자 리스트 (REQ-14-01): 건물에 가입한 주민 계정 전체(확인 중·반려 포함, 탈퇴는 제외) */
    public AdminHouseholdDto getHouseholds(String keyword, String status, Pagination pagination) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        int totalCount = (int) sectionRepository.countHouseholds(siteUuid);
        int joinedCount = adminHouseholdQueryRepository.countJoinedHouseholds(siteUuid);
        return AdminHouseholdDto.builder()
                .totalCount(totalCount)
                .joinedCount(joinedCount)
                .joinRate(totalCount == 0 ? 0.0 : Math.round(joinedCount * 1000.0 / totalCount) / 10.0)
                .pendingCount(adminHouseholdQueryRepository.count(siteUuid, null, AdminHouseholdQueryRepository.PENDING))
                .result(adminHouseholdQueryRepository.findAll(siteUuid, keyword, status, pagination.getOffset(), pagination.getLimit()))
                .total(adminHouseholdQueryRepository.count(siteUuid, keyword, status))
                .build();
    }

    public byte[] exportHouseholds(String keyword, String status) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        List<List<Object>> rows = new ArrayList<>();
        for (AdminHouseholdDto.ItemDto item : adminHouseholdQueryRepository.findAll(siteUuid, keyword, status, null, null)) {
            rows.add(Arrays.asList(
                    item.getDong(),
                    item.getHo(),
                    item.getUserName(),
                    nameOrCode(item.getHouseholdRoleName(), item.getHouseholdRoleCode()),
                    item.getBirthDate() == null ? null : item.getBirthDate().toString(),
                    item.getMobileNumber(),
                    item.getUserId(),
                    nameOrCode(item.getLoginTypeName(), item.getLoginTypeCode()),
                    nameOrCode(item.getJoinRouteName(), item.getJoinRouteCode()),
                    nameOrCode(item.getStatusName(), item.getStatusCode()),
                    format(item.getJoinDateTime()),
                    format(item.getApprovedDateTime()),
                    item.getRejectReason()));
        }
        return ExcelUtil.write("참여자 관리",
                List.of("동", "호", "이름", "구분", "생년월일", "전화번호", "아이디", "가입 방법", "가입 경로", "상태", "가입 일시", "승인 일시", "반려 사유"),
                rows);
    }

    /** 확인 중인 계정만 승인한다. 가입 크레딧은 이때 준다 */
    @Transactional
    public void approve(UUID userUuid) {
        Users user = findPendingMember(userUuid);
        user.approve(AuthenticationUtil.getUserUuid());
        signupService.grantSignupCredit(user);
    }

    /** 사유는 주민의 확인 중 화면에 보인다 */
    @Transactional
    public void reject(UUID userUuid, SignupRejectRequestDto request) {
        if (request == null || request.getRejectReason() == null || request.getRejectReason().isBlank()
                || request.getRejectReason().trim().length() > REJECT_REASON_MAX) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        Users user = findPendingMember(userUuid);
        user.reject(AuthenticationUtil.getUserUuid(), request.getRejectReason().trim());
    }

    /** 계정의 구분(세대주·세대원)을 바꾼다. 세대주는 세대당 1명이고, 명단에 연결된 줄이 있으면 그 줄도 같이 바꾼다 */
    @Transactional
    public void updateHouseholdRole(UUID userUuid, HouseholdRoleRequestDto request) {
        String role = request == null ? null : request.getHouseholdRoleCode();
        if (!(CommCd.HouseholdRole.HEAD.equals(role) || CommCd.HouseholdRole.MEMBER.equals(role))) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        Users user = findMember(userUuid);
        if (user.getSection() == null) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        List<Resident> linked = residentRepository.findAllByUser_UserUuid(userUuid).stream()
                .filter(resident -> resident.getDelDateTime() == null).toList();
        if (CommCd.HouseholdRole.HEAD.equals(role) && householdHeadGuard.hasOtherHead(user.getSection().getSectionUuid(),
                linked.isEmpty() ? null : linked.get(0).getResidentId(), userUuid)) {
            throw new UserException(ErrorCode.DUPLICATED_HOUSEHOLD_HEAD);
        }
        user.updateHouseholdRole(role);
        linked.forEach(resident -> resident.updateHousehold(role, resident.getReceiptMethodCode()));
    }

    /** 반려된 계정만 지운다. 탈퇴와 같은 방식이라 같은 이메일·카카오로 다시 가입 신청할 수 있다 */
    @Transactional
    public void deleteRejected(UUID userUuid) {
        Users user = findMember(userUuid);
        if (!CommCd.UserStat.REJECTED.equals(user.getStatusCode())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }

        residentRepository.findAllByUser_UserUuid(user.getUserUuid()).forEach(Resident::unlink);
        tokenService.revoke(user);
        user.withdraw();
    }

    /** 임시 비밀번호를 운영자에게 한 번 보여 준다. 저장은 MD5 → BCrypt, 기존 로그인은 끊는다 */
    @Transactional
    public ResetPasswordResponseDto resetPassword(UUID userUuid) {
        Users user = findMember(userUuid);
        // 카카오 가입자는 비밀번호가 없다. 초기화하면 없던 비밀번호가 생기므로 막는다
        if (CommCd.LoginTyp.KAKAO.equals(user.getLoginTypeCode())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }

        String tempPassword = HashUtil.randomPassword(10);
        user.updatePwd(passwordEncoder.encode(HashUtil.md5Hex(tempPassword)));
        tokenService.revoke(user);
        return ResetPasswordResponseDto.builder().tempPassword(tempPassword).build();
    }

    /** 다른 건물의 계정은 없는 것으로 답한다 */
    private Users findMember(UUID userUuid) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        return usersRepository.findByUserUuidAndDelDateTimeIsNull(userUuid)
                .filter(user -> user.isMember() && user.getSite() != null && siteUuid.equals(user.getSite().getSiteUuid()))
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_USER));
    }

    private Users findPendingMember(UUID userUuid) {
        Users user = findMember(userUuid);
        if (!CommCd.UserStat.PENDING.equals(user.getStatusCode())) {
            throw new UserException(ErrorCode.USER_NOT_PENDING);
        }
        return user;
    }

    private static String nameOrCode(String name, String code) {
        return name != null ? name : code;
    }

    private static String format(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.format(EXCEL_DATE_TIME);
    }
}
