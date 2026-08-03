package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.RefreshToken;
import com.vaultx.backend.domain.model.Role;
import com.vaultx.backend.domain.model.RoleType;
import com.vaultx.backend.domain.model.User;
import com.vaultx.backend.domain.model.Customer;
import com.vaultx.backend.domain.model.CustomerStatus;
import com.vaultx.backend.domain.model.KycStatus;
import com.vaultx.backend.domain.model.Wallet;
import com.vaultx.backend.domain.model.LoginSession;
import com.vaultx.backend.dto.*;
import com.vaultx.backend.dto.event.UserCreatedEvent;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.exception.ConflictException;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.exception.UnauthorizedException;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.RefreshTokenRepository;
import com.vaultx.backend.repository.RoleRepository;
import com.vaultx.backend.repository.UserRepository;
import com.vaultx.backend.repository.WalletRepository;
import com.vaultx.backend.repository.LoginSessionRepository;
import com.vaultx.backend.security.CustomUserDetails;
import com.vaultx.backend.security.JwtProperties;
import com.vaultx.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final AuthenticationManager authenticationManager;
    private final AuditLogService auditLogService;
    private final CustomerRepository customerRepository;
    private final WalletRepository walletRepository;
    private final KafkaProducerService kafkaProducerService;
    private final FraudService fraudService;
    private final LoginSessionRepository loginSessionRepository;

    @Transactional
    public UserResponse register(RegisterRequest request, String ipAddress) {
        if (userRepository.existsByEmail(request.getEmail())) {
            auditLogService.log("REGISTER_FAILED", request.getEmail(), ipAddress, "Duplicate email registration attempt");
            throw new ConflictException("Email is already registered");
        }

        Role userRole = roleRepository.findByName(RoleType.ROLE_USER)
                .orElseThrow(() -> new ResourceNotFoundException("Default role ROLE_USER not found in system"));

        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .roles(Collections.singleton(userRole))
                .enabled(true)
                .locked(false)
                .build();

        User savedUser = userRepository.save(user);

        Customer customer = Customer.builder()
                .user(savedUser)
                .kycStatus(KycStatus.PENDING)
                .emailVerified(false)
                .phoneVerified(false)
                .status(CustomerStatus.ACTIVE)
                .build();
        Customer savedCustomer = customerRepository.save(customer);

        Wallet wallet = Wallet.builder()
                .customer(savedCustomer)
                .balance(BigDecimal.ZERO)
                .currency("USD")
                .build();
        walletRepository.save(wallet);

        kafkaProducerService.sendUserCreated(new UserCreatedEvent(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getFirstName(),
                savedUser.getLastName()
        ));

        auditLogService.log("REGISTER_SUCCESS", savedUser.getEmail(), ipAddress, 
                "User registered with ID: " + savedUser.getId() + ", Customer ID: " + savedCustomer.getId());

        return mapToUserResponse(savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress, String userAgent) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
            );

            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
            User user = userDetails.getUser();

            if (!user.isEnabled()) {
                throw new UnauthorizedException("Account is disabled");
            }
            if (user.isLocked()) {
                throw new UnauthorizedException("Account is locked");
            }

            String accessToken = jwtService.generateToken(userDetails);
            RefreshToken refreshToken = createRefreshToken(user);

            // Log successful session
            LoginSession session = LoginSession.builder()
                    .email(user.getEmail())
                    .ipAddress(ipAddress)
                    .userAgent(userAgent)
                    .loginStatus("SUCCESS")
                    .build();
            loginSessionRepository.save(session);

            // Reset suspicious login counters on success
            fraudService.resetLoginAttempts(user.getEmail());

            auditLogService.log("LOGIN_SUCCESS", user.getEmail(), ipAddress, "Successful user login");

            return AuthResponse.builder()
                    .accessToken(accessToken)
                    .refreshToken(refreshToken.getToken())
                    .email(user.getEmail())
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .roles(user.getRoles().stream().map(r -> r.getName().name()).toList())
                    .build();

        } catch (BadCredentialsException e) {
            // Log failed session
            LoginSession session = LoginSession.builder()
                    .email(request.getEmail())
                    .ipAddress(ipAddress)
                    .userAgent(userAgent)
                    .loginStatus("FAILED")
                    .build();
            loginSessionRepository.save(session);

            // Track suspicious login attempts in Redis
            fraudService.checkLoginAttempts(request.getEmail(), ipAddress);

            auditLogService.log("LOGIN_FAILED", request.getEmail(), ipAddress, "Invalid credentials login attempt");
            throw new UnauthorizedException("Invalid email or password");
        }
    }

    @Transactional
    public AuthResponse refresh(TokenRefreshRequest request, String ipAddress) {
        String requestToken = request.getRefreshToken();

        RefreshToken refreshToken = refreshTokenRepository.findByToken(requestToken)
                .orElseThrow(() -> {
                    auditLogService.log("REFRESH_TOKEN_FAILED", "UNKNOWN", ipAddress, "Invalid token provided: " + requestToken);
                    return new UnauthorizedException("Refresh token is invalid or missing");
                });

        if (refreshToken.isRevoked()) {
            // Replay attack safety: revoke all user tokens if a revoked token is used
            refreshTokenRepository.revokeAllUserTokens(refreshToken.getUser());
            auditLogService.log("REFRESH_TOKEN_REPLAY_ATTACK", refreshToken.getUser().getEmail(), ipAddress, 
                    "Attempted refresh with already revoked token. Revoked all active tokens.");
            throw new UnauthorizedException("Refresh token has been revoked. All user sessions terminated.");
        }

        if (refreshToken.getExpiryDate().isBefore(Instant.now())) {
            refreshTokenRepository.delete(refreshToken);
            auditLogService.log("REFRESH_TOKEN_EXPIRED", refreshToken.getUser().getEmail(), ipAddress, "Token expired");
            throw new UnauthorizedException("Refresh token is expired. Please login again.");
        }

        // Token rotation: revoke old token and create a new one
        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);

        User user = refreshToken.getUser();
        CustomUserDetails userDetails = new CustomUserDetails(user);

        String accessToken = jwtService.generateToken(userDetails);
        RefreshToken newRefreshToken = createRefreshToken(user);

        auditLogService.log("REFRESH_TOKEN_SUCCESS", user.getEmail(), ipAddress, "Token rotated successfully");

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(newRefreshToken.getToken())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .roles(user.getRoles().stream().map(r -> r.getName().name()).toList())
                .build();
    }

    @Transactional
    public void logout(String requestToken, String ipAddress) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(requestToken)
                .orElseThrow(() -> new BadRequestException("Invalid token"));

        User user = refreshToken.getUser();
        refreshTokenRepository.revokeAllUserTokens(user);

        auditLogService.log("LOGOUT_SUCCESS", user.getEmail(), ipAddress, "Logged out user and revoked all tokens");
    }

    @Transactional(readOnly = true)
    public UserResponse getMe(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return mapToUserResponse(user);
    }

    private RefreshToken createRefreshToken(User user) {
        // Build cryptographically secure UUID-based token string
        String tokenString = UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(tokenString)
                .expiryDate(Instant.now().plusMillis(jwtProperties.getRefreshTokenExpirationMs()))
                .revoked(false)
                .build();

        return refreshTokenRepository.save(refreshToken);
    }

    private UserResponse mapToUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .roles(user.getRoles().stream().map(r -> r.getName().name()).toList())
                .build();
    }
}
