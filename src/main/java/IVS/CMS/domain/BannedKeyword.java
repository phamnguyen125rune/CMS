package IVS.CMS.domain;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BannedKeyword {
    private Long id;
    private String keyword;
    private String matchType;
    private String action;
    private Boolean isActive;
    private LocalDateTime createdAt;
}
