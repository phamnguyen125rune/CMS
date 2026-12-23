package IVS.CMS.services;

import java.util.List;

import IVS.CMS.domain.BannedKeyword;

public interface BannedKeywordService {
    List<BannedKeyword> getAll();

    void create(String keyword, String matchType, String action);

    void toggleActive(long id);

    void delete(long id);
}
