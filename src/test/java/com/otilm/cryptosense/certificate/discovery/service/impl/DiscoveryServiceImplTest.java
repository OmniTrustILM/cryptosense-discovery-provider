package com.otilm.cryptosense.certificate.discovery.service.impl;

import java.util.Base64;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiscoveryServiceImplTest {

    @ParameterizedTest
    @CsvSource({"Project:12, 12", "12, 12"})
    void decodesIdWithAndWithoutType(String id, String expected) {
        assertEquals(expected, DiscoveryServiceImpl.decodeId(Base64.getEncoder().encodeToString(id.getBytes())));
    }
}
