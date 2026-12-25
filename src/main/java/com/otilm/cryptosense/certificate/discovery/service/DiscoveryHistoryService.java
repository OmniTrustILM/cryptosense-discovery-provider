package com.otilm.cryptosense.certificate.discovery.service;

import com.otilm.api.exception.NotFoundException;
import com.otilm.api.model.connector.discovery.DiscoveryRequestDto;
import com.otilm.cryptosense.certificate.discovery.dao.DiscoveryHistory;

public interface DiscoveryHistoryService {
    public DiscoveryHistory addHistory(DiscoveryRequestDto request);

    public DiscoveryHistory getHistoryById(Long id) throws NotFoundException;

    public DiscoveryHistory getHistoryByUuid(String uuid) throws NotFoundException;

    public void setHistory(DiscoveryHistory history);

    void deleteHistory(DiscoveryHistory history);
}
