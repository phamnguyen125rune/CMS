package IVS.CMS.services;

import IVS.CMS.services.dto.request.ReqHomeSettingDTO;
import IVS.CMS.services.dto.response.ResHomeSettingDTO;

public interface HomeSettingService {
    ResHomeSettingDTO getSetting();

    ResHomeSettingDTO updateSetting(ReqHomeSettingDTO dto, Long updatedBy);
}
