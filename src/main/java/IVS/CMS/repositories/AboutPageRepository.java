package IVS.CMS.repositories;

import IVS.CMS.domain.AboutPage;

import java.util.Optional;

public interface AboutPageRepository {

    Optional<AboutPage> findFirst();

    AboutPage save(AboutPage page);

    AboutPage update(AboutPage page);
}
