package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.ResidentRequestDto;
import com.companywe.communitydr.api.service.AdminResidentService;
import com.companywe.communitydr.api.util.PageParam;
import com.companywe.communitydr.api.util.ResidentExcelReader;
import com.companywe.xergy.commons.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 운영자: 사전 등록 명단 관리 */
@RestController
@RequestMapping("/admin/residents")
@RequiredArgsConstructor
public class AdminResidentController {
    private final AdminResidentService adminResidentService;

    /** joined: ALL 전체 / JOINED 가입 / NOT_JOINED 미가입 */
    @GetMapping
    public ResponseEntity getResidents(@RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "ALL") String joined,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "10") int limit) {
        return ResponseUtil.SUCCESS(adminResidentService.getResidents(keyword, joined, PageParam.of(page, limit)));
    }

    @PostMapping
    public ResponseEntity createResident(@RequestBody ResidentRequestDto request) {
        return ResponseUtil.SUCCESS(adminResidentService.createResident(request));
    }

    @PutMapping("/{residentId}")
    public ResponseEntity updateResident(@PathVariable Long residentId, @RequestBody ResidentRequestDto request) {
        return ResponseUtil.SUCCESS(adminResidentService.updateResident(residentId, request));
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("사전등록명단_양식.xlsx", StandardCharsets.UTF_8).build().toString())
                .body(ResidentExcelReader.template());
    }

    /** save=false 면 저장하지 않고 줄마다 결과만 본다(미리보기) */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity importResidents(@RequestParam("file") MultipartFile file,
                                          @RequestParam(defaultValue = "false") boolean save) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return ResponseUtil.SUCCESS(adminResidentService.importResidents(in, save));
        }
    }

    @DeleteMapping("/{residentId}")
    public ResponseEntity deleteResident(@PathVariable Long residentId) {
        adminResidentService.deleteResident(residentId);
        return ResponseUtil.SUCCESS();
    }
}
