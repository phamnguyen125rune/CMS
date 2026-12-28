package IVS.CMS.repositories;

import java.util.List;
import java.util.Optional;

import IVS.CMS.domain.MediaDelete;

public interface MediaDeleteRepository {

    MediaDelete save(MediaDelete mediaDelete);

    Optional<MediaDelete> findById(long deleteId);

    List<MediaDelete> findPending(int limit);

    boolean claim(long deleteId);

    void markCompleted(long deleteId);

    void markFailed(long deleteId, String errorMessage);

    void retry(long deleteId, String errorMessage);
}