package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.CommonCode;
import com.companywe.communitydr.api.domain.CreditHistory;
import com.companywe.communitydr.api.domain.Notice;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.CreditSummaryDto;
import com.companywe.communitydr.api.dto.NoticeDto;
import com.companywe.communitydr.api.dto.NotificationRequestDto;
import com.companywe.communitydr.api.dto.SettingsResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.repository.CommonCodeRepository;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.NoticeRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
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
    private static final int NEW_NOTICE_DAYS = 7;

    private final LoginUserService loginUserService;
    private final CreditHistoryRepository creditHistoryRepository;
    private final CommonCodeRepository commonCodeRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final NoticeRepository noticeRepository;
    private final SettlementService settlementService;

    /** 우리 세대의 크레딧 (REQ-03-01). 정산 중인 크레딧과 정산 전 캠페인의 예상 금액은 보유가 아니라 정산 예정으로 센다 */
    public CreditSummaryDto getCredits() {
        UUID sectionUuid = loginUserService.getSection().getSectionUuid();
        Map<String, String> typeNames = codeNames(CommCd.Typ.CREDIT_TYPE);
        Map<String, String> statusNames = codeNames(CommCd.Typ.CREDIT_STATUS);

        List<CreditSummaryDto.ItemDto> items = creditHistoryRepository
                .findAllBySection_SectionUuidOrderByCreditDateDescCreditIdDesc(sectionUuid).stream()
                .map(credit -> toItem(credit, typeNames, statusNames))
                .toList();

        List<CreditSummaryDto.ItemDto> pending = items.stream()
                .filter(item -> CommCd.CrdtStat.SETTLING.equals(item.getCreditStatusCode())).toList();
        List<CreditSummaryDto.ItemDto> history = items.stream()
                .filter(item -> !CommCd.CrdtStat.SETTLING.equals(item.getCreditStatusCode())).toList();

        int balance = history.stream().mapToInt(CreditSummaryDto.ItemDto::getCreditAmount).sum();
        List<CreditSummaryDto.EstimateDto> estimates = settlementService.previewCredits(sectionUuid).stream()
                .map(preview -> new CreditSummaryDto.EstimateDto(
                        preview.eventId(), preview.eventDate(), preview.amount(), preview.reductionKw()))
                .toList();
        int pendingAmount = pending.stream().mapToInt(CreditSummaryDto.ItemDto::getCreditAmount).sum()
                + estimates.stream().mapToInt(CreditSummaryDto.EstimateDto::getCreditAmount).sum();
        return CreditSummaryDto.builder()
                .balance(balance)
                .pendingAmount(pendingAmount)
                .expectedBalance(balance + pendingAmount)
                .estimates(estimates)
                .pending(pending)
                .history(history)
                .build();
    }

    /** 설정 (REQ-04-01) */
    public SettingsResponseDto getSettings() {
        Users user = loginUserService.getUser();
        Section section = loginUserService.getSection(user);
        Site site = getSite(user);
        SiteDrConfig config = siteDrConfigRepository.findById(site.getSiteUuid()).orElse(null);
        return SettingsResponseDto.builder()
                .userName(user.getUserName())
                .dong(section.getDong())
                .ho(section.getHo())
                .siteName(site.getSiteName())
                .householdRoleCode(user.getHouseholdRoleCode())
                .notiUseFlag(user.getNotiUseFlag())
                .inquiryName(config == null ? null : config.getInquiryName())
                .inquiryEmail(config == null ? null : config.getInquiryEmail())
                .loginTypeCode(user.getLoginTypeCode())
                .build();
    }

    /** 알림 설정: 끄면 캠페인 알람 수신 대상에서 빠진다 */
    @Transactional
    public void updateNotification(NotificationRequestDto request) {
        if (request == null || request.getNotiUseFlag() == null) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        loginUserService.getUser().updateNotiUseFlag(request.getNotiUseFlag());
    }

    public List<NoticeDto> getNotices() {
        UUID siteUuid = loginUserService.getMemberSite().getSiteUuid();
        LocalDate newSince = LocalDate.now().minusDays(NEW_NOTICE_DAYS);
        return noticeRepository.findAllBySite_SiteUuidAndDelDateTimeIsNullOrderByNoticeIdDesc(siteUuid).stream()
                .map(notice -> NoticeDto.builder()
                        .noticeId(notice.getNoticeId())
                        .title(notice.getTitle())
                        .createdDate(createdDate(notice))
                        .isNew(createdDate(notice) != null && !createdDate(notice).isBefore(newSince))
                        .build())
                .toList();
    }

    public NoticeDto getNotice(Long noticeId) {
        UUID siteUuid = loginUserService.getMemberSite().getSiteUuid();
        Notice notice = noticeRepository.findByNoticeIdAndSite_SiteUuidAndDelDateTimeIsNull(noticeId, siteUuid)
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
        return commonCodeRepository.findAllByTypeCodeOrderBySortIndexAsc(typeCode).stream()
                .collect(Collectors.toMap(CommonCode::getCommCd, CommonCode::getCommCdNm));
    }

    private Site getSite(Users user) {
        return user.getSite() != null ? user.getSite() : loginUserService.getSection(user).getSite();
    }
}
