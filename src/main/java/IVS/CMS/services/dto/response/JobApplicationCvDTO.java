package IVS.CMS.services.dto.response;

public class JobApplicationCvDTO {
    private final byte[] content;
    private final String fileName;

    public JobApplicationCvDTO(byte[] content, String fileName) {
        this.content = content;
        this.fileName = fileName;
    }

    public byte[] getContent() {
        return content;
    }

    public String getFileName() {
        return fileName;
    }
}
