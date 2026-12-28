package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqPostAllowCommentsDTO {
    @NotNull(message = "Trường 'allowComments' không được để trống")
    private Boolean allowComments;
}
