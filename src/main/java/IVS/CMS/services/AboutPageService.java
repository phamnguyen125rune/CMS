package IVS.CMS.services;

import IVS.CMS.domain.AboutPage;
import IVS.CMS.services.dto.request.ReqUpdateAboutPageDTO;

public interface AboutPageService {

    AboutPage getAboutPage(boolean publicOnly);

    AboutPage saveOrUpdate(ReqUpdateAboutPageDTO dto, Long userId);
}
