package IVS.CMS.services.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import IVS.CMS.config.UploadConfig;
import IVS.CMS.domain.Media;
import IVS.CMS.services.dto.response.ResMediaDTO;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;
import IVS.CMS.repositories.MediaRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.MediaService;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;

@Service
public class MediaServiceImpl implements MediaService {

        private final MediaRepository mediaRepository;
        private final UploadConfig uploadConfig;

        @Value("${media.upload-dir}")
        private String mediaUploadDir;

        public MediaServiceImpl(MediaRepository mediaRepository, UploadConfig uploadConfig) {
                this.mediaRepository = mediaRepository;
                this.uploadConfig = uploadConfig;
        }

        private Path getUploadPath() {

                return Paths.get(mediaUploadDir)
                                .toAbsolutePath()
                                .normalize();
        }

        @Override
        public List<ResMediaDTO> getAllMedia() {

                return mediaRepository.findAll().stream().map(this::toDTO).collect(Collectors.toList());
        }

        @Override
        public List<ResMediaDTO> searchAndFilter(String keyword, String fileType) {

                return mediaRepository.searchAndFilter(keyword, fileType).stream().map(this::toDTO)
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

                try {

                        Path uploadPath = getUploadPath();

                        if (!Files.exists(uploadPath)) {
                                Files.createDirectories(uploadPath);
                        }

                        String originalFileName = file.getOriginalFilename();

                        if (originalFileName == null || originalFileName.isBlank()) {

                                throw new BadRequestException("Tên file không hợp lệ");
                        }

                        String extension = "";
                        String fileType = "";

                        int dotIndex = originalFileName.lastIndexOf(".");

                        if (dotIndex >= 0 && dotIndex < originalFileName.length() - 1) {

                                extension = originalFileName.substring(dotIndex).toLowerCase();

                                fileType = originalFileName.substring(dotIndex + 1).toLowerCase();
                        }

                        String newFileName = UUID.randomUUID() + extension;

                        Path filePath = uploadPath.resolve(newFileName);

                        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

                        String contentType = file.getContentType();

                        if (contentType == null || contentType.isBlank()) {

                                contentType = Files.probeContentType(filePath);
                        }

                        if (contentType == null) {
                                contentType = "application/octet-stream";
                        }

                        Media media = new Media();

                        media.setFileName(originalFileName);
                        media.setUploadFile(newFileName);
                        media.setFilePath("uploads/" + newFileName);
                        media.setMimeType(contentType);
                        media.setFileType(fileType);
                        media.setFileSize((int) file.getSize());
                        SecurityService.getCurrentUserId().ifPresent(media::setUploadedBy);
                        media.setUploadedAt(LocalDateTime.now());

                        Media saveMedia = mediaRepository.save(media);

                        return toDTO(saveMedia);

                } catch (IOException ex) {

                        throw new RuntimeException("Không thể upload file", ex);
                }
        }

        @Override
        public ResponseEntity<Resource> view(long id) {

                Media media = mediaRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy file với id: " + id));

                try {

                        Path uploadPath = getUploadPath();

                        Path filePath = uploadPath.resolve(media.getUploadFile()).normalize();

                        if (!Files.exists(filePath)) {

                                throw new ResourceNotFoundException("File không tồn tại: " + media.getFileName());
                        }

                        Resource resource = new FileSystemResource(filePath);

                        String contentType = media.getMimeType();

                        if (contentType == null || contentType.isBlank()) {

                                contentType = Files.probeContentType(filePath);
                        }

                        if (contentType == null) {

                                contentType = "application/octet-stream";
                        }

                        return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType))
                                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                                        "inline; filename=\"" + media.getFileName() + "\"")
                                        .contentLength(Files.size(filePath))
                                        .body(resource);

                } catch (IOException e) {

                        throw new RuntimeException("Không thể đọc file: " + media.getFileName(), e);
                }
        }

        @Override
        public ResponseEntity<Resource> download(long id) {

                Media media = mediaRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("File " + id + " không tồn tại"));

                try {

                        Path uploadPath = getUploadPath();

                        Path filePath = uploadPath.resolve(media.getUploadFile()).normalize();

                        if (!Files.exists(filePath)) {

                                throw new ResourceNotFoundException("File không tồn tại: " + media.getFileName());
                        }

                        Resource resource = new FileSystemResource(filePath);

                        String contentType = media.getMimeType();

                        if (contentType == null || contentType.isBlank()) {

                                contentType = "application/octet-stream";
                        }

                        return ResponseEntity.ok()
                                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                                        "attachment; filename=\"" + media.getFileName() + "\"")
                                        .contentType(MediaType.parseMediaType(contentType))
                                        .contentLength(Files.size(filePath))
                                        .body(resource);

                } catch (IOException e) {

                        throw new RuntimeException("Không thể tải file", e);
                }
        }

        @Override
        public void delete(long id) {
                Media media = mediaRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("File không tồn tại"));

                if (mediaRepository.existsInPostMedia(id)) {
                        throw new BadRequestException("Ảnh đang được sử dụng trong bài viết");
                }

                try {
                        if (media.getUploadFile() != null && !media.getUploadFile().isBlank()) {
                                Path uploadPath = getUploadPath();
                                Path filePath = uploadPath.resolve(media.getUploadFile()).normalize();
                                Files.deleteIfExists(filePath);
                        }

                        mediaRepository.delete(media);

                } catch (IOException e) {
                        throw new RuntimeException("Không thể xóa file");
                }
        }

        private ResMediaDTO toDTO(Media media) {

                ResMediaDTO response = new ResMediaDTO();
                response.setMediaId(media.getMediaId());
                response.setFileName(media.getFileName());
                response.setFilePath("/api/v1/media/" + media.getMediaId() + "/view");
                response.setMimeType(media.getMimeType());
                response.setFileType(media.getFileType());
                response.setFileSize(media.getFileSize());
                response.setUploadedBy(media.getUploadedBy());
                response.setUploadedAt(media.getUploadedAt());

                return response;
        }
}