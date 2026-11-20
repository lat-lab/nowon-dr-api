package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.service.AdminAlarmService;
import com.companywe.communitydr.api.util.PageParam;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** 운영자: 알람 관리 (REQ-16-01) */
@RestController
@RequestMapping("/admin/alarms")
@RequiredArgsConstructor
public class AdminAlarmController {
    private final AdminAlarmService adminAlarmService;

    /** 발송 이력. from, to 는 발송일(YYYY-MM-DD), 비우면 전체 기간 */
    @GetMapping
    public ResponseEntity getAlarms(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    @RequestParam(required = false) String alarmTypeCode,
                                    @RequestParam(required = false) String channelCode,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int limit) {
        return ResponseUtil.SUCCESS(adminAlarmService.getAlarms(from, to, alarmTypeCode, channelCode, PageParam.of(page, limit)));
    }

    /** 조회 조건의 선택 항목 (알람 유형, 발송 채널) */
    @GetMapping("/options")
    public ResponseEntity getOptions() {
        return ResponseUtil.SUCCESS(adminAlarmService.getOptions());
    }
}
