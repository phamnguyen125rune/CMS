package IVS.CMS.services;

import IVS.CMS.domain.RefreshToken;
import IVS.CMS.domain.User;
import IVS.CMS.services.dto.response.ResLoginDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthTokenService {
    ResLoginDTO issueTokens(User user, HttpServletResponse response);

    ResLoginDTO issueTokens(User user, HttpServletRequest request, HttpServletResponse response, String existingFamilyId);

    ResLoginDTO rotateTokens(User user, RefreshToken previousToken, HttpServletRequest request, HttpServletResponse response);

    void clearRefreshTokenCookie(HttpServletResponse response);
}
