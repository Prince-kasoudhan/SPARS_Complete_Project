package com.spars.repository;

import com.spars.entity.CareerDomain;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CareerDomainRepository extends JpaRepository<CareerDomain, Long> {
    Optional<CareerDomain> findByDomainNameIgnoreCase(String domainName);
    List<CareerDomain> findByActiveTrue();
}
