package IVS.CMS.services.dto.security;

import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public final class MfaDTOs {

    private MfaDTOs() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusResponse {
        private boolean globalEnabled;
        private boolean totpKeyConfigured;
        private boolean enabled;
        private String roleMfaMode;
        private boolean recoveryCodesEnabled;
        private int remainingRecoveryCodes;
        private LocalDateTime verifiedAt;
        private LocalDateTime graceDeadline;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SetupResponse {
        private String secret;
        private String otpauthUri;
        private String issuer;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryCodesResponse {
        private List<String> recoveryCodes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CodeRequest {
        private String code;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TicketRequest {
        private String mfaTicket;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerifyChallengeRequest {
        private String mfaTicket;
        private String code;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActiveSessionResponse {
        private long sessionId;
        private String deviceId;
        private String deviceName;
        private String ipAddress;
        private LocalDateTime createdAt;
        private LocalDateTime lastUsedAt;
        private LocalDateTime expiredAt;
        private boolean current;
    }
}
