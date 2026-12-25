package com.otilm.cryptosense.certificate.discovery;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing
@PropertySource(
        value = "file:${cryptosense-discovery-provider.config.dir:/etc/cryptosense-discovery-provider}/cryptosense-discovery-provider.properties",
        ignoreResourceNotFound = true)
public class ApplicationConfig {
}
