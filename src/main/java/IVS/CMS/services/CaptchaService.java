package IVS.CMS.services;

public interface CaptchaService {

    void verifyLoginCaptcha(String token, String loginId, String remoteIp);

    void verifyForgotPasswordCaptcha(String token, String remoteIp);

    void verifyContactFormCaptcha(String token, String remoteIp);
}
