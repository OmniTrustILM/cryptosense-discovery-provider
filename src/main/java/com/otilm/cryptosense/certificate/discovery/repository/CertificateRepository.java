package com.otilm.cryptosense.certificate.discovery.repository;

import com.otilm.cryptosense.certificate.discovery.dao.Certificate;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
@Transactional
public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    List<Certificate> findAllByDiscoveryId(Long discoveryId, Pageable pagable);

    List<Certificate> findByDiscoveryId(Long discoveryId);

    Optional<Certificate> findById(Long id);
}
