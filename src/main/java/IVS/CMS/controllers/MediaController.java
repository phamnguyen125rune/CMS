
package IVS.CMS.controllers;

import java.util.Map;

import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import IVS.CMS.config.PaginationConfig;
import IVS.CMS.services.MediaService;
import IVS.CMS.services.dto.response.ResMediaDTO;

@RestController
@RequestMapping("/api/v1/media")
public class MediaController {
    private final MediaService mediaService;
    private final PaginationConfig paginationConfig;

    public MediaController(MediaService mediaService, PaginationConfig paginationConfig) {
        this.mediaService = mediaService;
        this.paginationConfig = paginationConfig;
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('media', 'VIEW')")
    public ResponseEntity<Map<String, Object>> getMedia(@RequestParam(required = false) String keyword, @RequestParam(required = false, defaultValue = "all") String fileType,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        int safePage = Math.max(page != null ? page : paginationConfig.getDefaultPage(), 1);
        int safeSize = Math.min(Math.max(size != null ? size : paginationConfig.getDefaultSize(), 1),paginationConfig.getMaxSize());

        return ResponseEntity.ok(mediaService.searchAndFilterPaginated(keyword, fileType, safePage, safeSize));
    }

    @PostMapping("/upload")
    @PreAuthorize("@permissionService.hasPermission('media', 'CREATE')")
    public ResponseEntity<ResMediaDTO> upload(@RequestParam("file") MultipartFile file) {
        ResMediaDTO result = mediaService.upload(file);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{mediaId}/view")
    public ResponseEntity<Resource> viewMedia(@PathVariable("mediaId") long mediaId) {
        return mediaService.view(mediaId);
    }

    @GetMapping("/{mediaId}/download")
    @PreAuthorize("@permissionService.hasPermission('media', 'VIEW')")
    public ResponseEntity<Resource> downloadMedia(@PathVariable("mediaId") long mediaId) {
        return mediaService.download(mediaId);
    }

    @DeleteMapping("/{mediaId}")
    @PreAuthorize("@permissionService.hasPermission('media', 'DELETE')")
    public ResponseEntity<Void> deleteMedia(@PathVariable long mediaId) {
        mediaService.delete(mediaId);
        return ResponseEntity.noContent().build();
    }
}
