package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class ReqCreateJobApplicationDTO {
    @NotBlank private String fullName;
    @NotBlank @Email private String email;
    @NotBlank @Pattern(regexp="^[0-9]{9,11}$") private String phoneNumber;
    @NotBlank private String position;
    private String portfolioUrl;
    private String expectedSalary;
    private String note;
    private Boolean consentAccepted;
    public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public String getPhoneNumber(){return phoneNumber;} public void setPhoneNumber(String v){phoneNumber=v;}
    public String getPosition(){return position;} public void setPosition(String v){position=v;}
    public String getPortfolioUrl(){return portfolioUrl;} public void setPortfolioUrl(String v){portfolioUrl=v;}
    public String getExpectedSalary(){return expectedSalary;} public void setExpectedSalary(String v){expectedSalary=v;}
    public String getNote(){return note;} public void setNote(String v){note=v;}
    public Boolean getConsentAccepted(){return consentAccepted;} public void setConsentAccepted(Boolean v){consentAccepted=v;}
}
