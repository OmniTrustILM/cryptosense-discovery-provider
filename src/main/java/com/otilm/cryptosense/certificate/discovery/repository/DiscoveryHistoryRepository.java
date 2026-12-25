package com.otilm.cryptosense.certificate.discovery.repository;

import com.otilm.cryptosense.certificate.discovery.dao.DiscoveryHistory;
import jakarta.transaction.Transactional;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
@Transactional
public interface DiscoveryHistoryRepository extends JpaRepository<DiscoveryHistory, Long> {
    Optional<DiscoveryHistory> findById(Long Id);

    Optional<DiscoveryHistory> findByUuid(String uuid);
}
