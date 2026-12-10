package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.domain.Terms;
import com.companywe.communitydr.api.domain.UserTermsAgreement;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.SignupOptionsResponseDto;
import com.companywe.communitydr.api.dto.SignupRequestDto;
import com.companywe.communitydr.api.dto.SignupResponseDto;
import com.companywe.communitydr.api.dto.TermsResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.SiteRepository;
import com.companywe.communitydr.api.repository.TermsRepository;
import com.companywe.communitydr.api.repository.UserTermsAgreementRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.BirthDate;
import com.companywe.communitydr.api.util.HashUtil;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SignupService {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    /** dr_user.name 의 길이 */
    private static final int NAME_MAX = 20;
    /** dr_user.login_id · email 칸의 길이 */
    static final int USER_ID_MAX = 50;

    private final UsersRepository usersRepository;
    private final SiteRepository siteRepository;
    private final SectionRepository sectionRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final TermsRepository termsRepository;
    private final UserTermsAgreementRepository userTermsAgreementRepository;
    private final CreditHistoryRepository creditHistoryRepository;
    private final ResidentMatcher residentMatcher;
    private final HouseholdHeadGuard householdHeadGuard;
    private final BCryptPasswordEncoder passwordEncoder;

    public SignupOptionsResponseDto getOptions() {
        return SignupOptionsResponseDto.builder()
                .sites(siteRepository.findAllDrSites().stream()
                        .map(site -> new SignupOptionsResponseDto.SiteDto(site.getSiteUuid().toString(), site.getSiteName()))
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

    /** 이메일 회원가입. 토큰은 주지 않는다. 가입한 아이디로 로그인한다(확인 중이어도 로그인은 된다) */
    @Transactional
    public SignupResponseDto signup(SignupRequestDto request) {
        if (isBlank(request.getUserName()) || isBlank(request.getUserId()) || isBlank(request.getMobileNumber())
                || isBlank(request.getDong()) || isBlank(request.getHo())
                || !EMAIL.matcher(request.getUserId().trim()).matches()
                || request.getUserId().trim().length() > USER_ID_MAX
                || !HashUtil.isMd5Hex(request.getPwd())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        String userId = request.getUserId().trim();

        Users user = register(
                parseUuid(request.getSiteUuid()), request.getDong(), request.getHo(),
                request.getUserName().trim(), request.getMobileNumber(), request.getBirthDate(),
                request.getHouseholdRoleCode(), request.getAgreedTermsIds(), Set.of(CommCd.TermsTyp.SERVICE, CommCd.TermsTyp.PRIVACY),
                Users.builder()
                        .userId(userId)
                        .pwd(passwordEncoder.encode(request.getPwd().toLowerCase()))
                        .userName(request.getUserName().trim())
                        .email(userId)
                        .loginTypeCode(CommCd.LoginTyp.EMAIL));
        return SignupResponseDto.builder()
                .statusCode(user.getStatusCode())
                .joinRouteCode(user.getJoinRouteCode())
                .build();
    }

    /**
     * 이메일 가입과 카카오 가입이 같이 쓰는 가입 처리. 명단에 이름·생년월일·세대가 모두 맞는 줄이 있으면 승인(사전 등록)하고 가입 크레딧을 준다.
     * 없으면 확인 중(관리사무소 승인)으로 가입되고, 가입 크레딧은 운영자가 승인할 때 준다.
     * 구분(세대주·세대원)은 명단에 적혀 있으면 명단의 값을 쓰고, 세대주는 세대당 1명이라 이미 있으면 가입되지 않는다.
     */
    @Transactional
    public Users register(UUID siteUuid, String dong, String ho, String userName, String mobileNumber,
                          String birthDate, String householdRoleCode, List<Long> agreedTermsIds, Set<String> requiredTermsTypes,
                          Users.UsersBuilder userBuilder) {
        // 명단과 맞지 않아도 계정이 만들어지므로, 관리사무소가 확인할 이름과 전화번호는 꼭 있어야 한다
        String name = userName == null ? "" : userName.trim();
        if (name.isEmpty() || name.length() > NAME_MAX || MobileNumberCipher.normalize(mobileNumber).isEmpty()
                || isBlank(dong) || isBlank(ho)
                || !(CommCd.HouseholdRole.HEAD.equals(householdRoleCode) || CommCd.HouseholdRole.MEMBER.equals(householdRoleCode))) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        // 만 14세 이상만 가입할 수 있다 (화면의 확인과 별개로 생년월일로 다시 본다)
        LocalDate today = LocalDate.now();
        LocalDate birth = BirthDate.parse(birthDate, today)
                .orElseThrow(() -> new CommonException(ErrorCode.INVALID_PARAMETER));
        if (!BirthDate.isOldEnough(birth, today)) {
            throw new UserException(ErrorCode.UNDER_AGE);
        }

        List<Terms> allTerms = termsRepository.findAllByOrderByTermsIdAsc();
        Set<Long> agreed = agreedTermsIds == null ? Set.of()
                : agreedTermsIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        boolean requiredAgreed = allTerms.stream()
                .filter(terms -> requiredTermsTypes.contains(terms.getTermsTypeCode()) && Boolean.TRUE.equals(terms.getRequiredFlag()))
                .allMatch(terms -> agreed.contains(terms.getTermsId()));
        if (!requiredAgreed) {
            throw new UserException(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
        }

        // 절전 캠페인을 하는 건물의 세대여야 한다
        if (!siteDrConfigRepository.existsById(siteUuid)) {
            throw new CommonException(ErrorCode.NOT_FOUND_SITE);
        }
        Section section = sectionRepository
                .findHousehold(siteUuid, dong.trim() + Section.DONG_SUFFIX, ho.trim() + Section.HO_SUFFIX)
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_HOUSEHOLD));

        Optional<Resident> resident = residentMatcher.match(section.getSectionUuid(), name, birth);
        boolean preRegistered = resident.isPresent();
        // 명단에 구분이 적혀 있으면 관리사무소가 확인한 그 값을 쓴다
        String householdRole = resident.map(Resident::getHouseholdRoleCode).orElse(householdRoleCode);
        if (CommCd.HouseholdRole.HEAD.equals(householdRole) && householdHeadGuard.hasOtherHead(section.getSectionUuid(),
                resident.map(Resident::getResidentId).orElse(null), null)) {
            throw new UserException(ErrorCode.HOUSEHOLD_HEAD_EXISTS);
        }

        Users candidate = userBuilder
                .role(PermissionCd.MEMBER.name())
                .mobileNumber(ResidentMatcher.formatMobile(mobileNumber))
                .birthDate(birth)
                .site(section.getSite())
                .section(section)
                .statusCode(preRegistered ? CommCd.UserStat.APPROVED : CommCd.UserStat.PENDING)
                .joinRouteCode(preRegistered ? CommCd.JoinRoute.PRE_REGISTERED : CommCd.JoinRoute.OFFICE_APPROVED)
                .householdRoleCode(householdRole)
                .build();
        if (usersRepository.existsByUserId(candidate.getUserId())) {
            throw new UserException(ErrorCode.DUPLICATED_USER_ID);
        }

        // 같은 아이디로 거의 동시에 가입하면 위의 확인을 둘 다 통과할 수 있어, 저장할 때 한 번 더 거른다
        Users user;
        try {
            user = usersRepository.saveAndFlush(candidate);
        } catch (DataIntegrityViolationException e) {
            // 아이디 중복(dr_user_login_id_un)일 때만 그렇게 안내한다. 다른 제약 위반(길이 초과 등)은 그대로 올린다
            String cause = String.valueOf(e.getMostSpecificCause().getMessage());
            if (cause.contains("login_id")) throw new UserException(ErrorCode.DUPLICATED_USER_ID);
            // 같은 세대에서 두 사람이 거의 동시에 세대주로 가입한 경우
            if (cause.contains("dr_user_head_un")) throw new UserException(ErrorCode.HOUSEHOLD_HEAD_EXISTS);
            throw e;
        }
        if (preRegistered) {
            resident.get().link(user);
            // 명단에 구분이 비어 있었으면 가입할 때 고른 값으로 채운다
            if (resident.get().getHouseholdRoleCode() == null) {
                resident.get().updateHousehold(householdRole, resident.get().getReceiptMethodCode());
            }
        }

        for (Terms terms : allTerms) {
            if (agreed.contains(terms.getTermsId())) {
                userTermsAgreementRepository.save(new UserTermsAgreement(user.getUserUuid(), terms.getTermsId(), true));
            }
        }

        if (preRegistered) {
            grantSignupCredit(user);
        }
        return user;
    }

    /** 가입 크레딧: 세대당 한 번, 바로 지급 완료. 일회성 한도와 총 예산의 남은 만큼만 준다 */
    @Transactional
    public void grantSignupCredit(Users user) {
        Section section = user.getSection();
        if (section == null || user.getSite() == null) return;
        UUID siteUuid = user.getSite().getSiteUuid();

        // 줄을 잠가 두어, 같은 건물의 가입 크레딧·정산이 한도를 동시에 계산하지 않게 한다
        SiteDrConfig config = siteDrConfigRepository.findByIdForUpdate(siteUuid).orElse(null);
        if (config == null || config.getCreditSignup() == null || config.getCreditSignup() <= 0) return;

        long amount = config.getCreditSignup();
        if (config.getOnetimeLimit() != null) {
            amount = Math.min(amount, config.getOnetimeLimit() - creditHistoryRepository.sumOnetimeAmountByPlace(siteUuid));
        }
        if (config.getBudgetCredit() != null) {
            amount = Math.min(amount, config.getBudgetCredit() - creditHistoryRepository.sumAmountByPlace(siteUuid));
        }
        if (amount <= 0) {
            log.warn("[credit] 가입 크레딧 미적립: 지급 한도가 남아 있지 않습니다 (건물 {})", siteUuid);
            return;
        }
        // 이미 받은 세대인지는 저장하는 문장이 함께 확인한다 (동시에 가입·승인되어도 한 줄만 들어간다)
        creditHistoryRepository.insertSignupCredit(section.getSectionUuid(), user.getUserUuid(), (int) amount, LocalDate.now());
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (Exception e) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
