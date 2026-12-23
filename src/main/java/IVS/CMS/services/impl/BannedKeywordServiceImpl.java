package IVS.CMS.services.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.domain.BannedKeyword;
import IVS.CMS.repositories.BannedKeywordRepository;
import IVS.CMS.services.BannedKeywordService;
import IVS.CMS.services.SpamFilterService;
import IVS.CMS.services.error.BadRequestException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BannedKeywordServiceImpl implements BannedKeywordService {

    private final BannedKeywordRepository bannedKeywordRepository;
    private final SpamFilterService spamFilterService;

    @Override
    public List<BannedKeyword> getAll() {
        return bannedKeywordRepository.findAll();
    }

    @Override
    @Transactional
    public void create(String keyword, String matchType, String action) {
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        if (cleanKeyword.isEmpty()) {
            throw new BadRequestException("Từ khóa không được để trống");
        }
        String normalizedMatchType = matchType != null ? matchType.trim().toUpperCase() : "CONTAINS";
        String normalizedAction = action != null ? action.trim().toUpperCase() : "AUTO_SPAM";
        if (!"EXACT".equals(normalizedMatchType) && !"CONTAINS".equals(normalizedMatchType)) {
            throw new BadRequestException("Kiểu khớp không hợp lệ");
        }
        if (!"AUTO_SPAM".equals(normalizedAction)
                && !"BLOCK".equals(normalizedAction)
                && !"MASK".equals(normalizedAction)) {
            throw new BadRequestException("Hành động không hợp lệ");
        }

        BannedKeyword entity = new BannedKeyword();
        entity.setKeyword(cleanKeyword);
        entity.setMatchType(normalizedMatchType);
        entity.setAction(normalizedAction);
        entity.setIsActive(Boolean.TRUE);

        bannedKeywordRepository.save(entity);
        spamFilterService.reloadCache();
    }

    @Override
    @Transactional
    public void toggleActive(long id) {
        bannedKeywordRepository.toggleActive(id);
        spamFilterService.reloadCache();
    }

    @Override
    @Transactional
    public void delete(long id) {
        bannedKeywordRepository.deleteById(id);
        spamFilterService.reloadCache();
    }
}
