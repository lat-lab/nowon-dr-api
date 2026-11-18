package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.service.MainService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 참여자 메인 (REQ-02-01). /app 아래는 참여자만 부를 수 있다 */
@RestController
@RequestMapping("/app/main")
@RequiredArgsConstructor
public class AppMainController {
    private final MainService mainService;

    @GetMapping
    public ResponseEntity getMain() {
        return ResponseUtil.SUCCESS(mainService.getMain());
    }
}
