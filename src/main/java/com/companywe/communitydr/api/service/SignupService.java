package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.domain.CreditHistory;
import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Terms;
import com.companywe.communitydr.api.domain.UserTermsAgreement;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.SignupOptionsResponseDto;
import com.companywe.communitydr.api.dto.SignupRequestDto;
import com.companywe.communitydr.api.dto.TermsResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.CommonCodeRepository;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.repository.PermissionRepository;
import com.companywe.communitydr.api.repository.SiteRepository;
import com.companywe.communitydr.api.repository.TermsRepository;
import com.companywe.communitydr.api.repository.UserTermsAgreementRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.HashUtil;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SignupService {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UsersRepository usersRepository;
    private final PermissionRepository permissionRepository;
    private final SiteRepository siteRepository;
    private final TermsRepository termsRepository;
    private final UserTermsAgreementRepository userTermsAgreementRepository;
    private final CommonCodeRepository commonCodeRepository;
    private final CreditHistoryRepository creditHistoryRepository;
    private final HouseholdMatcher householdMatcher;
    private final HouseholdRepository householdRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    /** 회원가입 크레딧 (원). 0 이면 적립하지 않는다. */
    @Value("${cdr.credit.signup:1000}")
    private int signupCredit;

    /** 가입 화면의 선택 목록: 아파트, 연령대, 약관 */
    public SignupOptionsResponseDto getOptions() {
        return SignupOptionsResponseDto.builder()
                .sites(siteRepository.findAllByDelFlagFalseOrderBySiteNameAsc().stream()
                        .map(site -> new SignupOptionsResponseDto.SiteDto(site.getSiteUuid().toString(), site.getSiteName()))
                        .toList())
                .ageGroups(commonCodeRepository.findAllByCommonTypCode_CommTypCdOrderBySortIndexAsc(CommCd.Typ.AGE_GRP).stream()
                        .map(code -> new SignupOptionsResponseDto.CodeDto(code.getCommCd(), code.getCommCdNm()))
                        .toList())
                .terms(termsRepository.findAllByOrderByTermsIdAsc().stream()
                        .map(terms -> new SignupOptionsResponseDto.TermsDto(terms.getTermsId(), terms.getTermsTypeCode(),
                                terms.getTitle(), terms.getRequiredFlag()))
                        .toList())
                .build();
    }

    public TermsResponseDto getTerms(Long termsId) {
        Terms terms = termsRepository.findById(termsId)
                .orElseThrow(() -> new CommonException(ErrorCode.NOT_FOUND_TERMS));
        return TermsResponseDto.builder()
                .termsId(terms.getTermsId())
                .termsTypeCode(terms.getTermsTypeCode())
                .title(terms.getTitle())
                .content(terms.getContent())
                .termsVersion(terms.getTermsVersion())
                .applyDate(terms.getApplyDate())
                .build();
    }

    /**
     * 일반 회원가입.
     * 명단과 이름·동·호수·전화번호가 모두 맞아야 하고, 한 세대에는 계정 하나만 만들 수 있다.
     */
    @Transactional
    public Users signup(SignupRequestDto request) {
        if (isBlank(request.getUserName()) || isBlank(request.getUserId()) || isBlank(request.getMobileNumber())
                || isBlank(request.getDong()) || isBlank(request.getHo())
                || !EMAIL.matcher(request.getUserId().trim()).matches()
                || request.getUserId().trim().length() > 50
                || !HashUtil.isMd5Hex(request.getPwd())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        String userId = request.getUserId().trim();

        return register(
                parseUuid(request.getSiteUuid()), request.getDong(), request.getHo(),
                request.getUserName().trim(), request.getMobileNumber(), request.getAgeGroupCode(),
                request.getAgreedTermsIds(), Set.of(CommCd.TermsTyp.SERVICE, CommCd.TermsTyp.PRIVACY),
                Users.builder()
                        .userId(userId)
                        .pwd(passwordEncoder.encode(request.getPwd().toLowerCase()))
                        .userName(request.getUserName().trim())
                        .email(userId)
                        .loginTypeCode(CommCd.LoginTyp.EMAIL));
    }

    /**
     * 일반 가입과 카카오 가입이 같이 쓰는 가입 처리.
     * 순서: 필수 약관 확인 → 명단 대조 → 아이디 중복 확인 → 계정 생성 → 세대 연결 → 약관 동의 기록 → 가입 크레딧(한 사람에 한 번)
     */
    @Transactional
    public Users register(UUID siteUuid, String dong, String ho, String userName, String mobileNumber,
                          String ageGroupCode, List<Long> agreedTermsIds, Set<String> requiredTermsTypes,
                          Users.UsersBuilder userBuilder) {
        List<Terms> allTerms = termsRepository.findAllByOrderByTermsIdAsc();
        Set<Long> agreed = agreedTermsIds == null ? Set.of() : Set.copyOf(agreedTermsIds);
        boolean requiredAgreed = allTerms.stream()
                .filter(terms -> requiredTermsTypes.contains(terms.getTermsTypeCode()) && Boolean.TRUE.equals(terms.getRequiredFlag()))
                .allMatch(terms -> agreed.contains(terms.getTermsId()));
        if (!requiredAgreed) {
            throw new UserException(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
        }

        Household household = householdMatcher.match(siteUuid, dong, ho, userName, mobileNumber);

        Users candidate = userBuilder
                .permission(permissionRepository.getReferenceById(PermissionCd.MEMBER.getId()))
                .mobileNumber(formatMobile(mobileNumber))
                .ageGroupCode(isBlank(ageGroupCode) ? null : ageGroupCode)
                .build();
        if (usersRepository.existsByUserId(candidate.getUserId())) {
            throw new UserException(ErrorCode.DUPLICATED_USER_ID);
        }

        // 탈퇴 후 다시 가입해도 가입 크레딧은 한 번만 준다
        boolean alreadyGotSignupCredit = creditHistoryRepository.existsByTypeAndPerson(
                CommCd.CrdtTyp.SIGNUP, candidate.getUserName(), candidate.getMobileNumber());

        // 같은 아이디나 같은 세대로 거의 동시에 가입하면 위의 확인을 둘 다 통과할 수 있다.
        // 저장할 때 한 번 더 걸러서 알맞은 오류로 돌려준다
        Users user;
        try {
            user = usersRepository.saveAndFlush(candidate);
        } catch (DataIntegrityViolationException e) {
            // 아이디 중복일 때만 그렇게 안내한다. 다른 제약 위반(길이 초과 등)은 그대로 올린다
            String cause = String.valueOf(e.getMostSpecificCause().getMessage());
            if (cause.contains("user_id")) throw new UserException(ErrorCode.DUPLICATED_USER_ID);
            throw e;
        }
        if (householdRepository.joinIfEmpty(household.getHouseholdId(), user, LocalDateTime.now(), user.getUserId()) != 1) {
            throw new UserException(ErrorCode.ALREADY_JOINED_HOUSEHOLD);
        }

        for (Terms terms : allTerms) {
            if (agreed.contains(terms.getTermsId())) {
                userTermsAgreementRepository.save(new UserTermsAgreement(user.getUserUuid(), terms.getTermsId(), true));
            }
        }

        if (signupCredit > 0 && !alreadyGotSignupCredit) {
            creditHistoryRepository.save(CreditHistory.builder()
                    .user(user)
                    .creditTypeCode(CommCd.CrdtTyp.SIGNUP)
                    .creditAmount(signupCredit)
                    .creditStatusCode(CommCd.CrdtStat.WAITING)
                    .creditDate(LocalDate.now())
                    .confirmDateTime(LocalDateTime.now())
                    .build());
        }
        return user;
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (Exception e) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
    }

    // 01012345678 → 010-1234-5678 (users.mbl_num 은 15자)
    private static String formatMobile(String mobileNumber) {
        String digits = MobileNumberCipher.normalize(mobileNumber);
        if (digits.length() == 11) return digits.substring(0, 3) + "-" + digits.substring(3, 7) + "-" + digits.substring(7);
        if (digits.length() == 10) return digits.substring(0, 3) + "-" + digits.substring(3, 6) + "-" + digits.substring(6);
        return digits.length() > 15 ? digits.substring(0, 15) : digits;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
