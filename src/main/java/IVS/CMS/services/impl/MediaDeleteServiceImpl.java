package IVS.CMS.services.impl;

import java.util.List;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import IVS.CMS.config.MediaDeleteConfig;
import IVS.CMS.domain.MediaDelete;
import IVS.CMS.repositories.MediaDeleteRepository;

@Component
public class MediaDeleteServiceImpl {

    private final MediaDeleteRepository mediaDeleteRepository;
    private final Cloudinary cloudinary;
    private final MediaDeleteConfig config;

    public MediaDeleteServiceImpl(MediaDeleteRepository mediaDeleteRepository, Cloudinary cloudinary, MediaDeleteConfig config) {
        this.mediaDeleteRepository = mediaDeleteRepository;
        this.cloudinary = cloudinary;
        this.config = config;
    }

    @Scheduled(fixedDelayString = "${cms.media-delete.fixed-delay-ms:5000}")
    public void deleteMedia() {
        List<MediaDelete> mediaDeletes = mediaDeleteRepository.findPending(config.getBatchSize());

        for (MediaDelete mediaDelete : mediaDeletes) {
            if (!mediaDeleteRepository.claim(mediaDelete.getDeleteId())) {
                continue;
            }

            deleteMediaOnCloudinary(mediaDelete);
        }
    }

    private void deleteMediaOnCloudinary(MediaDelete mediaDelete) {
        try {
            Map<?, ?> result = cloudinary.uploader().destroy(mediaDelete.getUploadFile(),
                    ObjectUtils.asMap("resource_type", mediaDelete.getResourceType(), "type", "upload", "invalidate", true)
            );

            Object status = result.get("result");

            if ("ok".equals(status) || "not found".equals(status)) {
                mediaDeleteRepository.markCompleted(mediaDelete.getDeleteId());
                return;
            }

            throw new RuntimeException("Cloudinary delete failed: " + result);

        } catch (Exception e) {
            String errorMessage = e.getMessage();

            if (errorMessage == null || errorMessage.isBlank()) {
                errorMessage = e.getClass().getSimpleName();
            }

            int nextRetryCount = mediaDelete.getRetryCount() + 1;

            if (nextRetryCount >= config.getMaxRetries()) {
                mediaDeleteRepository.markFailed(mediaDelete.getDeleteId(), errorMessage);
            } else {
                mediaDeleteRepository.retry(mediaDelete.getDeleteId(), errorMessage);
            }
        }
    }
}