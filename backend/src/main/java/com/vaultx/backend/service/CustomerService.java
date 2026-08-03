package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.*;
import com.vaultx.backend.dto.event.NotificationRequestedEvent;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.exception.UnauthorizedException;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.UserRepository;
import com.vaultx.backend.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final CacheService cacheService;
    private final KafkaProducerService kafkaProducerService;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerProfile(String email) {
        // Try reading from cache
        CustomerResponse cachedProfile = (CustomerResponse) cacheService.getProfile(email);
        if (cachedProfile != null) {
            log.debug("Profile read from cache for: {}", email);
            return cachedProfile;
        }

        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        Wallet wallet = walletRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for customer"));

        CustomerResponse response = mapToCustomerResponse(customer, wallet.getBalance(), wallet.getCurrency());
        
        // Cache the result
        cacheService.cacheProfile(email, response);
        return response;
    }

    @Transactional
    public CustomerResponse updateProfile(String email, UpdateProfileRequest request) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        customer.setPhone(request.getPhone());
        customer.setAddressLine1(request.getAddressLine1());
        customer.setAddressLine2(request.getAddressLine2());
        customer.setCity(request.getCity());
        customer.setState(request.getState());
        customer.setPostalCode(request.getPostalCode());
        customer.setCountry(request.getCountry());

        Customer savedCustomer = customerRepository.save(customer);
        cacheService.evictProfile(email);
        cacheService.evictDashboard(email);

        Wallet wallet = walletRepository.findByCustomerId(savedCustomer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for customer"));

        auditLogService.log("UPDATE_PROFILE", email, null, "Customer profile updated");

        return mapToCustomerResponse(savedCustomer, wallet.getBalance(), wallet.getCurrency());
    }

    @Transactional
    public void sendEmailVerificationOtp(String email) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        if (customer.isEmailVerified()) {
            throw new BadRequestException("Email is already verified");
        }

        String otp = otpService.generateOtp("verify-email:" + email, 6, 300);
        
        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                email, "EMAIL", "Verify your Email", "Use verification code " + otp + " to verify your email."
        ));
    }

    @Transactional
    public void verifyEmail(String email, String code) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        if (!otpService.validateOtp("verify-email:" + email, code)) {
            throw new BadRequestException("Invalid or expired verification OTP");
        }

        customer.setEmailVerified(true);
        if (customer.isPhoneVerified()) {
            customer.setKycStatus(KycStatus.APPROVED);
        }
        customerRepository.save(customer);
        cacheService.evictProfile(email);

        auditLogService.log("EMAIL_VERIFIED", email, null, "Email verified successfully");
    }

    @Transactional
    public void sendPhoneVerificationOtp(String email, String phone) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        customer.setPhone(phone);
        customerRepository.save(customer);

        String otp = otpService.generateOtp("verify-phone:" + email, 6, 300);

        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                email, "SMS", "Verify your Phone", "VaultX code: " + otp
        ));
    }

    @Transactional
    public void verifyPhone(String email, String code) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        if (!otpService.validateOtp("verify-phone:" + email, code)) {
            throw new BadRequestException("Invalid or expired verification OTP");
        }

        customer.setPhoneVerified(true);
        if (customer.isEmailVerified()) {
            customer.setKycStatus(KycStatus.APPROVED);
        }
        customerRepository.save(customer);
        cacheService.evictProfile(email);

        auditLogService.log("PHONE_VERIFIED", email, null, "Phone verified successfully");
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new UnauthorizedException("Incorrect current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                email, "EMAIL", "Password Changed", "Security alert: your account password was changed."
        ));

        auditLogService.log("CHANGE_PASSWORD", email, null, "Password changed successfully");
    }

    @Transactional
    public void forgotPassword(String email) {
        if (!userRepository.existsByEmail(email)) {
            throw new ResourceNotFoundException("User email not registered");
        }

        String otp = otpService.generateOtp("reset-password:" + email, 6, 300);

        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                email, "EMAIL", "Password Reset OTP", "Your password reset OTP is: " + otp
        ));
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!otpService.validateOtp("reset-password:" + request.getEmail(), request.getOtp())) {
            throw new BadRequestException("Invalid or expired password reset OTP");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                request.getEmail(), "EMAIL", "Password Reset Success", "Your account password was successfully reset."
        ));

        auditLogService.log("RESET_PASSWORD_SUCCESS", request.getEmail(), null, "Password reset successfully");
    }

    @Transactional
    public void deactivateAccount(String email) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        customer.setStatus(CustomerStatus.INACTIVE);
        customerRepository.save(customer);

        User user = customer.getUser();
        user.setEnabled(false);
        userRepository.save(user);

        cacheService.evictProfile(email);
        cacheService.evictDashboard(email);

        auditLogService.log("DEACTIVATE_ACCOUNT", email, null, "Customer account deactivated");
    }

    @Transactional
    public void reactivateAccount(String email) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        customer.setStatus(CustomerStatus.ACTIVE);
        customerRepository.save(customer);

        User user = customer.getUser();
        user.setEnabled(true);
        userRepository.save(user);

        cacheService.evictProfile(email);
        cacheService.evictDashboard(email);

        auditLogService.log("REACTIVATE_ACCOUNT", email, null, "Customer account reactivated");
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> searchCustomers(String query, Pageable pageable) {
        return customerRepository.searchCustomers(query, pageable).map(c -> {
            Wallet w = walletRepository.findByCustomerId(c.getId()).orElse(null);
            BigDecimal bal = w != null ? w.getBalance() : BigDecimal.ZERO;
            String cur = w != null ? w.getCurrency() : "USD";
            return mapToCustomerResponse(c, bal, cur);
        });
    }

    private CustomerResponse mapToCustomerResponse(Customer customer, BigDecimal walletBalance, String currency) {
        return CustomerResponse.builder()
                .id(customer.getId())
                .email(customer.getUser().getEmail())
                .firstName(customer.getUser().getFirstName())
                .lastName(customer.getUser().getLastName())
                .phone(customer.getPhone())
                .kycStatus(customer.getKycStatus().name())
                .emailVerified(customer.isEmailVerified())
                .phoneVerified(customer.isPhoneVerified())
                .addressLine1(customer.getAddressLine1())
                .addressLine2(customer.getAddressLine2())
                .city(customer.getCity())
                .state(customer.getState())
                .postalCode(customer.getPostalCode())
                .country(customer.getCountry())
                .status(customer.getStatus().name())
                .walletBalance(walletBalance)
                .currency(currency)
                .build();
    }
}
