package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.service.AdminHouseholdService;
import com.companywe.communitydr.api.util.PageParam;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 운영자: 참여자(거주자) 관리 (REQ-14-01). /admin 아래는 운영자만 부를 수 있다(SecurityConfig). */
@RestController
@RequestMapping("/admin/households")
@RequiredArgsConstructor
public class AdminHouseholdController {
    private final AdminHouseholdService adminHouseholdService;

    /** 참여자 리스트. joined: ALL 전체 / JOINED 가입 / NOT_JOINED 미가입 */
    @GetMapping
    public ResponseEntity getHouseholds(@RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "ALL") String joined,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int limit) {
        return ResponseUtil.SUCCESS(adminHouseholdService.getHouseholds(keyword, joined, PageParam.of(page, limit)));
    }

    /** 엑셀 내려받기 (검색 조건에 맞는 세대 전부) */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String keyword,
                                         @RequestParam(defaultValue = "ALL") String joined) {
        String fileName = "참여자_관리_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".xlsx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(adminHouseholdService.exportHouseholds(keyword, joined));
    }

    @PutMapping("/{householdId}/reset-password")
    public ResponseEntity resetPassword(@PathVariable Long householdId) {
        return ResponseUtil.SUCCESS(adminHouseholdService.resetPassword(householdId));
    }
}
