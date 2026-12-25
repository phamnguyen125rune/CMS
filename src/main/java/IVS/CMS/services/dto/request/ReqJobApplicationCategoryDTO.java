package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;

public class ReqJobApplicationCategoryDTO {
    @NotBlank(message = "Tên danh mục không được để trống")
    private String categoryName;
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
}
