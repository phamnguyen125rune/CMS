package IVS.CMS.services.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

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

        private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
                        "jpg", "jpeg", "png", "gif", "webp",
                        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv",
                        "mp4", "webm", "mp3", "wav",
                        "zip");

        private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
                        "image/jpeg", "image/png", "image/gif", "image/webp",
                        "application/pdf",
                        "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/vnd.ms-excel",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-powerpoint",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "text/plain", "text/csv",
                        "video/mp4", "video/webm",
                        "audio/mpeg", "audio/mp3", "audio/wav", "audio/x-wav",
                        "application/zip", "application/x-zip-compressed",
                        "application/octet-stream");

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
                                        "File không được vượt quá " + (maxSizeBytes / (1024 * 1024)) + "MB");
                }

                String originalFileName = file.getOriginalFilename();
                if (originalFileName == null || originalFileName.isBlank()) {
                        throw new BadRequestException("Tên file không hợp lệ");
                }

                String safeFileName = Paths.get(originalFileName).getFileName().toString();
                String fileType = "";
                int dotIndex = safeFileName.lastIndexOf(".");
                if (dotIndex >= 0 && dotIndex < safeFileName.length() - 1) {
                        fileType = safeFileName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
                }

                if (fileType.isEmpty() || !ALLOWED_EXTENSIONS.contains(fileType)) {
                        throw new BadRequestException("Định dạng file không được phép upload: ." + fileType);
                }

                String contentType = file.getContentType();
                String normalizedContentType = (contentType == null || contentType.isBlank())
                                ? "application/octet-stream"
                                : contentType.toLowerCase(Locale.ROOT);
                if (!ALLOWED_MIME_TYPES.contains(normalizedContentType)) {
                        throw new BadRequestException("Loại nội dung file (MIME) không được hỗ trợ: " + contentType);
                }

                try {
                        String publicId = UUID.randomUUID().toString();

                        Map<?, ?> uploadResult = cloudinary.uploader().upload(
                                        file.getBytes(),
                                        ObjectUtils.asMap(
                                                        "folder", mediaFolder,
                                                        "public_id", publicId,
                                                        "resource_type", "auto"));

                        Object secureUrlObj = uploadResult.get("secure_url");
                        Object publicIdObj = uploadResult.get("public_id");
                        if (secureUrlObj == null || secureUrlObj.toString().isBlank()) {
                                throw new RuntimeException("Không nhận được URL từ Cloudinary");
                        }

                        String secureUrl = secureUrlObj.toString();
                        String storedPublicId = (publicIdObj != null && !publicIdObj.toString().isBlank())
                                        ? publicIdObj.toString()
                                        : (mediaFolder + "/" + publicId);

                        Media media = new Media();
                        media.setFileName(safeFileName);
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
                        throw new RuntimeException("Không thể upload file lên Cloudinary", ex);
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
                                .orElseThrow(() -> new ResourceNotFoundException("File " + id + " không tồn tại"));

                String url = resolveMediaUrl(media);
                if (url.contains("/image/upload/")) {
                        url = url.replace("/image/upload/", "/image/upload/fl_attachment/");
                }

                HttpHeaders headers = new HttpHeaders();
                headers.setLocation(URI.create(url));
                headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
                return new ResponseEntity<>(headers, HttpStatus.FOUND);
        }

        @Override
        public void delete(long id) {
                Media media = mediaRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("File không tồn tại"));

                if (mediaRepository.existsInPostMedia(id)) {
                        throw new BadRequestException("Ảnh đang được sử dụng trong bài viết");
                }

                try {
                        String publicId = media.getUploadFile();
                        if (publicId != null && !publicId.isBlank() && !publicId.startsWith("http")) {
                                cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "image"));
                        }
                        mediaRepository.delete(media);
                } catch (IOException e) {
                        throw new RuntimeException("Không thể xóa file trên Cloudinary", e);
                }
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