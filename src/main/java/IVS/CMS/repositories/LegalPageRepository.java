package IVS.CMS.repositories;

import IVS.CMS.domain.LegalPage;
import java.util.Optional;

public interface LegalPageRepository {
    Optional<LegalPage> findPage(String pageKey);

    LegalPage insert(LegalPage page);

    LegalPage update(LegalPage page);
}
