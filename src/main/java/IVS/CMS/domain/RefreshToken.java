package IVS.CMS.domain;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RefreshToken {
    private Long refreshTokenId;
    private Long userId;
    private String token;
    private String tokenFamilyId;
    private String deviceId;
    private String deviceName;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime expiredAt;
    private LocalDateTime lastUsedAt;
    private LocalDateTime revokedAt;
    private Long replacedById;

    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}