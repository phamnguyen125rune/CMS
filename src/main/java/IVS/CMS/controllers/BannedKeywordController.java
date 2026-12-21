package IVS.CMS.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import IVS.CMS.domain.BannedKeyword;
import IVS.CMS.services.BannedKeywordService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/banned-keywords")
@RequiredArgsConstructor
public class BannedKeywordController {

    private final BannedKeywordService bannedKeywordService;

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE') or @permissionService.hasPermission('post-review', 'VIEW')")
    public ResponseEntity<List<BannedKeyword>> getAll() {
        return ResponseEntity.ok(bannedKeywordService.getAll());
    }

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> create(@RequestBody Map<String, String> body) {
        bannedKeywordService.create(
                body.get("keyword"),
                body.getOrDefault("matchType", "CONTAINS"),
                body.getOrDefault("action", "AUTO_SPAM"));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PatchMapping("/{id}/toggle")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> toggle(@PathVariable("id") long id) {
        bannedKeywordService.toggleActive(id);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        bannedKeywordService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
