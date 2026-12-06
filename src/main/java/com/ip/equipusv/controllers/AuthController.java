package com.ip.equipusv.controllers;

import com.ip.equipusv.dto.request.LoginRequest;
import com.ip.equipusv.dto.request.RegisterRequest;
import com.ip.equipusv.dto.request.ResendVerificationRequest;
import com.ip.equipusv.dto.request.VerifyEmailRequest;
import com.ip.equipusv.dto.response.LoginResponse;
import com.ip.equipusv.dto.response.RegisterResponse;
import com.ip.equipusv.services.AuthService;
import com.ip.equipusv.services.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;

    @Operation(security = {})
    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(authService.register(request));
    }

    @Operation(security = {})
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(security = {}, summary = "Verify an e-mail address with the 6-digit code sent after registration")
    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request
    ) {
        emailVerificationService.verify(request.email(), request.code());
        return ResponseEntity.noContent().build();
    }

    @Operation(security = {}, summary = "Send a new verification code to an unverified account")
    @PostMapping("/resend-verification")
    public ResponseEntity<Void> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request
    ) {
        emailVerificationService.resend(request.email());
        return ResponseEntity.accepted().build();
    }
}