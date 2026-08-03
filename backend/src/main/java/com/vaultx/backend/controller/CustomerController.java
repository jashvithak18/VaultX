package com.vaultx.backend.controller;

import com.vaultx.backend.dto.ApiResponse;
import com.vaultx.backend.dto.ChangePasswordRequest;
import com.vaultx.backend.dto.CustomerResponse;
import com.vaultx.backend.dto.ResetPasswordRequest;
import com.vaultx.backend.dto.UpdateProfileRequest;
import com.vaultx.backend.service.CustomerService;
import com.vaultx.backend.domain.model.LoginSession;
import com.vaultx.backend.repository.LoginSessionRepository;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@Tag(name = "Customer Management", description = "Endpoints for managing customer profile status and KYC verifications")
public class CustomerController {

    private final CustomerService customerService;
    private final LoginSessionRepository loginSessionRepository;

    @GetMapping("/profile")
    @Operation(summary = "Get current customer profile", description = "Retrieves active customer account details including wallet status")
    public ResponseEntity<ApiResponse<CustomerResponse>> getProfile(Principal principal) {
        CustomerResponse response = customerService.getCustomerProfile(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(response, "Profile retrieved successfully"));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update customer profile details", description = "Refreshes phone, address configurations and evicts caching systems")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateProfile(
            Principal principal,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        CustomerResponse response = customerService.updateProfile(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Profile updated successfully"));
    }

    @PostMapping("/email/verify/send")
    @Operation(summary = "Send email verification code", description = "Dispatches a 5-minute numeric OTP email to client")
    public ResponseEntity<ApiResponse<Void>> sendEmailVerification(Principal principal) {
        customerService.sendEmailVerificationOtp(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(null, "Verification email sent successfully"));
    }

    @PostMapping("/email/verify")
    @Operation(summary = "Verify email code", description = "Compares client code and changes email verification status to true")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(Principal principal, @RequestParam String code) {
        customerService.verifyEmail(principal.getName(), code);
        return ResponseEntity.ok(ApiResponse.success(null, "Email verified successfully"));
    }

    @PostMapping("/phone/verify/send")
    @Operation(summary = "Send phone verification code", description = "Stores target phone number and delivers verification OTP")
    public ResponseEntity<ApiResponse<Void>> sendPhoneVerification(Principal principal, @RequestParam String phone) {
        customerService.sendPhoneVerificationOtp(principal.getName(), phone);
        return ResponseEntity.ok(ApiResponse.success(null, "Verification SMS dispatched successfully"));
    }

    @PostMapping("/phone/verify")
    @Operation(summary = "Verify phone code", description = "Compares SMS verification code and updates status")
    public ResponseEntity<ApiResponse<Void>> verifyPhone(Principal principal, @RequestParam String code) {
        customerService.verifyPhone(principal.getName(), code);
        return ResponseEntity.ok(ApiResponse.success(null, "Phone verified successfully"));
    }

    @PutMapping("/password")
    @Operation(summary = "Change password", description = "Validates current credentials and assigns a new encoded password value")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            Principal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        customerService.changePassword(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password updated successfully"));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request password reset", description = "Triggers password recovery sequence and generates OTP")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@RequestParam String email) {
        customerService.forgotPassword(email);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset code dispatched"));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Confirm password reset", description = "Matches recovery code and resets password values")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        customerService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset successfully"));
    }

    @PostMapping("/deactivate")
    @Operation(summary = "Deactivate profile", description = "Locks authentication details and disables customer profiles")
    public ResponseEntity<ApiResponse<Void>> deactivate(Principal principal) {
        customerService.deactivateAccount(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(null, "Account deactivated successfully"));
    }

    @PostMapping("/reactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reactivate profile", description = "Restores user login state (Admin operation)")
    public ResponseEntity<ApiResponse<Void>> reactivate(@RequestParam String email) {
        customerService.reactivateAccount(email);
        return ResponseEntity.ok(ApiResponse.success(null, "Account reactivated successfully"));
    }

    @GetMapping("/search")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Search customer directory", description = "Allows administrators to query directories with pagination (Admin operation)")
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> search(
            @RequestParam String query,
            Pageable pageable
    ) {
        Page<CustomerResponse> results = customerService.searchCustomers(query, pageable);
        return ResponseEntity.ok(ApiResponse.success(results, "Search returned successfully"));
    }

    @GetMapping("/login-sessions")
    @Operation(summary = "Get user's recent login history", description = "Retrieves the top 5 recent login session devices and status log")
    public ResponseEntity<ApiResponse<List<LoginSession>>> getLoginSessions(Principal principal) {
        List<LoginSession> sessions = loginSessionRepository.findTop5ByEmailOrderByCreatedAtDesc(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(sessions, "Login sessions retrieved"));
    }
}
