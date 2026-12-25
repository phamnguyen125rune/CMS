package IVS.CMS.repositories;

import java.util.List;
import java.util.Optional;

import IVS.CMS.domain.UserMfaMethod;

public interface MfaRepository {

    Optional<UserMfaMethod> findTotpMethodByUserId(long userId);

    void upsertTotpMethod(long userId, String secretEncrypted, boolean verified, Long actorId);

    void markTotpVerified(long userId, Long actorId);

    void deleteAllMethodsByUserId(long userId);

    void replaceRecoveryCodes(long userId, List<String> codeHashes);

    void deleteRecoveryCodesByUserId(long userId);

    int countUnusedRecoveryCodes(long userId);

    boolean consumeRecoveryCode(long userId, String codeHash);

    int enableEmailOtpForRole(long roleId, Long actorId);

    int disableAllMethodsForRole(long roleId);
}
