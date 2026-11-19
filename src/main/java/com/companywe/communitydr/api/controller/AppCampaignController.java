package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.GuideCheckRequestDto;
import com.companywe.communitydr.api.service.CampaignService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 참여자: 절전 캠페인 참여와 실천 체크 (REQ-02-01) */
@RestController
@RequestMapping("/app/campaigns")
@RequiredArgsConstructor
public class AppCampaignController {
    private final CampaignService campaignService;

    /** 절전 캠페인 참여하기 */
    @PostMapping("/{eventId}/participation")
    public ResponseEntity participate(@PathVariable Long eventId) {
        campaignService.participate(eventId);
        return ResponseUtil.SUCCESS();
    }

    /** 절전 실천 가이드 체크 / 해제 */
    @PutMapping("/{eventId}/guides/{guideId}")
    public ResponseEntity checkGuide(@PathVariable Long eventId, @PathVariable Long guideId,
                                     @RequestBody(required = false) GuideCheckRequestDto request) {
        boolean checked = request == null || request.getChecked() == null || request.getChecked();
        campaignService.checkGuide(eventId, guideId, checked);
        return ResponseUtil.SUCCESS();
    }
}
