package IVS.CMS.repositories;

import java.util.List;

import IVS.CMS.domain.BannedKeyword;

public interface BannedKeywordRepository {
    void ensureTableExists();

    List<BannedKeyword> findAll();

    List<BannedKeyword> findAllActive();

    void save(BannedKeyword bannedKeyword);

    void toggleActive(long id);

    void deleteById(long id);
}
