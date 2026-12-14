package org.civicwarranty.service;

import org.civicwarranty.config.AppProperties;
import org.civicwarranty.config.JwtService;
import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.EmailVerificationTokenRepository;
import org.civicwarranty.repository.RefreshTokenRepository;
import org.civicwarranty.repository.RoleRepository;
import org.civicwarranty.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EmailVerificationTokenRepository evtRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailNotificationService emailService;
    private final AuditChainService auditChainService;
    private final AppProperties props;

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       EmailVerificationTokenRepository evtRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailNotificationService emailService,
                       AuditChainService auditChainService,
                       AppProperties props) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.evtRepository = evtRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.auditChainService = auditChainService;
        this.props = props;
    }

    @Transactional
    public RegisterResult register(String email, String password, String fullName, String phone,
                                   String organization, RoleName requestedRole) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }
        Role role = roleRepository.findByName(requestedRole)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Unknown role: " + requestedRole));

        User user = new User();
        user.setEmail(email.trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName.trim());
        user.setPhone(phone);
        user.setOrganization(organization);
        user.setRole(role);
        user.setEmailVerified(false);
        // Citizens auto-approve upon email verification; elevated roles require Auditor approval in PRODUCTION
        user.setApproved(requestedRole == RoleName.CITIZEN);
        User saved = userRepository.save(user);

        String token = UUID.randomUUID().toString();
        EmailVerificationToken evt = new EmailVerificationToken();
        evt.setUser(saved);
        evt.setToken(token);
        evt.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        evtRepository.save(evt);

        emailService.sendVerificationEmail(saved.getEmail(), saved.getFullName(), token);
        auditChainService.appendEvent(WorkspaceScope.PRODUCTION, null, "USER", String.valueOf(saved.getId()),
                "USER_REGISTERED", saved.getEmail(), role.getName().name(),
                Map.of("role", role.getName().name(), "requiresApproval", !saved.isApproved()));

        return new RegisterResult(saved.getId(), saved.getEmail(), role.getName().name(),
                saved.isApproved(), "Verification email sent");
    }

    @Transactional
    public void verifyEmail(String token) {
        EmailVerificationToken evt = evtRepository.findByToken(token)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid verification token"));
        if (evt.getUsedAt() != null || evt.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Verification token expired or already used");
        }
        evt.setUsedAt(Instant.now());
        User user = evt.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        evtRepository.save(evt);
    }

    @Transactional
    public TokenPair login(String email, String password) {
        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        if (!user.isEmailVerified()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Email address not verified");
        }
        if (!user.isApproved()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Elevated role pending Auditor approval in Production");
        }
        return issueTokenPair(user);
    }

    @Transactional
    public TokenPair refresh(String rawRefreshToken) {
        String hash = HashUtils.sha256Hex(rawRefreshToken);
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token revoked or expired");
        }
        stored.setRevoked(true);
        refreshTokenRepository.save(stored);
        User user = stored.getUser();
        if (!user.isApproved() || !user.isEmailVerified()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account not active");
        }
        return issueTokenPair(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex(rawRefreshToken))
                .ifPresent(rt -> {
                    rt.setRevoked(true);
                    refreshTokenRepository.save(rt);
                });
    }

    @Transactional
    public UserSummary approveUser(Long targetUserId, User approver) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        if (!target.isEmailVerified()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "User must verify email before approval");
        }
        target.setApproved(true);
        User saved = userRepository.save(target);

        auditChainService.appendEvent(WorkspaceScope.PRODUCTION, null, "USER", String.valueOf(saved.getId()),
                "USER_APPROVED", approver.getEmail(), approver.getRole().getName().name(),
                Map.of("approvedEmail", saved.getEmail(), "role", saved.getRole().getName().name()));
        return UserSummary.from(saved);
    }

    public List<UserSummary> listPendingApprovals() {
        return userRepository.findByApprovedFalseAndEmailVerifiedTrue().stream()
                .map(UserSummary::from)
                .toList();
    }

    private TokenPair issueTokenPair(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
        RefreshToken rt = new RefreshToken();
        rt.setUser(user);
        rt.setTokenHash(HashUtils.sha256Hex(rawRefresh));
        rt.setExpiresAt(Instant.now().plusMillis(props.getJwt().getRefreshExpirationMs()));
        refreshTokenRepository.save(rt);
        return new TokenPair(accessToken, rawRefresh, UserSummary.from(user));
    }

    public record RegisterResult(Long userId, String email, String role, boolean approved, String message) {}
    public record TokenPair(String accessToken, String refreshToken, UserSummary user) {}
    public record UserSummary(Long id, String email, String fullName, String organization, String role,
                              boolean emailVerified, boolean approved) {
        public static UserSummary from(User u) {
            return new UserSummary(u.getId(), u.getEmail(), u.getFullName(), u.getOrganization(),
                    u.getRole().getName().name(), u.isEmailVerified(), u.isApproved());
        }
    }
}
