package com.ip.equipusv.controllers;

import com.ip.equipusv.config.GdprProperties;
import com.ip.equipusv.dto.response.GdprAgreementResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gdpr")
@RequiredArgsConstructor
public class GdprController {

    private final GdprProperties gdprProperties;

    @Operation(security = {}, summary = "Current GDPR agreement version borrowers must accept when reserving")
    @GetMapping("/agreement")
    public ResponseEntity<GdprAgreementResponse> currentAgreement() {
        String url = gdprProperties.agreementUrl();
        return ResponseEntity.ok(new GdprAgreementResponse(
                gdprProperties.agreementVersion(),
                url == null || url.isBlank() ? null : url
        ));
    }
}
