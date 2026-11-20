package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.service.AdminCreditService;
import com.companywe.communitydr.api.util.PageParam;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영자: 크레딧 관리 (REQ-13-01) */
@RestController
@RequestMapping("/admin/credits")
@RequiredArgsConstructor
public class AdminCreditController {
    private final AdminCreditService adminCreditService;

    /** 합계, 정산 예정(전부), 적립 내역(페이지) */
    @GetMapping
    public ResponseEntity getCredits(@RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "10") int limit) {
        return ResponseUtil.SUCCESS(adminCreditService.getCredits(PageParam.of(page, limit)));
    }

    /** 정산 확정: 정산 중 → 지급 대기 */
    @PutMapping("/confirm")
    public ResponseEntity confirm() {
        return ResponseUtil.SUCCESS(adminCreditService.confirm());
    }

    /** 지급 처리: 지급 대기 → 지급 완료 */
    @PutMapping("/{creditId}/pay")
    public ResponseEntity pay(@PathVariable Long creditId) {
        return ResponseUtil.SUCCESS(adminCreditService.pay(creditId));
    }
}
