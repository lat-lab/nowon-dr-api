package com.companywe.communitydr.api.repository.query;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 이벤트별 참여자 리스트의 참여율 = 총 참여 횟수 ÷ 종료된 이벤트 수 */
class AdminEventQueryRepositoryTest {

    @Test
    void 시안_예시_종료_4건_중_4회_100_3회_75_1회_25() {
        assertEquals(100, AdminEventQueryRepository.participationRate(4, 4));
        assertEquals(75, AdminEventQueryRepository.participationRate(3, 4));
        assertEquals(25, AdminEventQueryRepository.participationRate(1, 4));
    }

    @Test
    void 나누어_떨어지지_않으면_반올림한다() {
        assertEquals(33, AdminEventQueryRepository.participationRate(1, 3));
        assertEquals(67, AdminEventQueryRepository.participationRate(2, 3));
    }

    @Test
    void 종료된_이벤트가_없으면_0이고_100을_넘지_않는다() {
        assertEquals(0, AdminEventQueryRepository.participationRate(0, 0));
        assertEquals(0, AdminEventQueryRepository.participationRate(1, 0));
        assertEquals(100, AdminEventQueryRepository.participationRate(5, 4));
    }
}
