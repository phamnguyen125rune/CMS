package IVS.CMS.repositories;

import IVS.CMS.domain.HomeSetting;

import java.util.Optional;

public interface HomeSettingRepository {
    Optional<HomeSetting> find();

    HomeSetting saveOrUpdate(HomeSetting setting);
}
