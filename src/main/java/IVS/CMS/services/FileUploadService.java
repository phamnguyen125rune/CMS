package IVS.CMS.services;

import org.springframework.web.multipart.MultipartFile;

public interface FileUploadService {
    String uploadAvatar(MultipartFile file);

    String uploadReplyImage(MultipartFile file);

    void deleteAvatar(String filePath);

    String uploadCv(MultipartFile file);
}