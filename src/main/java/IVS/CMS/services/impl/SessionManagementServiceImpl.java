package IVS.CMS.services.impl;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.RefreshToken;
import IVS.CMS.repositories.RefreshTokenRepository;
import IVS.CMS.security.RequestMetadataResolver;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.SessionManagementService;
import IVS.CMS.services.dto.security.MfaDTOs.ActiveSessionResponse;
import IVS.CMS.services.error.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class SessionManagementServiceImpl implements SessionManagementService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final ApplicationEventPublisher eventPublisher;

    public SessionManagementServiceImpl(
            RefreshTokenRepository refreshTokenRepository,
            ApplicationEventPublisher eventPublisher) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public List<ActiveSessionResponse> listCurrentUserSessions(
            HttpServletRequest request,
            String refreshTokenCookie) {
        long userId = requireCurrentUserId();
        String currentDeviceId = RequestMetadataResolver.resolveDeviceId(request);
        String normalizedCookie = refreshTokenCookie != null && !"abc".equals(refreshTokenCookie)
                ? refreshTokenCookie
                : null;

        List<RefreshToken> active = refreshTokenRepository.findActiveByUserId(userId);
        return active.stream()
                .map(rt -> {
                    boolean isCurrent = (normalizedCookie != null && normalizedCookie.equals(rt.getToken()))
                            || (currentDeviceId != null && currentDeviceId.equals(rt.getDeviceId()));
                    return ActiveSessionResponse.builder()
                            .sessionId(rt.getRefreshTokenId() != null ? rt.getRefreshTokenId() : 0L)
                            .deviceId(rt.getDeviceId())
                            .deviceName(rt.getDeviceName() != null ? rt.getDeviceName()
                                    : RequestMetadataResolver.resolveDeviceName(rt.getUserAgent()))
                            .ipAddress(rt.getIpAddress())
                            .createdAt(rt.getCreatedAt())
                            .lastUsedAt(rt.getLastUsedAt() != null ? rt.getLastUsedAt() : rt.getCreatedAt())
                            .expiredAt(rt.getExpiredAt())
                            .current(isCurrent)
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void revokeCurrentUserSession(long sessionId) {
        long userId = requireCurrentUserId();
        RefreshToken target = refreshTokenRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new BadRequestException("Phiên đăng nhập không tồn tại"));
        refreshTokenRepository.revokeById(sessionId, userId);

        eventPublisher.publishEvent(new AuditLogEvent(
                userId,
                "SESSION",
                sessionId,
                "SESSION_REVOKED",
                Map.of("sessionId", sessionId, "deviceId", target.getDeviceId() != null ? target.getDeviceId() : ""),
                Map.of("revoked", true),
                200));
    }

    @Override
    @Transactional
    public int revokeOtherSessionsForCurrentUser(HttpServletRequest request, String refreshTokenCookie) {
        long userId = requireCurrentUserId();
        String currentDeviceId = RequestMetadataResolver.resolveDeviceId(request);
        String normalizedCookie = refreshTokenCookie != null && !"abc".equals(refreshTokenCookie)
                ? refreshTokenCookie
                : null;
        if (currentDeviceId == null && normalizedCookie == null) {
            throw new BadRequestException("Không xác định được phiên hiện tại để giữ lại");
        }
        int revoked = refreshTokenRepository.revokeOtherSessions(userId, currentDeviceId, normalizedCookie, userId);
        eventPublisher.publishEvent(new AuditLogEvent(
                userId,
                "SESSION",
                userId,
                "SESSIONS_REVOKED_OTHERS",
                Map.of("userId", userId),
                Map.of("revokedCount", revoked),
                200));
        return revoked;
    }

    @Override
    @Transactional
    public int revokeAllSessionsGlobally(HttpServletRequest request) {
        long adminId = requireCurrentUserId();
        String currentDeviceId = RequestMetadataResolver.resolveDeviceId(request);
        int revoked = refreshTokenRepository.revokeAllActive(adminId, currentDeviceId, adminId);
        eventPublisher.publishEvent(new AuditLogEvent(
                adminId,
                "SECURITY_SETTINGS",
                0L,
                "REVOKE_ALL_SESSIONS",
                Map.of("adminId", adminId),
                Map.of("revokedCount", revoked),
                200));
        return revoked;
    }

    private long requireCurrentUserId() {
        return SecurityService.getCurrentUserId()
                .orElseThrow(() -> new BadRequestException("Bạn chưa đăng nhập"));
    }
}
