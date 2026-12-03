package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.dto.AdminAlarmDto;
import com.companywe.communitydr.api.dto.PagingResponseDto;
import com.companywe.communitydr.api.repository.query.AdminAlarmQueryRepository;
import com.companywe.xergy.commons.Pagination;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 운영자 알람 관리 (REQ-16-01): 이벤트 알람 발송 이력 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAlarmService {
    private final OperatorSiteService operatorSiteService;
    private final AdminAlarmQueryRepository adminAlarmQueryRepository;
    private final CommonCodeService commonCodeService;

    public PagingResponseDto<List<AdminAlarmDto.ItemDto>> getAlarms(LocalDate from, LocalDate to, String alarmTypeCode,
                                                                   String channelCode, Pagination pagination) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        Map<String, String> typeNames = commonCodeService.names(CommCd.Typ.ALARM_TYPE);
        Map<String, String> channelNames = commonCodeService.names(CommCd.Typ.CHANNEL);
        List<AdminAlarmDto.ItemDto> rows = adminAlarmQueryRepository.findAll(siteUuid, from, to, alarmTypeCode, channelCode,
                pagination.getOffset(), pagination.getLimit());
        rows.forEach(row -> row.setNames(
                typeNames.getOrDefault(row.getAlarmTypeCode(), row.getAlarmTypeCode()),
                channelNames.getOrDefault(row.getChannelCode(), row.getChannelCode())));
        return new PagingResponseDto<>(rows, adminAlarmQueryRepository.count(siteUuid, from, to, alarmTypeCode, channelCode));
    }

    public AdminAlarmDto.OptionsDto getOptions() {
        return new AdminAlarmDto.OptionsDto(toCodes(commonCodeService.names(CommCd.Typ.ALARM_TYPE)), toCodes(commonCodeService.names(CommCd.Typ.CHANNEL)));
    }

    private static List<AdminAlarmDto.CodeDto> toCodes(Map<String, String> names) {
        return names.entrySet().stream().map(e -> new AdminAlarmDto.CodeDto(e.getKey(), e.getValue())).toList();
    }
}
