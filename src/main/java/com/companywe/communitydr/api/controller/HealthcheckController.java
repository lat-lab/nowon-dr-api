package com.companywe.communitydr.api.controller;

import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthcheckController {

    @GetMapping("/api")
    public ResponseEntity healthCheck() {
        return ResponseUtil.SUCCESS("Api Server is alive.");
    }
}
