package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.service.MainService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 운영자 메인 (REQ-12-01). /admin 아래는 운영자만 부를 수 있다 */
@RestController
@RequestMapping("/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {
    private final MainService mainService;

    @GetMapping
    public ResponseEntity getDashboard() {
        return ResponseUtil.SUCCESS(mainService.getMain());
    }
}
