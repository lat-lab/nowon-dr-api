package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.EventCancelRequestDto;
import com.companywe.communitydr.api.dto.EventDispatchRequestDto;
import com.companywe.communitydr.api.service.AdminEventQueryService;
import com.companywe.communitydr.api.service.EventService;
import com.companywe.communitydr.api.service.ExpectedBaselineService;
import com.companywe.communitydr.api.util.PageParam;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영자: 이벤트 관리 (REQ-15-01) */
@RestController
@RequestMapping("/admin/events")
@RequiredArgsConstructor
public class AdminEventController {
    private final EventService eventService;
    private final AdminEventQueryService adminEventQueryService;
    private final ExpectedBaselineService expectedBaselineService;

    @GetMapping
    public ResponseEntity getEvents(@RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "5") int limit) {
        return ResponseUtil.SUCCESS(adminEventQueryService.getEvents(PageParam.of(page, limit)));
    }

    @GetMapping("/options")
    public ResponseEntity getOptions() {
        return ResponseUtil.SUCCESS(adminEventQueryService.getOptions());
    }

    /** 수동 발령 창의 목표량 도움말: 최근 평일 같은 시간대의 평균으로 어림한 기준수요 */
    @GetMapping("/expected-baseline")
    public ResponseEntity getExpectedBaseline(@RequestParam(required = false) String siteUuid,
                                              @RequestParam String startTime) {
        return ResponseUtil.SUCCESS(expectedBaselineService.get(siteUuid, startTime));
    }

    @GetMapping("/{eventId}/participants")
    public ResponseEntity getParticipants(@PathVariable Long eventId,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "5") int limit) {
        return ResponseUtil.SUCCESS(adminEventQueryService.getParticipants(eventId, PageParam.of(page, limit)));
    }

    @PostMapping
    public ResponseEntity dispatch(@RequestBody EventDispatchRequestDto request) {
        return ResponseUtil.SUCCESS(eventService.dispatch(request));
    }

    @PostMapping("/{eventId}/cancel")
    public ResponseEntity cancel(@PathVariable Long eventId, @RequestBody(required = false) EventCancelRequestDto request) {
        return ResponseUtil.SUCCESS(eventService.cancel(eventId, request));
    }

    @PostMapping("/{eventId}/urge")
    public ResponseEntity urge(@PathVariable Long eventId) {
        return ResponseUtil.SUCCESS(eventService.urge(eventId));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity get(@PathVariable Long eventId) {
        return ResponseUtil.SUCCESS(eventService.get(eventId));
    }
}
