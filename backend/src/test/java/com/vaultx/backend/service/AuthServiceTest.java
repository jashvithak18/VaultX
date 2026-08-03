package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.Role;
import com.vaultx.backend.domain.model.RoleType;
import com.vaultx.backend.domain.model.User;
import com.vaultx.backend.dto.RegisterRequest;
import com.vaultx.backend.dto.UserResponse;
import com.vaultx.backend.exception.ConflictException;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.RefreshTokenRepository;
import com.vaultx.backend.repository.RoleRepository;
import com.vaultx.backend.repository.UserRepository;
import com.vaultx.backend.repository.WalletRepository;
import com.vaultx.backend.security.JwtProperties;
import com.vaultx.backend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private JwtProperties jwtProperties;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private KafkaProducerService kafkaProducerService;
    @Mock
    private FraudService fraudService;

    @InjectMocks
    private AuthService authService;

    private RegisterRequest registerRequest;
    private Role userRole;
    private User user;

    @BeforeEach
    void setUp() {
        registerRequest = RegisterRequest.builder()
                .email("test@vaultx.com")
                .password("password123")
                .firstName("John")
                .lastName("Doe")
                .build();

        userRole = Role.builder()
                .id(UUID.randomUUID())
                .name(RoleType.ROLE_USER)
                .build();

        user = User.builder()
                .email("test@vaultx.com")
                .password("hashedPassword")
                .firstName("John")
                .lastName("Doe")
                .enabled(true)
                .locked(false)
                .build();
        user.setId(UUID.randomUUID());
    }

    @Test
    void register_Success() {
        when(userRepository.existsByEmail(registerRequest.getEmail())).thenReturn(false);
        when(roleRepository.findByName(RoleType.ROLE_USER)).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode(registerRequest.getPassword())).thenReturn("hashedPassword");
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(customerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(walletRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        UserResponse response = authService.register(registerRequest, "127.0.0.1");

        assertNotNull(response);
        assertEquals(user.getEmail(), response.getEmail());
        assertEquals(user.getFirstName(), response.getFirstName());
        verify(userRepository, times(1)).save(any(User.class));
        verify(auditLogService, times(1)).log(eq("REGISTER_SUCCESS"), eq(user.getEmail()), any(), any());
    }

    @Test
    void register_ConflictEmail_ThrowsException() {
        when(userRepository.existsByEmail(registerRequest.getEmail())).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(registerRequest, "127.0.0.1"));
        verify(userRepository, never()).save(any(User.class));
        verify(auditLogService, times(1)).log(eq("REGISTER_FAILED"), eq(registerRequest.getEmail()), any(), any());
    }
}
