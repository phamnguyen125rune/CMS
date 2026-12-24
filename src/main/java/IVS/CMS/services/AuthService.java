package IVS.CMS.services;

import IVS.CMS.services.dto.request.ReqLoginDTO;
import IVS.CMS.services.dto.response.ResLoginDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {

    ResLoginDTO login(ReqLoginDTO loginDTO, HttpServletResponse response);

    ResLoginDTO exchangeOAuthCode(String code, HttpServletResponse response);

    ResLoginDTO refresh(String refreshToken, HttpServletResponse response);

    ResLoginDTO refresh(String refreshToken, HttpServletRequest request, HttpServletResponse response);

    ResLoginDTO.UserGetAccount getAccount();

    void logout(HttpServletResponse response);

    void logout(HttpServletRequest request, String refreshTokenCookie, HttpServletResponse response);
}