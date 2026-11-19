package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.CreditHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CreditHistoryRepository extends JpaRepository<CreditHistory, Long> {

    /** 내 크레딧 내역 (최근 날짜부터) */
    List<CreditHistory> findAllByUser_UserUuidOrderByCreditDateDescCreditIdDesc(UUID userUuid);

    /** 같은 사람(이름 + 전화번호)에게 같은 구분의 크레딧을 준 적이 있는지. 탈퇴한 계정의 내역도 포함한다. */
    @Query("select count(c) > 0 from CreditHistory c " +
            "where c.creditTypeCode = :creditTypeCode and c.user.userName = :userName and c.user.mobileNumber = :mobileNumber")
    boolean existsByTypeAndPerson(@Param("creditTypeCode") String creditTypeCode,
                                  @Param("userName") String userName,
                                  @Param("mobileNumber") String mobileNumber);
}
