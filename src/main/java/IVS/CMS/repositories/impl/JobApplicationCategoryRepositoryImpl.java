package IVS.CMS.repositories.impl;

import IVS.CMS.domain.JobApplicationCategory;
import IVS.CMS.repositories.JobApplicationCategoryRepository;
import IVS.CMS.repositories.rowMapper.JobApplicationCategoryRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class JobApplicationCategoryRepositoryImpl implements JobApplicationCategoryRepository {
    private final JdbcTemplate jdbcTemplate;
    private final JobApplicationCategoryRowMapper rowMapper;
    public JobApplicationCategoryRepositoryImpl(JdbcTemplate jdbcTemplate, JobApplicationCategoryRowMapper rowMapper) { this.jdbcTemplate = jdbcTemplate; this.rowMapper = rowMapper; }
    @Override public JobApplicationCategory save(JobApplicationCategory c) {
        LocalDateTime now = LocalDateTime.now();
        KeyHolder keys = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> { PreparedStatement ps = con.prepareStatement("INSERT INTO job_application_categories (category_name, created_at) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS); ps.setString(1,c.getCategoryName()); ps.setTimestamp(2,Timestamp.valueOf(now)); return ps; }, keys);
        if(keys.getKey()!=null)c.setCategoryId(keys.getKey().longValue());
        c.setCreatedAt(now); return c;
    }
    @Override public JobApplicationCategory update(JobApplicationCategory c) { LocalDateTime now=LocalDateTime.now(); jdbcTemplate.update("UPDATE job_application_categories SET category_name=?, updated_at=? WHERE category_id=?",c.getCategoryName(),Timestamp.valueOf(now),c.getCategoryId()); c.setUpdatedAt(now); return c; }
    @Override public Optional<JobApplicationCategory> findById(Long id) { return jdbcTemplate.query("SELECT * FROM job_application_categories WHERE category_id=?",rowMapper,id).stream().findFirst(); }
    @Override public List<JobApplicationCategory> findAll() { return jdbcTemplate.query("SELECT * FROM job_application_categories ORDER BY created_at DESC",rowMapper); }
    @Override public void deleteById(Long id) { jdbcTemplate.update("DELETE FROM job_application_categories WHERE category_id=?",id); }
    @Override public int deleteByIds(List<Long> ids) { String placeholders=String.join(",",Collections.nCopies(ids.size(),"?")); return jdbcTemplate.update("DELETE FROM job_application_categories WHERE category_id IN ("+placeholders+")",ids.toArray()); }
}
