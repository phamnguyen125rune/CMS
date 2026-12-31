package IVS.CMS.services;

import IVS.CMS.domain.User;
import IVS.CMS.services.dto.request.ReqCustomerRegisterDTO;
import IVS.CMS.services.dto.request.ReqResetPasswordWithOtpDTO;
import IVS.CMS.services.dto.request.ReqUserCreateDTO;
import IVS.CMS.services.dto.response.ResOtpVerifyDTO;
import IVS.CMS.services.dto.response.ResUserCreateDTO;

public interface AuthOtpService {
    void sendRegisterOtp(ReqUserCreateDTO req);

    ResUserCreateDTO verifyRegisterOtp(String email, String otp);

    void sendCustomerRegisterOtp(ReqCustomerRegisterDTO req);

    ResUserCreateDTO verifyCustomerRegisterOtp(String email, String otp);

    void sendEmailChangeOtp(long userId, String newEmail);

    User verifyEmailChangeOtp(long userId, String newEmail, String otp);

    void sendForgotPasswordOtp(String email);

    ResOtpVerifyDTO verifyForgotPasswordOtp(String email, String otp);

    void resetPassword(ReqResetPasswordWithOtpDTO req);

    boolean isMailConfigured();

    void sendMfaEmailOtp(String email);

    void verifyMfaEmailOtp(String email, String otp);
}