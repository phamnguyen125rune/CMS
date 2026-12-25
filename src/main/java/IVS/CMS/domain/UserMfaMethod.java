package IVS.CMS.domain;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserMfaMethod {
    private Long id;
    private Long userId;
    private String method;
    private String secretEncrypted;
    private boolean verified;
    private boolean primary;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
