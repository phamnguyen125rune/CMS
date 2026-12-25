package IVS.CMS.services;

import java.util.List;

import IVS.CMS.services.dto.security.MfaDTOs.ActiveSessionResponse;
import jakarta.servlet.http.HttpServletRequest;

public interface SessionManagementService {

    List<ActiveSessionResponse> listCurrentUserSessions(HttpServletRequest request, String refreshTokenCookie);

    void revokeCurrentUserSession(long sessionId);

    int revokeOtherSessionsForCurrentUser(HttpServletRequest request, String refreshTokenCookie);

    int revokeAllSessionsGlobally(HttpServletRequest request);
}
