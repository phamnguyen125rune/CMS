package IVS.CMS.services;

import IVS.CMS.services.dto.request.ReqPostCreateDTO;
import IVS.CMS.services.dto.request.ReqPostFilterDTO;
import IVS.CMS.services.dto.request.ReqPostStatusDTO;
import IVS.CMS.services.dto.request.ReqPostUpdateDTO;
import IVS.CMS.services.dto.response.ResPostDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;

public interface PostService {
    ResPostDTO createPost(ReqPostCreateDTO req);

    ResPostDTO updatePost(long id, ReqPostUpdateDTO req);

    ResPostDTO getPostById(long id);

    ResultPaginationDTO getAllPosts(ReqPostFilterDTO filter, int page, int pageSize);

    ResultPaginationDTO getPublicPosts(ReqPostFilterDTO filter, int page, int pageSize);

    void deletePosts(java.util.List<Long> ids);

    void changeStatuses(ReqPostStatusDTO req);

    void updateAllowComments(long id, boolean allowComments);

    ResPostDTO getPostBySlug(String slug);

    ResPostDTO getPublicPostBySlug(String slug);
}