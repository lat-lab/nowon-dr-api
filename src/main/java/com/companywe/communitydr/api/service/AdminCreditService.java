package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.AdminCreditDto;
import com.companywe.communitydr.api.dto.PagingResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.query.AdminCreditQueryRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import com.companywe.xergy.commons.Pagination;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 운영자 크레딧 관리 (REQ-13-01): 정산 중 → (정산 확정) → 지급 대기 → (지급 처리) → 지급 완료 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminCreditService {
    private static final List<String> SETTLING = List.of(CommCd.CrdtStat.SETTLING);
    private static final List<String> CONFIRMED = List.of(CommCd.CrdtStat.WAITING, CommCd.CrdtStat.PAID);

    private final OperatorSiteService operatorSiteService;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final AdminCreditQueryRepository adminCreditQueryRepository;
    private final CommonCodeService commonCodeService;

    public AdminCreditDto getCredits(Pagination pagination) {
        Site site = operatorSiteService.getSite();
        UUID siteUuid = site.getSiteUuid();
        SiteDrConfig config = siteDrConfigRepository.findById(siteUuid).orElse(null);
        Map<String, Long> sums = adminCreditQueryRepository.sumByStatus(siteUuid);
        long paid = sums.getOrDefault(CommCd.CrdtStat.PAID, 0L);
        long waiting = sums.getOrDefault(CommCd.CrdtStat.WAITING, 0L);
        long settlingSum = sums.getOrDefault(CommCd.CrdtStat.SETTLING, 0L);
        Long budget = config == null ? null : config.getBudgetCredit();

        List<AdminCreditDto.ItemDto> settling = adminCreditQueryRepository.findAll(siteUuid, SETTLING, null, null);
        List<AdminCreditDto.ItemDto> history = adminCreditQueryRepository.findAll(
                siteUuid, CONFIRMED, pagination.getOffset(), pagination.getLimit());
        fillNames(settling);
        fillNames(history);

        return AdminCreditDto.builder()
                .budgetCredit(budget)
                .paidAmount(paid)
                .settlingAmount(settlingSum)
                .waitingAmount(waiting)
                .remainingBudget(budget == null ? null : budget - paid - waiting - settlingSum)
                .settling(settling)
                .history(new PagingResponseDto<>(history, adminCreditQueryRepository.count(siteUuid, CONFIRMED)))
                .build();
    }

    /** 누적 지급 크레딧(지급 완료의 합)과 정산 예정 크레딧(정산 중의 합) */
    public AdminCreditDto.TotalDto getTotal(UUID siteUuid) {
        Map<String, Long> sums = adminCreditQueryRepository.sumByStatus(siteUuid);
        return new AdminCreditDto.TotalDto(
                sums.getOrDefault(CommCd.CrdtStat.PAID, 0L),
                sums.getOrDefault(CommCd.CrdtStat.SETTLING, 0L));
    }

    /** 관리비 차감 또는 입금을 마친 뒤 운영자가 누른다. 지급 대기인 것만 처리된다 */
    @Transactional
    public AdminCreditDto.ItemDto pay(Long creditId) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        if (adminCreditQueryRepository.findOne(siteUuid, creditId) == null) {
            throw new CommonException(ErrorCode.NOT_FOUND_CREDIT);
        }
        String operatorId = AuthenticationUtil.getPrincipal().getUserId();
        if (adminCreditQueryRepository.pay(creditId, operatorId, LocalDateTime.now()) != 1) {
            throw new CommonException(ErrorCode.CREDIT_NOT_PAYABLE);
        }
        log.info("[credit] 지급 처리: 크레딧 {} (처리자 {})", creditId, operatorId);
        AdminCreditDto.ItemDto item = adminCreditQueryRepository.findOne(siteUuid, creditId);
        fillNames(List.of(item));
        return item;
    }

    @Transactional
    public AdminCreditDto.ConfirmResultDto confirm() {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        List<Integer> amounts = adminCreditQueryRepository.confirmSettling(siteUuid, LocalDateTime.now());
        long sum = amounts.stream().mapToLong(Integer::longValue).sum();
        log.info("[credit] 정산 확정: {}건 {}원 (처리자 {})", amounts.size(), sum, AuthenticationUtil.getPrincipal().getUserId());
        return new AdminCreditDto.ConfirmResultDto(amounts.size(), sum);
    }

    private void fillNames(List<AdminCreditDto.ItemDto> items) {
        Map<String, String> typeNames = commonCodeService.names(CommCd.Typ.CREDIT_TYPE);
        Map<String, String> statusNames = commonCodeService.names(CommCd.Typ.CREDIT_STATUS);
        for (int i = 0; i < items.size(); i++) {
            AdminCreditDto.ItemDto item = items.get(i);
            item.setNames(typeNames.getOrDefault(item.getCreditTypeCode(), item.getCreditTypeCode()),
                    statusNames.getOrDefault(item.getCreditStatusCode(), item.getCreditStatusCode()));
        }
    }
}
