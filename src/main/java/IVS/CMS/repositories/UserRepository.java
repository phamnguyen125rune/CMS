package IVS.CMS.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import IVS.CMS.domain.User;

@Repository
public interface UserRepository {

    User save(User user);

    Optional<User> findById(long userId);

    List<User> findAll(int limit, int offset);

    User findByEmail(String email);

    User findByGoogleSub(String googleSub);

    void updateGoogleSub(long userId, String googleSub, LocalDateTime updatedAt);

    boolean existsByEmail(String email);

    List<User> findByIds(List<Long> userIds);

    List<User> findByIdsIncludeDeleted(List<Long> userIds);

    int softDeleteByIds(List<Long> userIds, long currentUserId, LocalDateTime deletedAt);

    int hardDeleteByIds(List<Long> userIds, long currentUserId);

    int restoreByIds(List<Long> userIds, long currentUserId, LocalDateTime updatedAt);

    boolean existsByEmailForUpdate(long userId, String email);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumberForUpdate(long userId, String phoneNumber);

    void updateEmail(long userId, String email, Long updatedBy, LocalDateTime updatedAt);

    Optional<User> findByIdIncludeDeleted(long userId);

    long count();

    String findMaxEmployeeCode();

    List<User> findByRoleId(long roleId);

    long countByRoleId(long roleId);

    List<User> findByRoleName(String roleName);

    List<User> findDeletedUsers();

    int updateStatusByIds(List<Long> userIds, boolean isActive, Long updatedBy, LocalDateTime updatedAt);

    void updatePassword(long userId, String passwordHash, Long updatedBy, LocalDateTime updatedAt);

    int updatePasswordAndClearFailuresByIds(List<Long> userIds, String passwordHash, Long updatedBy, LocalDateTime updatedAt);

    User findByEmployeeCode(String employeeCode);

    User findByEmailOrEmployeeCode(String loginId);

    void updateLoginSecurity(long userId, int failedAttempts, int lockCount, LocalDateTime lockedUntil);

    void clearLoginFailures(long userId);

    User findByEmailOrEmployeeCodeIncludeDeleted(String loginId);

}