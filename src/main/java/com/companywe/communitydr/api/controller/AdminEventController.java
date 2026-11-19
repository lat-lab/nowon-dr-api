package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.EventCancelRequestDto;
import com.companywe.communitydr.api.dto.EventDispatchRequestDto;
import com.companywe.communitydr.api.service.EventService;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 운영자: 이벤트 관리 (REQ-15-01) - 수동 발령, 발령 취소 */
@RestController
@RequestMapping("/admin/events")
@RequiredArgsConstructor
public class AdminEventController {
    private final EventService eventService;

    /** 수동 발령 */
    @PostMapping
    public ResponseEntity dispatch(@RequestBody EventDispatchRequestDto request) {
        return ResponseUtil.SUCCESS(eventService.dispatch(request));
    }

    /** 발령 취소 (시작 전까지) */
    @PostMapping("/{eventId}/cancel")
    public ResponseEntity cancel(@PathVariable Long eventId, @RequestBody(required = false) EventCancelRequestDto request) {
        return ResponseUtil.SUCCESS(eventService.cancel(eventId, request));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity get(@PathVariable Long eventId) {
        return ResponseUtil.SUCCESS(eventService.get(eventId));
    }
}
