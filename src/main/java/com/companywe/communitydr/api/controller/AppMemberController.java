package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.NotificationRequestDto;
import com.companywe.communitydr.api.service.AppMemberService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 참여자: 크레딧(REQ-03-01), 설정·공지사항(REQ-04-01). /app 아래는 참여자만 부를 수 있다 */
@RestController
@RequestMapping("/app")
@RequiredArgsConstructor
public class AppMemberController {
    private final AppMemberService appMemberService;

    @GetMapping("/credits")
    public ResponseEntity getCredits() {
        return ResponseUtil.SUCCESS(appMemberService.getCredits());
    }

    @GetMapping("/settings")
    public ResponseEntity getSettings() {
        return ResponseUtil.SUCCESS(appMemberService.getSettings());
    }

    @PutMapping("/settings/notification")
    public ResponseEntity updateNotification(@RequestBody NotificationRequestDto request) {
        appMemberService.updateNotification(request);
        return ResponseUtil.SUCCESS();
    }

    @GetMapping("/notices")
    public ResponseEntity getNotices() {
        return ResponseUtil.SUCCESS(appMemberService.getNotices());
    }

    @GetMapping("/notices/{noticeId}")
    public ResponseEntity getNotice(@PathVariable Long noticeId) {
        return ResponseUtil.SUCCESS(appMemberService.getNotice(noticeId));
    }
}
