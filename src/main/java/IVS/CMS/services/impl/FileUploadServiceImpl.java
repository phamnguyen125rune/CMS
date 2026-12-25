package IVS.CMS.services.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import IVS.CMS.config.UploadConfig;
import IVS.CMS.services.FileUploadService;
import IVS.CMS.services.error.BadRequestException;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileUploadServiceImpl implements FileUploadService {

    @Value("${cloudinary.avatar-folder:}")
    private String avatarFolder;

    @Value("${cloudinary.reply-folder:contact-replies}")
    private String replyFolder;

    private final Cloudinary cloudinary;
    private final UploadConfig uploadConfig;

    public FileUploadServiceImpl(Cloudinary cloudinary, UploadConfig uploadConfig) {
        this.cloudinary = cloudinary;
        this.uploadConfig = uploadConfig;
    }

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/gif",
            "image/webp");
    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = Set.of(
            ".jpg",
            ".jpeg",
            ".png",
            ".gif",
            ".webp");

    @Override
    public String uploadAvatar(MultipartFile file) {
        return uploadImage(file, avatarFolder);
    }

    @Override
    public String uploadReplyImage(MultipartFile file) {
        return uploadImage(file, replyFolder);
    }

    @Override
    public String uploadCv(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Vui lòng chọn file CV");
        if (file.getSize() > 5 * 1024 * 1024) throw new BadRequestException("Dung lượng CV không được vượt quá 5MB");
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || !"application/pdf".equalsIgnoreCase(file.getContentType())) {
            throw new BadRequestException("Chỉ cho phép upload CV định dạng PDF (.pdf)");
        }
        try {
            byte[] content = file.getBytes();
            if (!CvPdfValidator.containsPdfHeader(content)) {
                throw new BadRequestException("Chỉ cho phép upload CV định dạng PDF (.pdf)");
            }
            String publicId = UUID.randomUUID().toString();
            Map<?, ?> result = cloudinary.uploader().upload(content, ObjectUtils.asMap(
                    "folder", "job-cvs",
                    "public_id", publicId,
                    "resource_type", "raw"));
            Object secureUrl = result.get("secure_url");
            if (secureUrl == null) throw new BadRequestException("Không nhận được URL CV từ Cloudinary");
            return secureUrl.toString();
        } catch (IOException e) {
            throw new BadRequestException("Lỗi upload CV: " + e.getMessage());
        }
    }

    private String uploadImage(MultipartFile file, String folder) {
        validateFile(file);

        try {
            String publicId = UUID.randomUUID().toString();

            Map<?, ?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "folder", folder,
                            "public_id", publicId,
                            "resource_type", "image"));

            Object secureUrl = uploadResult.get("secure_url");
            if (secureUrl == null || secureUrl.toString().isBlank()) {
                throw new BadRequestException("Không nhận được URL ảnh từ Cloudinary");
            }

            return secureUrl.toString();
        } catch (IOException e) {
            throw new BadRequestException("Lỗi khi upload file lên Cloudinary: " + e.getMessage());
        }
    }

    @Override
    public void deleteAvatar(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return;
        }

        if (!filePath.startsWith("http")) {
            return;
        }

        try {
            String publicId = extractCloudinaryPublicId(filePath);
            if (publicId != null && !publicId.isBlank()) {
                cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "image"));
            }
        } catch (IOException e) {
            throw new BadRequestException("Lỗi khi xóa file trên Cloudinary: " + e.getMessage());
        }
    }

    private String extractCloudinaryPublicId(String url) {

        int uploadIndex = url.indexOf("/upload/");
        if (uploadIndex < 0) {
            return null;
        }

        String pathAfterUpload = url.substring(uploadIndex + "/upload/".length());
        int queryIndex = pathAfterUpload.indexOf('?');
        if (queryIndex >= 0) {
            pathAfterUpload = pathAfterUpload.substring(0, queryIndex);
        }

        pathAfterUpload = pathAfterUpload.replaceFirst("^v\\d+/", "");

        int lastDot = pathAfterUpload.lastIndexOf('.');
        if (lastDot > 0) {
            pathAfterUpload = pathAfterUpload.substring(0, lastDot);
        }

        return pathAfterUpload;
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File không được để trống");
        }

        long maxSizeBytes = uploadConfig.getAvatarMaxFileSizeBytes();
        if (file.getSize() > maxSizeBytes) {
            throw new BadRequestException("File quá lớn. Giới hạn: " + (maxSizeBytes / (1024 * 1024)) + "MB");
        }

        if (!isAllowedImageType(file.getContentType())) {
            throw new BadRequestException("Loại file không hỗ trợ. Chỉ hỗ trợ: JPEG, PNG, GIF, WebP");
        }

        String extension = getSafeExtension(file.getOriginalFilename());
        if (!ALLOWED_IMAGE_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Đuôi file không hợp lệ. Chỉ hỗ trợ: jpg, jpeg, png, gif, webp");
        }
    }

    private String getSafeExtension(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new BadRequestException("Tên file không hợp lệ");
        }

        String safeName = Paths.get(originalFileName).getFileName().toString();
        int dotIndex = safeName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == safeName.length() - 1) {
            throw new BadRequestException("File phải có phần mở rộng hợp lệ");
        }

        return safeName.substring(dotIndex).toLowerCase(Locale.ROOT);
    }

    private boolean isAllowedImageType(String contentType) {
        return contentType != null && ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase(Locale.ROOT));
    }
}