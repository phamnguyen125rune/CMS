package IVS.CMS.domain;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter @Setter
public class JobApplication {
    private Long applicationId;
    private String applicationCode;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String position;
    private String portfolioUrl;
    private String expectedSalary;
    private String cvUrl;
    private String cvFileName;
    private String note;
    private boolean consentAccepted;
    private String status;
    private String replyMessage;
    private String gmailMessageId;
    private String gmailThreadId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
