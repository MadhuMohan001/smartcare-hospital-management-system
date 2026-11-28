package com.smartcare.controller;

import com.smartcare.dto.request.LoginRequest;
import com.smartcare.dto.request.UserRegistrationRequest;
import com.smartcare.dto.response.ApiResponse;
import com.smartcare.dto.response.AuthenticationResponse;
import com.smartcare.dto.response.UserResponse;
import com.smartcare.service.AuthenticationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(
            @Valid @RequestBody UserRegistrationRequest request
    ) {
        ApiResponse<UserResponse> response = new ApiResponse<>(
                true,
                "Registration successful.",
                authenticationService.register(request),
                Instant.now()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthenticationResponse>> login(
            @Valid @RequestBody LoginRequest request
    ) {
        ApiResponse<AuthenticationResponse> response = new ApiResponse<>(
                true,
                "Login successful.",
                authenticationService.login(request),
                Instant.now()
        );
        return ResponseEntity.ok(response);
    }
}
