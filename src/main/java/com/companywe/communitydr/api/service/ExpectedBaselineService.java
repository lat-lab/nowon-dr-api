package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Holiday;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.stream.Collectors;

/** 예상 기준수요(수동 발령 창의 도움말): 최근 평일의 같은 시간대(시작 1시간 전 ~ 시작) 평균으로 어림한다. 정산에는 쓰지 않는다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExpectedBaselineService {
    static final int DAYS = 5;
    /** 값이 있는 평일을 찾으려고 거슬러 올라가는 날 수 */
    static final int LOOKBACK_DAYS = 21;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final OperatorSiteService operatorSiteService;
    private final DemandService demandService;
    private final HolidayRepository holidayRepository;

    /** 그 시간대에 1분 값이 이 비율 이상 들어온 날만 쓴다 (정산과 같은 기준) */
    @Value("${cdr.settle-min-coverage:0.8}")
    private double minCoverage = 0.8;

    /** expectedBaselineKw 는 쓸 수 있는 날이 없으면 null. fromTime·toTime 은 HH:mm (캠페인 시작 1시간 전 ~ 시작) */
    public record ExpectedBaselineDto(Double expectedBaselineKw, int dayCount, String fromTime, String toTime) {}

    /** siteUuid 가 비어 있으면 운영자가 맡은 건물. startTime 은 HH:mm */
    public ExpectedBaselineDto get(String siteUuid, String startTime) {
        LocalTime time;
        try {
            time = LocalTime.parse(startTime == null ? "" : startTime, TIME);
        } catch (DateTimeParseException e) {
            throw new EventException(ErrorCode.INVALID_PARAMETER);
        }
        return get(resolveSite(siteUuid), time, LocalDate.now());
    }

    /** 오늘보다 앞선 평일(공휴일 제외)을 최근 것부터 보며, 그 시간대의 값이 충분한 날 다섯을 평균한다 */
    ExpectedBaselineDto get(Site site, LocalTime startTime, LocalDate today) {
        Set<LocalDate> holidays = holidayRepository.findAllByDateBetween(today.minusDays(LOOKBACK_DAYS), today).stream()
                .map(Holiday::getDate)
                .collect(Collectors.toSet());

        double sum = 0;
        int dayCount = 0;
        for (int back = 1; back <= LOOKBACK_DAYS && dayCount < DAYS; back++) {
            LocalDate day = today.minusDays(back);
            if (!isWeekday(day) || holidays.contains(day)) continue;
            LocalDateTime to = day.atTime(startTime);
            LocalDateTime from = to.minusHours(1);
            // 곱셈 오차로 딱 맞는 개수가 모자라게 나오지 않게 여유를 둔다
            if (demandService.count1minSamples(site.getSiteUuid(), from, to) + 1e-9 < 60 * minCoverage) continue;
            Double average = demandService.average5minKw(site.getSiteUuid(), from, to);
            if (average == null) continue;
            sum += average;
            dayCount++;
        }
        Double expected = dayCount == 0 ? null : SettlementCalculator.round2(sum / dayCount);
        return new ExpectedBaselineDto(expected, dayCount, startTime.minusHours(1).format(TIME), startTime.format(TIME));
    }

    private static boolean isWeekday(LocalDate day) {
        return day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    private Site resolveSite(String siteUuid) {
        if (siteUuid == null || siteUuid.isBlank()) return operatorSiteService.getSite();
        return operatorSiteService.getSites().stream()
                .filter(site -> site.getSiteUuid().toString().equals(siteUuid))
                .findFirst()
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_SITE));
    }
}
