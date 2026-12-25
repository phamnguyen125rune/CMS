package IVS.CMS.services.impl;

import com.cloudinary.Cloudinary;
import IVS.CMS.config.UploadConfig;
import IVS.CMS.services.error.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class FileUploadServiceImplTest {
    private FileUploadServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FileUploadServiceImpl(mock(Cloudinary.class), mock(UploadConfig.class));
    }

    @Test
    void rejectsNonPdfExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "cv", "resume.docx", "application/pdf", new byte[] { 0x25, 0x50, 0x44, 0x46 });

        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.uploadCv(file));

        assertEquals("Chỉ cho phép upload CV định dạng PDF (.pdf)", exception.getMessage());
    }

    @Test
    void rejectsNonPdfContentType() {
        MockMultipartFile file = new MockMultipartFile(
                "cv", "resume.pdf", "application/msword", new byte[] { 0x25, 0x50, 0x44, 0x46 });

        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.uploadCv(file));

        assertEquals("Chỉ cho phép upload CV định dạng PDF (.pdf)", exception.getMessage());
    }

    @Test
    void rejectsInvalidPdfSignature() {
        MockMultipartFile file = new MockMultipartFile(
                "cv", "resume.pdf", "application/pdf", new byte[] { 0x50, 0x4B, 0x03, 0x04 });

        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.uploadCv(file));

        assertEquals("Chỉ cho phép upload CV định dạng PDF (.pdf)", exception.getMessage());
    }

    @Test
    void acceptsPdfHeaderAfterLeadingWhitespace() {
        byte[] content = new byte[] {
                0x20, 0x0A, 0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37
        };

        assertTrue(CvPdfValidator.containsPdfHeader(content));
    }

    @Test
    void acceptsPdfHeaderAtEndOfFirst1024Bytes() {
        byte[] content = new byte[1024];
        content[1019] = 0x25;
        content[1020] = 0x50;
        content[1021] = 0x44;
        content[1022] = 0x46;
        content[1023] = 0x2D;

        assertTrue(CvPdfValidator.containsPdfHeader(content));
    }
}
