package IVS.CMS.services;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class ClientAppearanceEventService {

    private static final long NO_TIMEOUT = 0L;
    private static final String UPDATED_MESSAGE =
            "Giao diện trang khách đã được cập nhật. Vui lòng tải lại trang.";

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final AtomicLong version = new AtomicLong(System.currentTimeMillis());

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(NO_TIMEOUT);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(ignored -> emitters.remove(emitter));

        sendEvent(emitter, "connected", Map.of(
                "status", "ok",
                "version", version.get()));

        return emitter;
    }

    public long notifyAppearanceUpdated() {
        long nextVersion = version.incrementAndGet();
        Map<String, Object> payload = Map.of(
                "version", nextVersion,
                "message", UPDATED_MESSAGE);

        for (SseEmitter emitter : emitters) {
            sendEvent(emitter, "appearance_updated", payload);
        }
        return nextVersion;
    }

    private void sendEvent(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (IOException ignored) {
            emitters.remove(emitter);
            emitter.complete();
        }
    }
}
