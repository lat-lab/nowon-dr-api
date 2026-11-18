package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.UserTermsAgreement;
import com.companywe.communitydr.api.domain.UserTermsAgreementPK;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserTermsAgreementRepository extends JpaRepository<UserTermsAgreement, UserTermsAgreementPK> {}
