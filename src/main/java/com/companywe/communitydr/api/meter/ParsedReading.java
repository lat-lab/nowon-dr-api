package com.companywe.communitydr.api.meter;

/** 원본에서 꺼낸 값. 장치 종류에 따라 쓰는 항목이 다르다 */
public record ParsedReading(Double demandKw, Double availKw, Double availKwh) {
}
