package com.otilm.cryptosense.certificate.discovery.cryptosense;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AnalyzerProject implements Serializable {

    private String id;
    private String name;
    private String api;

}
