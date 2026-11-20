package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.NoticeRequestDto;
import com.companywe.communitydr.api.service.AdminSiteService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 운영자: 기타 (REQ-17-01) - 건물 기본 정보, 문의, 공지사항 추가·수정·삭제 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminSiteController {
    private final AdminSiteService adminSiteService;

    @GetMapping("/site-info")
    public ResponseEntity getSiteInfo() {
        return ResponseUtil.SUCCESS(adminSiteService.getSiteInfo());
    }

    @GetMapping("/notices")
    public ResponseEntity getNotices() {
        return ResponseUtil.SUCCESS(adminSiteService.getNotices());
    }

    @GetMapping("/notices/{noticeId}")
    public ResponseEntity getNotice(@PathVariable Long noticeId) {
        return ResponseUtil.SUCCESS(adminSiteService.getNotice(noticeId));
    }

    @PostMapping("/notices")
    public ResponseEntity createNotice(@RequestBody NoticeRequestDto request) {
        return ResponseUtil.SUCCESS(adminSiteService.createNotice(request));
    }

    @PutMapping("/notices/{noticeId}")
    public ResponseEntity updateNotice(@PathVariable Long noticeId, @RequestBody NoticeRequestDto request) {
        return ResponseUtil.SUCCESS(adminSiteService.updateNotice(noticeId, request));
    }

    @DeleteMapping("/notices/{noticeId}")
    public ResponseEntity deleteNotice(@PathVariable Long noticeId) {
        adminSiteService.deleteNotice(noticeId);
        return ResponseUtil.SUCCESS();
    }
}
