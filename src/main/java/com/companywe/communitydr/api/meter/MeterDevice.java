package com.companywe.communitydr.api.meter;

/** 수집 대상 장치 (dvc 테이블) */
public record MeterDevice(String deviceId, String deviceTypeCode, String siteUuid) {
}
