package IVS.CMS.repositories.rowMapper;

import IVS.CMS.domain.JobApplication;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;
import java.sql.*;

@Component
public class JobApplicationRowMapper implements RowMapper<JobApplication> {
    @Override public JobApplication mapRow(ResultSet rs,int rowNum)throws SQLException{
        JobApplication a=new JobApplication();
        a.setApplicationId(rs.getLong("application_id"));a.setApplicationCode(rs.getString("application_code"));
        a.setFullName(rs.getString("full_name"));a.setEmail(rs.getString("email"));a.setPhoneNumber(rs.getString("phone_number"));
        a.setPosition(rs.getString("position"));a.setPortfolioUrl(rs.getString("portfolio_url"));a.setExpectedSalary(rs.getString("expected_salary"));
        a.setCvUrl(rs.getString("cv_url"));a.setCvFileName(rs.getString("cv_file_name"));a.setNote(rs.getString("note"));
        a.setConsentAccepted(rs.getBoolean("consent_accepted"));a.setStatus(rs.getString("status"));a.setReplyMessage(rs.getString("reply_message"));
        Timestamp created=rs.getTimestamp("created_at");if(created!=null)a.setCreatedAt(created.toLocalDateTime());
        Timestamp updated=rs.getTimestamp("updated_at");if(updated!=null)a.setUpdatedAt(updated.toLocalDateTime());
        return a;
    }
}
