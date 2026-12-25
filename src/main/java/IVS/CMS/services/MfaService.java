package IVS.CMS.services;

import java.time.LocalDateTime;

import IVS.CMS.domain.User;
import IVS.CMS.services.dto.response.ResLoginDTO;
import IVS.CMS.services.dto.security.MfaDTOs;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface MfaService {

    enum LoginMfaDecision {
        NONE,
        VERIFY,
        SETUP_REQUIRED,
        GRACE_PERIOD
    }

    record LoginMfaEvaluation(LoginMfaDecision decision, LocalDateTime graceDeadline) {
    }

    LoginMfaEvaluation evaluateLoginMfa(User user);

    void sendChallengeOtp(User user);

    void resendChallengeOtp(String mfaTicket);

    MfaDTOs.StatusResponse getCurrentUserStatus();

    MfaDTOs.SetupResponse beginSetupForCurrentUser();

    MfaDTOs.RecoveryCodesResponse confirmSetupForCurrentUser(String code);

    void disableForCurrentUser(String code);

    MfaDTOs.RecoveryCodesResponse regenerateRecoveryCodesForCurrentUser(String code);

    ResLoginDTO verifyChallenge(String mfaTicket, String code, HttpServletRequest request, HttpServletResponse response);

    MfaDTOs.SetupResponse beginSetupWithTicket(String mfaTicket);

    ResLoginDTO confirmSetupWithTicket(String mfaTicket, String code, HttpServletRequest request, HttpServletResponse response);
}
