package IVS.CMS.services.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ContentDisposition;
import java.nio.charset.StandardCharsets;

import IVS.CMS.config.UploadConfig;
import IVS.CMS.domain.Media;
import IVS.CMS.repositories.MediaRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.MediaService;
import IVS.CMS.services.dto.response.ResMediaDTO;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MediaServiceImpl implements MediaService {

        private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = Set.of(
                        "jpg", "jpeg", "png", "gif", "webp", "bmp", "avif");
        private static final Set<String> ALLOWED_VIDEO_EXTENSIONS = Set.of(
                        "mp4", "webm", "mov", "m4v", "avi", "mkv");

        private static final Set<String> ALLOWED_IMAGE_MIME_TYPES = Set.of(
                        "image/jpeg", "image/png", "image/gif", "image/webp", "image/bmp", "image/x-ms-bmp", "image/avif");
        private static final Set<String> ALLOWED_VIDEO_MIME_TYPES = Set.of(
                        "video/mp4", "video/webm", "video/quicktime", "video/x-m4v", "video/mp4v-es",
                        "video/x-msvideo", "video/avi", "video/x-matroska");
        private final MediaRepository mediaRepository;
        private final UploadConfig uploadConfig;
        private final Cloudinary cloudinary;

        @Value("${cloudinary.media-folder:}")
        private String mediaFolder;

        public MediaServiceImpl(MediaRepository mediaRepository,
                        UploadConfig uploadConfig,
                        Cloudinary cloudinary) {
                this.mediaRepository = mediaRepository;
                this.uploadConfig = uploadConfig;
                this.cloudinary = cloudinary;
        }

        private String validateMediaFile(MultipartFile file, String fileName) {

                int dotIndex = fileName.lastIndexOf(".");
        
                if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
                        throw new BadRequestException("File không có định dạng hợp lệ");
                }
        
                String extension = fileName.substring(dotIndex + 1)
                        .toLowerCase(Locale.ROOT);
        
                String contentType = file.getContentType();
        
                if (contentType == null || contentType.isBlank()) {
                        throw new BadRequestException("Không xác định được định dạng file");
                }
        
                String normalizedContentType = contentType.toLowerCase(Locale.ROOT);
        
                boolean validImage = ALLOWED_IMAGE_EXTENSIONS.contains(extension)
                        && ALLOWED_IMAGE_MIME_TYPES.contains(normalizedContentType);
        
                boolean validVideo = ALLOWED_VIDEO_EXTENSIONS.contains(extension)
                        && ALLOWED_VIDEO_MIME_TYPES.contains(normalizedContentType);
        
                if (!validImage && !validVideo ) {
                        throw new BadRequestException("Định dạng file không được hỗ trợ: ." + extension);
                }

                return extension;
        }

        @Override
        public List<ResMediaDTO> getAllMedia() {
                return mediaRepository.findAll().stream()
                                .map(this::toDTO)
                                .collect(Collectors.toList());
        }

        @Override
        public List<ResMediaDTO> searchAndFilter(String keyword, String fileType) {
                return mediaRepository.searchAndFilter(keyword, fileType).stream()
                                .map(this::toDTO)
                                .collect(Collectors.toList());
        }

        @Override
        public ResMediaDTO upload(MultipartFile file) {

                if (file == null || file.isEmpty()) {
                        throw new BadRequestException("File không được để trống");
                }

                long maxSizeBytes = uploadConfig.getMediaMaxFileSizeBytes();

                if (file.getSize() > maxSizeBytes) {
                        throw new BadRequestException(
                                "File không được vượt quá "
                                        + (maxSizeBytes / (1024 * 1024)) + "MB");
                }

                String originalFileName = file.getOriginalFilename();

                if (originalFileName == null || originalFileName.isBlank()) {
                        throw new BadRequestException("Tên file không hợp lệ");
                }

                String fileName = Paths.get(originalFileName).getFileName().toString();
                String fileType = validateMediaFile(file, fileName);
                String normalizedContentType = file.getContentType().toLowerCase(Locale.ROOT);

                try {
                        String publicId = UUID.randomUUID().toString();

                        String resourceType = file.getContentType().toLowerCase(Locale.ROOT).startsWith("video/") ? "video" : "image";

                        Map<?, ?> uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap("folder", mediaFolder,"public_id", publicId, "resource_type", resourceType));

                        Object secureUrlObj = uploadResult.get("secure_url");
                        Object publicIdObj = uploadResult.get("public_id");

                        if (secureUrlObj == null || secureUrlObj.toString().isBlank()) {
                        throw new RuntimeException("Không nhận được URL từ Cloudinary");
                        }

                        String secureUrl = secureUrlObj.toString();

                        String storedPublicId = (publicIdObj != null && !publicIdObj.toString().isBlank()) ? publicIdObj.toString() : (mediaFolder + "/" + publicId);

                        Media media = new Media();
                        media.setFileName(fileName);
                        media.setUploadFile(storedPublicId);
                        media.setFilePath(secureUrl);
                        media.setMimeType(normalizedContentType);
                        media.setFileType(fileType);
                        media.setFileSize((int) file.getSize());

                        SecurityService.getCurrentUserId().ifPresent(media::setUploadedBy);

                        media.setUploadedAt(LocalDateTime.now());

                        Media savedMedia = mediaRepository.save(media);

                        return toDTO(savedMedia);

                } catch (IOException ex) {
                        throw new RuntimeException(
                                "Không thể upload file lên Cloudinary", ex);
                }
        }

        @Override
        public ResponseEntity<Resource> view(long id) {
                Media media = mediaRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy file với id: " + id));

                String url = resolveMediaUrl(media);
                return ResponseEntity.status(HttpStatus.FOUND)
                                .location(URI.create(url))
                                .build();
        }

        @Override
        public ResponseEntity<Resource> download(long id) {
                Media media = mediaRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "File " + id + " không tồn tại"));

                try {
                        String url = resolveMediaUrl(media);

                        // Loại bỏ f_auto để Cloudinary trả định dạng gốc
                        url = url.replace("/f_auto/", "/");

                        RestTemplate restTemplate = new RestTemplate();

                        byte[] fileBytes = restTemplate.getForObject(url, byte[].class);

                        if (fileBytes == null || fileBytes.length == 0) {
                                throw new RuntimeException("Không tải được file từ Cloudinary");
                        }

                        String fileName = media.getFileName();

                        String mimeType = media.getMimeType() != null
                                        ? media.getMimeType()
                                        : MediaType.APPLICATION_OCTET_STREAM_VALUE;

                        HttpHeaders headers = new HttpHeaders();
                        headers.setContentType(MediaType.parseMediaType(mimeType));
                        headers.setContentLength(fileBytes.length);
                        headers.setContentDisposition(
                                        ContentDisposition.attachment()
                                                        .filename(fileName, StandardCharsets.UTF_8)
                                                        .build());

                        return new ResponseEntity<>(
                                        new ByteArrayResource(fileBytes),
                                        headers,
                                        HttpStatus.OK);

                } catch (RestClientException ex) {
                        throw new RuntimeException("Không thể tải file từ Cloudinary", ex);
                }
        }

        @Override
        public void delete(long id) {
                Media media = mediaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("File không tồn tại"));

                if (mediaRepository.existsInPostMedia(id)) {
                        throw new BadRequestException("File đang được sử dụng trong bài viết");
                }

                String publicId = media.getUploadFile();

                try {
                        if (publicId != null && !publicId.isBlank() && !publicId.startsWith("http")) {

                                String mimeType = media.getMimeType() != null ? media.getMimeType().toLowerCase(Locale.ROOT) : "";
                                String resourceType = mimeType.startsWith("video/") ? "video" : "image";
                                Map<?, ?> result = destroyCloudinaryWithRetry(publicId, resourceType);
                                Object status = result.get("result");

                                if (!"ok".equals(status) && !"not found".equals(status)) {
                                        throw new RuntimeException("Cloudinary không xóa được file");
                                }
                        }

                        mediaRepository.delete(media);

                } catch (Exception e) {
                        throw new RuntimeException("Không thể xóa file: " + e.getMessage(), e);
                }
        }

        private Map<?, ?> destroyCloudinaryWithRetry(String publicId, String resourceType) {
        
                int maxAttempts = "video".equalsIgnoreCase(resourceType) ? 3 : 1;
        
                for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                        try {
                                Map<?, ?> result = cloudinary.uploader().destroy(
                                        publicId,
                                        ObjectUtils.asMap(
                                                "resource_type", resourceType,
                                                "type", "upload",
                                                "invalidate", true,
                                                "timeout", 120000,
                                                "connect_timeout", 30000
                                        )
                                );
                
                                Object error = result.get("error");
                
                                if (error != null) {
                                        throw new RuntimeException(error.toString());
                                }
                
                                return result;
                
                        } catch (Exception e) {
                                boolean retryable = false;
                                Throwable current = e;
        
                                while (current != null) {
                                        String message = current.getMessage();
                                        if (message != null && (message.contains("420") || message.contains("Timeout waiting for parallel processing"))) {
                                                retryable = true;
                                                break;
                                        }
                                        current = current.getCause();
                                }
        
                                if (!retryable || attempt >= maxAttempts) {
                                        throw new RuntimeException("Cloudinary xóa file thất bại", e);
                                }
        
                                // Chờ 20 giây ở lần 1, 30 giây ở lần 2.
                                long waitTime = attempt == 1 ? 20000L : 30000L;
                        
                                try {
                                        Thread.sleep(waitTime);
                                } catch (InterruptedException interruptedException) {
                                        Thread.currentThread().interrupt();
                        
                                        throw new RuntimeException("Đã bị gián đoạn khi chờ xóa video", interruptedException);
                                }
                        }
                }
                throw new RuntimeException("Cloudinary xóa file thất bại");
        }
        
        private String resolveMediaUrl(Media media) {
                if (media.getFilePath() != null && media.getFilePath().startsWith("http")) {
                        return media.getFilePath();
                }
                throw new ResourceNotFoundException("Không tìm thấy URL hợp lệ cho file: " + media.getFileName());
        }

        private ResMediaDTO toDTO(Media media) {
                ResMediaDTO response = new ResMediaDTO();
                response.setMediaId(media.getMediaId());
                response.setFileName(media.getFileName());
                response.setFilePath(media.getFilePath());
                response.setMimeType(media.getMimeType());
                response.setFileType(media.getFileType());
                response.setFileSize(media.getFileSize());
                response.setUploadedBy(media.getUploadedBy());
                response.setUploadedAt(media.getUploadedAt());
                return response;
        }
}