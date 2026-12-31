package IVS.CMS.services;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import IVS.CMS.domain.User;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.error.BadRequestException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionEventService {

    private static final long NO_TIMEOUT = 0L;
    private static final String LOCKED_MESSAGE = "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.";
    private static final String PASSWORD_RESET_MESSAGE = "Mật khẩu tài khoản của bạn đã được đặt lại. Vui lòng đăng nhập lại.";
    private static final String PERMISSIONS_UPDATED_MESSAGE = "Phân quyền tài khoản của bạn vừa được cập nhật. Đang tải lại trang...";
    private final ConcurrentMap<Long, CopyOnWriteArrayList<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();
    private final UserRepository userRepository;

    public SseEmitter subscribeCurrentUser() {
        String email = SecurityService.getCurrentUserLogin()
                .orElseThrow(() -> new BadRequestException("Bạn chưa đăng nhập"));

        User user = this.userRepository.findByEmail(email);
        if (user == null || user.getUserId() == null || user.getUserId() <= 0) {
            throw new BadRequestException("Phiên đăng nhập không hợp lệ");
        }

        SseEmitter emitter = new SseEmitter(NO_TIMEOUT);
        emittersByUser.computeIfAbsent(user.getUserId(), ignored -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> removeEmitter(user.getUserId(), emitter));
        emitter.onTimeout(() -> removeEmitter(user.getUserId(), emitter));
        emitter.onError(ignored -> removeEmitter(user.getUserId(), emitter));

        sendEvent(user.getUserId(), emitter, "connected", Map.of(
                "status", "ok",
                "userId", user.getUserId()));

        return emitter;
    }

    public void notifyAccountLocked(long userId) {
        notifyAndDisconnect(userId, "account_locked", LOCKED_MESSAGE);
    }

    public void notifyPasswordReset(long userId) {
        notifyAndDisconnect(userId, "password_reset", PASSWORD_RESET_MESSAGE);
    }

    public void notifyPermissionsUpdated(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        for (Long userId : userIds) {
            if (userId == null) {
                continue;
            }
            List<SseEmitter> emitters = emittersByUser.get(userId);
            if (emitters == null || emitters.isEmpty()) {
                continue;
            }
            Map<String, Object> payload = Map.of(
                    "message", PERMISSIONS_UPDATED_MESSAGE,
                    "userId", userId);
            emitters.forEach(emitter -> sendEvent(userId, emitter, "permissions_updated", payload));
        }
    }

    private void notifyAndDisconnect(long userId, String eventName, String message) {
        List<SseEmitter> emitters = emittersByUser.remove(userId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        Map<String, Object> payload = Map.of(
                "message", message,
                "userId", userId);

        emitters.forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(payload));
            } catch (IOException | RuntimeException ignored) {
            } finally {
                try {
                    emitter.complete();
                } catch (RuntimeException ignored) {
                }
            }
        });
    }

    private void sendEvent(long userId, SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (IOException ignored) {
            removeEmitter(userId, emitter);
            emitter.complete();
        }
    }

    private void removeEmitter(long userId, SseEmitter emitter) {
        List<SseEmitter> emitters = emittersByUser.get(userId);
        if (emitters == null) {
            return;
        }
        emitters.remove(emitter);
        if (emitters.isEmpty()) {
            emittersByUser.remove(userId);
        }
    }
}