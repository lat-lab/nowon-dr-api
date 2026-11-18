package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Users;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UsersRepository extends JpaRepository<Users, UUID> {
    Optional<Users> findByUserIdAndDelFlagFalse(String userId);

    Optional<Users> findByUserUuidAndDelFlagFalse(UUID userUuid);

    Optional<Users> findByKakaoIdAndDelFlagFalse(String kakaoId);

    boolean existsByUserId(String userId);
}
