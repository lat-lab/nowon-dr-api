package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.HouseholdRoleRequestDto;
import com.companywe.communitydr.api.dto.SignupRejectRequestDto;
import com.companywe.communitydr.api.service.AdminHouseholdService;
import com.companywe.communitydr.api.util.PageParam;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** 운영자: 참여자(가입자) 관리 (REQ-14-01) */
@RestController
@RequestMapping("/admin/households")
@RequiredArgsConstructor
public class AdminHouseholdController {
    private final AdminHouseholdService adminHouseholdService;

    /** status: ALL 전체 / PENDING 확인 중 / APPROVED 승인 / REJECTED 반려 */
    @GetMapping
    public ResponseEntity getHouseholds(@RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "ALL") String status,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int limit) {
        return ResponseUtil.SUCCESS(adminHouseholdService.getHouseholds(keyword, status, PageParam.of(page, limit)));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String keyword,
                                         @RequestParam(defaultValue = "ALL") String status) {
        String fileName = "참여자_관리_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".xlsx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(adminHouseholdService.exportHouseholds(keyword, status));
    }

    @PutMapping("/{userUuid}/approve")
    public ResponseEntity approve(@PathVariable UUID userUuid) {
        adminHouseholdService.approve(userUuid);
        return ResponseUtil.SUCCESS();
    }

    @PutMapping("/{userUuid}/household-role")
    public ResponseEntity updateHouseholdRole(@PathVariable UUID userUuid, @RequestBody HouseholdRoleRequestDto request) {
        adminHouseholdService.updateHouseholdRole(userUuid, request);
        return ResponseUtil.SUCCESS();
    }

    @PutMapping("/{userUuid}/reject")
    public ResponseEntity reject(@PathVariable UUID userUuid, @RequestBody SignupRejectRequestDto request) {
        adminHouseholdService.reject(userUuid, request);
        return ResponseUtil.SUCCESS();
    }

    /** 반려된 계정만. 지우면 같은 이메일·카카오로 다시 가입 신청할 수 있다 */
    @DeleteMapping("/{userUuid}")
    public ResponseEntity deleteRejected(@PathVariable UUID userUuid) {
        adminHouseholdService.deleteRejected(userUuid);
        return ResponseUtil.SUCCESS();
    }

    @PutMapping("/{userUuid}/reset-password")
    public ResponseEntity resetPassword(@PathVariable UUID userUuid) {
        return ResponseUtil.SUCCESS(adminHouseholdService.resetPassword(userUuid));
    }
}
