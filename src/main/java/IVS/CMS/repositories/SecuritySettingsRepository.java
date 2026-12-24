package IVS.CMS.repositories;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import IVS.CMS.domain.RoleSecurityPolicy;
import IVS.CMS.services.dto.security.RoleSecurityPolicyDTO;

public interface SecuritySettingsRepository {

    Map<String, String> findAllSettings();

    void upsertSetting(String key, String jsonValue, String description, Long userId);

    List<String> findActiveRoleNames();

    boolean existsActiveRoleByName(String roleName);

    Optional<String> findActiveRoleNameById(long roleId);

    List<RoleSecurityPolicyDTO> findRolePolicies();

    Optional<RoleSecurityPolicy> findRolePolicyByRoleId(long roleId);

    void upsertRolePolicy(long roleId, String mfaMode, int maxSessions, Long userId);

    long countVerifiedMfaUsersByRoleId(long roleId);

    boolean isUserVerifiedMfa(long userId);
}
