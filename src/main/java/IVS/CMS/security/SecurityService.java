package IVS.CMS.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.util.Base64;

import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.response.ResLoginDTO;

@Service
public class SecurityService {

    private static final Logger log = LoggerFactory.getLogger(SecurityService.class);

    public static final MacAlgorithm JWT_ALGORITHM = MacAlgorithm.HS512;

    private final JwtEncoder jwtEncoder;
    private final SecuritySettingsService securitySettingsService;

    @Value("${CMS.jwt.base64-secret}")
    private String jwtKey;

    @Value("${CMS.jwt.access-token-validity-in-seconds}")
    private long accessTokenJwtExpiration;

    @Value("${CMS.jwt.refresh-token-validity-in-seconds}")
    private long refreshTokenExpiration;

    public SecurityService(JwtEncoder jwtEncoder, SecuritySettingsService securitySettingsService) {
        this.jwtEncoder = jwtEncoder;
        this.securitySettingsService = securitySettingsService;
    }

    public String createAccessToken(ResLoginDTO.UserLogin res) {
        Instant now = Instant.now();
        long accessSeconds = securitySettingsService.getSessionSettings().getAccessTokenMinutes() * 60L;
        Instant validity = now.plus(accessSeconds > 0 ? accessSeconds : this.accessTokenJwtExpiration, ChronoUnit.SECONDS);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(validity)
                .subject(res.getEmail())
                .claim("token_type", "access")
                .claim("user", res)
                .build();

        JwsHeader jwsHeader = JwsHeader.with(JWT_ALGORITHM).build();
        return this.jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, claims)).getTokenValue();
    }

    public String createRefreshToken(ResLoginDTO.UserLogin res) {
        Instant now = Instant.now();
        long refreshSeconds = securitySettingsService.getSessionSettings().getRefreshTokenDays() * 86400L;
        Instant validity = now.plus(refreshSeconds > 0 ? refreshSeconds : this.refreshTokenExpiration, ChronoUnit.SECONDS);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(validity)
                .subject(res.getEmail())
                .claim("token_type", "refresh")
                .claim("user", res)
                .build();

        JwsHeader jwsHeader = JwsHeader.with(JWT_ALGORITHM).build();
        return this.jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, claims)).getTokenValue();
    }

    public static Optional<String> getCurrentUserLogin() {
        SecurityContext securityContext = SecurityContextHolder.getContext();
        return Optional.ofNullable(extractPrincipal(securityContext.getAuthentication()));
    }

    private static String extractPrincipal(Authentication authentication) {
        if (authentication == null)
            return null;

        if (authentication.getPrincipal() instanceof UserDetails springSecurityUser) {
            return springSecurityUser.getUsername();
        } else if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        } else if (authentication.getPrincipal() instanceof String s) {
            return s;
        }
        return null;
    }

    public static Optional<Long> getCurrentUserId() {
        SecurityContext securityContext = SecurityContextHolder.getContext();
        return Optional.ofNullable(extractUserId(securityContext.getAuthentication()));
    }

    private static Long extractUserId(Authentication authentication) {
        if (authentication == null)
            return null;

        if (authentication.getPrincipal() instanceof Jwt jwt) {
            Map<String, Object> userClaim = jwt.getClaim("user");
            if (userClaim != null && userClaim.get("id") != null) {
                Object idObj = userClaim.get("id");
                if (idObj instanceof Number number) {
                    return number.longValue();
                }
                try {
                    return Long.parseLong(String.valueOf(idObj));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    public String createMfaChallengeToken(long userId, String email, String purpose) {
        Instant now = Instant.now();
        Instant validity = now.plus(5, ChronoUnit.MINUTES);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(validity)
                .subject(email)
                .claim("token_type", "mfa_challenge")
                .claim("purpose", purpose)
                .claim("user_id", userId)
                .build();

        JwsHeader jwsHeader = JwsHeader.with(JWT_ALGORITHM).build();
        return this.jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, claims)).getTokenValue();
    }

    public Jwt checkValidMfaChallengeToken(String token, String expectedPurpose) {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(getSecretKey())
                .macAlgorithm(JWT_ALGORITHM)
                .build();
        try {
            Jwt jwt = jwtDecoder.decode(token);
            if (!"mfa_challenge".equals(jwt.getClaimAsString("token_type"))) {
                throw new BadCredentialsException("MFA ticket không hợp lệ");
            }
            if (expectedPurpose != null && !expectedPurpose.equals(jwt.getClaimAsString("purpose"))) {
                throw new BadCredentialsException("Mục đích MFA ticket không khớp");
            }
            return jwt;
        } catch (Exception e) {
            log.warn("MFA challenge ticket validation failed: {}", e.getMessage());
            throw new BadCredentialsException("Phiên xác thực 2FA đã hết hạn hoặc không hợp lệ", e);
        }
    }

    public Jwt checkValidRefreshToken(String token) {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(getSecretKey())
                .macAlgorithm(JWT_ALGORITHM)
                .build();
        try {
            Jwt jwt = jwtDecoder.decode(token);
            if (!"refresh".equals(jwt.getClaimAsString("token_type"))) {
                throw new BadCredentialsException("Token không phải Refresh Token hợp lệ");
            }
            return jwt;
        } catch (Exception e) {
            log.warn("Refresh token validation failed: {}", e.getMessage());
            throw new BadCredentialsException("Refresh Token không hợp lệ hoặc đã hết hạn", e);
        }
    }

    private SecretKey getSecretKey() {
        byte[] keyBytes = Base64.from(jwtKey).decode();
        return new SecretKeySpec(keyBytes, 0, keyBytes.length, JWT_ALGORITHM.getName());
    }
}