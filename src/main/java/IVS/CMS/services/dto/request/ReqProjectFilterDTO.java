package IVS.CMS.services.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqProjectFilterDTO {
    private String search;
    private String category;
    private Boolean isActive;
    private Boolean isFeatured;
}
