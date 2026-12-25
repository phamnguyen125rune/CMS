package IVS.CMS.repositories;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import IVS.CMS.domain.Media;

@Repository
public interface MediaRepository  {
    Media save(Media Media);

    Optional<Media> findById(long mediaId);

    List<Media> findAll();

    List<Media> searchAndFilter(String keyword, String fileType);

    List<Media> searchAndFilter(String keyword, String fileType, int page, int size);

    long countSearchAndFilter(String keyword, String fileType);
    
    boolean existsInPostMedia(long mediaId);

    long count();

    void delete(Media Media);
}
