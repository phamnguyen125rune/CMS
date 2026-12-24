package IVS.CMS.services.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqProjectStatusDTO {
    private Boolean isActive;
    private Boolean isFeatured;
    private Integer displayOrder;
}
