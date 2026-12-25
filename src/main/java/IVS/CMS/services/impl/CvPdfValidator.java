package IVS.CMS.services.impl;

final class CvPdfValidator {
    private static final byte[] PDF_HEADER = { 0x25, 0x50, 0x44, 0x46, 0x2D };
    private static final int HEADER_SEARCH_BYTES = 1024;

    private CvPdfValidator() {
    }

    static boolean containsPdfHeader(byte[] content) {
        if (content == null) return false;
        int searchLimit = Math.min(content.length, HEADER_SEARCH_BYTES);
        for (int offset = 0; offset <= searchLimit - PDF_HEADER.length; offset++) {
            boolean matches = true;
            for (int index = 0; index < PDF_HEADER.length; index++) {
                if (content[offset + index] != PDF_HEADER[index]) {
                    matches = false;
                    break;
                }
            }
            if (matches) return true;
        }
        return false;
    }
}
