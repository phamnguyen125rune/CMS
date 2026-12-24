package IVS.CMS.services;

import IVS.CMS.domain.LegalPage;
import IVS.CMS.services.dto.request.ReqUpdateLegalPageDTO;

public interface LegalPageService {
    LegalPage getPage(String pageKey);

    LegalPage savePage(String pageKey, ReqUpdateLegalPageDTO request, Long userId);
}
