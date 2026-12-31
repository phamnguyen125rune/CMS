package IVS.CMS.repositories;

import java.util.List;
import java.util.Optional;

import IVS.CMS.domain.RefreshToken;

public interface RefreshTokenRepository {
    long save(RefreshToken refreshToken);

    Optional<RefreshToken> findByTokenAndEmail(String token, String email);

    List<RefreshToken> findActiveByUserId(long userId);

    Optional<RefreshToken> findByIdAndUserId(long refreshTokenId, long userId);

    void markReplaced(long refreshTokenId, long replacedById, Long updatedBy);

    void revokeById(long refreshTokenId, Long updatedBy);

    void revokeFamily(String tokenFamilyId, Long updatedBy);

    int revokeOtherSessions(long userId, String keepDeviceId, String keepToken, Long updatedBy);

    int revokeAllActive(Long exceptUserId, String exceptDeviceId, Long updatedBy);

    void deleteByUserId(long userId);

    void deleteByUserIds(List<Long> userIds);
}
