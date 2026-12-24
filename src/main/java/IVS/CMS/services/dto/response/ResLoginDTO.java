package IVS.CMS.services.dto.response;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResLoginDTO {
    @JsonProperty("access_token")
    private String accessToken;

    @JsonProperty("expires_in")
    private Long expiresIn;

    private Boolean mfaRequired;
    private Boolean mfaSetupRequired;
    private String mfaTicket;
    private Boolean mfaSetupRecommended;
    private LocalDateTime mfaGraceDeadline;
    private java.util.List<String> mfaRecoveryCodes;

    private UserLogin user;

    @Setter
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserLogin {
        private long id;
        private String email;
        private String employeeCode;
        private String fullname;
        private String avatarUrl;
        // private RoleLogin role;
    }

    // @Setter
    // @Getter
    // @AllArgsConstructor
    // @NoArgsConstructor
    // public static class RoleLogin {
    // private long id;
    // private String name;
    // private List<String> permissions;
    // }

    @Setter
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserGetAccount {
        private UserLogin user;
    }
}
