package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.CommonCode;
import com.companywe.communitydr.api.domain.CreditHistory;
import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Notice;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.CreditSummaryDto;
import com.companywe.communitydr.api.dto.NoticeDto;
import com.companywe.communitydr.api.dto.NotificationRequestDto;
import com.companywe.communitydr.api.dto.SettingsResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.CommonCodeRepository;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.repository.NoticeRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** 참여자 화면의 크레딧, 설정, 공지사항 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppMemberService {
    /** 이 일수 안에 올라온 공지는 NEW 로 표시한다 */
    private static final int NEW_NOTICE_DAYS = 7;

    private final UsersRepository usersRepository;
    private final HouseholdRepository householdRepository;
    private final CreditHistoryRepository creditHistoryRepository;
    private final CommonCodeRepository commonCodeRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final NoticeRepository noticeRepository;

    /**
     * 크레딧 (REQ-03-01).
     *   보유 크레딧 = 확정된 크레딧(지급 대기 + 지급 완료)의 합
     *   정산 예정 = 정산 중인 크레딧
     *   정산 후 보유 크레딧 = 보유 + 정산 중
     */
    public CreditSummaryDto getCredits() {
        UUID userUuid = AuthenticationUtil.getUserUuid();
        Map<String, String> typeNames = codeNames("CRDT_TYP");
        Map<String, String> statusNames = codeNames("CRDT_STAT");

        List<CreditSummaryDto.ItemDto> items = creditHistoryRepository
                .findAllByUser_UserUuidOrderByCreditDateDescCreditIdDesc(userUuid).stream()
                .map(credit -> toItem(credit, typeNames, statusNames))
                .toList();

        List<CreditSummaryDto.ItemDto> pending = items.stream()
                .filter(item -> CommCd.CrdtStat.SETTLING.equals(item.getCreditStatusCode())).toList();
        List<CreditSummaryDto.ItemDto> history = items.stream()
                .filter(item -> !CommCd.CrdtStat.SETTLING.equals(item.getCreditStatusCode())).toList();

        int balance = history.stream().mapToInt(CreditSummaryDto.ItemDto::getCreditAmount).sum();
        int pendingAmount = pending.stream().mapToInt(CreditSummaryDto.ItemDto::getCreditAmount).sum();
        return CreditSummaryDto.builder()
                .balance(balance)
                .pendingAmount(pendingAmount)
                .expectedBalance(balance + pendingAmount)
                .pending(pending)
                .history(history)
                .build();
    }

    /** 설정 (REQ-04-01): 로그인 사용자 정보, 알림 설정, 문의 정보 */
    public SettingsResponseDto getSettings() {
        Users user = getLoginUser();
        Household household = getHousehold(user);
        SiteDrConfig config = siteDrConfigRepository.findById(household.getSite().getSiteUuid()).orElse(null);
        return SettingsResponseDto.builder()
                .userName(user.getUserName())
                .dong(household.getDong())
                .ho(household.getHo())
                .siteName(household.getSite().getSiteName())
                .notiUseFlag(user.getNotiUseFlag())
                .inquiryName(config == null ? null : config.getInquiryName())
                .inquiryTel(config == null ? null : config.getInquiryTel())
                .loginTypeCode(user.getLoginTypeCode())
                .build();
    }

    /** 알림 설정: 끄면 캠페인 알람 수신 대상에서 빠진다 */
    @Transactional
    public void updateNotification(NotificationRequestDto request) {
        if (request == null || request.getNotiUseFlag() == null) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        getLoginUser().updateNotiUseFlag(request.getNotiUseFlag());
    }

    /** 공지사항 목록 (최근 것부터) */
    public List<NoticeDto> getNotices() {
        UUID siteUuid = getHousehold(getLoginUser()).getSite().getSiteUuid();
        LocalDate newSince = LocalDate.now().minusDays(NEW_NOTICE_DAYS);
        return noticeRepository.findAllBySite_SiteUuidAndDelFlagFalseOrderByNoticeIdDesc(siteUuid).stream()
                .map(notice -> NoticeDto.builder()
                        .noticeId(notice.getNoticeId())
                        .title(notice.getTitle())
                        .createdDate(createdDate(notice))
                        .isNew(createdDate(notice) != null && !createdDate(notice).isBefore(newSince))
                        .build())
                .toList();
    }

    public NoticeDto getNotice(Long noticeId) {
        UUID siteUuid = getHousehold(getLoginUser()).getSite().getSiteUuid();
        Notice notice = noticeRepository.findByNoticeIdAndSite_SiteUuidAndDelFlagFalse(noticeId, siteUuid)
                .orElseThrow(() -> new CommonException(ErrorCode.NOT_FOUND_NOTICE));
        return NoticeDto.builder()
                .noticeId(notice.getNoticeId())
                .title(notice.getTitle())
                .content(notice.getContent())
                .createdDate(createdDate(notice))
                .build();
    }

    private static LocalDate createdDate(Notice notice) {
        return notice.getCrtDateTime() == null ? null : notice.getCrtDateTime().toLocalDate();
    }

    private CreditSummaryDto.ItemDto toItem(CreditHistory credit, Map<String, String> typeNames, Map<String, String> statusNames) {
        return new CreditSummaryDto.ItemDto(
                credit.getCreditId(),
                credit.getCreditTypeCode(),
                typeNames.getOrDefault(credit.getCreditTypeCode(), credit.getCreditTypeCode()),
                credit.getCreditAmount(),
                credit.getCreditStatusCode(),
                statusNames.getOrDefault(credit.getCreditStatusCode(), credit.getCreditStatusCode()),
                credit.getCreditDate());
    }

    private Map<String, String> codeNames(String typeCode) {
        return commonCodeRepository.findAllByCommonTypCode_CommTypCdOrderBySortIndexAsc(typeCode).stream()
                .collect(Collectors.toMap(CommonCode::getCommCd, CommonCode::getCommCdNm));
    }

    private Users getLoginUser() {
        return usersRepository.findByUserUuidAndDelFlagFalse(AuthenticationUtil.getUserUuid())
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_USER));
    }

    private Household getHousehold(Users user) {
        return householdRepository.findByUser_UserUuid(user.getUserUuid())
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_HOUSEHOLD));
    }
}
