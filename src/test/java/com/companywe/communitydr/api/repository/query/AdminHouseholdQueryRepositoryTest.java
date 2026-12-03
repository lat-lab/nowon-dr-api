package com.companywe.communitydr.api.repository.query;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminHouseholdQueryRepositoryTest {

    @Test
    void 검색어의_띄어쓰기는_무시한다() {
        assertEquals("101동101호", AdminHouseholdQueryRepository.compact(" 101동 101호 "));
        assertEquals("%101동101호%", AdminHouseholdQueryRepository.likePattern("101동 101호"));
    }

    @Test
    void 검색어가_없으면_모두_찾는다() {
        assertEquals("", AdminHouseholdQueryRepository.compact(null));
        assertEquals("%%", AdminHouseholdQueryRepository.likePattern(null));
    }

    @Test
    void 퍼센트와_밑줄은_글자_그대로_찾는다() {
        assertEquals("%100\\%\\_a\\\\%", AdminHouseholdQueryRepository.likePattern("100%_a\\"));
    }
}
