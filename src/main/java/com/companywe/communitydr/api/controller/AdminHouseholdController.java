package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.service.AdminHouseholdService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 운영자: 참여자(거주자) 관리. /admin 아래는 운영자만 부를 수 있다(SecurityConfig). */
@RestController
@RequestMapping("/admin/households")
@RequiredArgsConstructor
public class AdminHouseholdController {
    private final AdminHouseholdService adminHouseholdService;

    @PutMapping("/{householdId}/reset-password")
    public ResponseEntity resetPassword(@PathVariable Long householdId) {
        return ResponseUtil.SUCCESS(adminHouseholdService.resetPassword(householdId));
    }
}
