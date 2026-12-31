package IVS.CMS.repositories.impl;

import IVS.CMS.domain.JobApplication;
import IVS.CMS.repositories.JobApplicationRepository;
import IVS.CMS.repositories.rowMapper.JobApplicationRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

@Repository
public class JobApplicationRepositoryImpl implements JobApplicationRepository {
    private final JdbcTemplate jdbc; private final JobApplicationRowMapper mapper;
    public JobApplicationRepositoryImpl(JdbcTemplate jdbc,JobApplicationRowMapper mapper){this.jdbc=jdbc;this.mapper=mapper;}
    @Override public JobApplication save(JobApplication a){
        String code=a.getApplicationCode()!=null?a.getApplicationCode(): "APP-"+UUID.randomUUID().toString().substring(0,8).toUpperCase();
        LocalDateTime now=LocalDateTime.now();KeyHolder keys=new GeneratedKeyHolder();
        jdbc.update(con->{PreparedStatement ps=con.prepareStatement("INSERT INTO job_applications(application_code,full_name,email,phone_number,position,portfolio_url,expected_salary,cv_url,cv_file_name,note,consent_accepted,status,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setString(1,code);ps.setString(2,a.getFullName());ps.setString(3,a.getEmail());ps.setString(4,a.getPhoneNumber());ps.setString(5,a.getPosition());ps.setString(6,a.getPortfolioUrl());ps.setString(7,a.getExpectedSalary());ps.setString(8,a.getCvUrl());ps.setString(9,a.getCvFileName());ps.setString(10,a.getNote());ps.setBoolean(11,a.isConsentAccepted());ps.setString(12,a.getStatus()==null?"new":a.getStatus());ps.setTimestamp(13,Timestamp.valueOf(now));return ps;},keys);
        if(keys.getKey()!=null)a.setApplicationId(keys.getKey().longValue());a.setApplicationCode(code);a.setCreatedAt(now);return a;
    }
    @Override public Optional<JobApplication> findById(Long id){return jdbc.query("SELECT * FROM job_applications WHERE application_id=?",mapper,id).stream().findFirst();}
    private void addFilters(StringBuilder sql,List<Object> p,String search,String status,String position,String fromDate,String toDate){
        if(search!=null&&!search.isBlank()){String s="%"+search.trim().toLowerCase()+"%";sql.append(" AND (LOWER(full_name) LIKE ? OR LOWER(email) LIKE ? OR LOWER(phone_number) LIKE ? OR LOWER(application_code) LIKE ?)");p.add(s);p.add(s);p.add(s);p.add(s);}
        if(status!=null&&!status.equalsIgnoreCase("ALL")){sql.append(" AND status=?");p.add(status.toLowerCase());}
        if(position!=null&&!position.isBlank()){sql.append(" AND position=?");p.add(position);}
        if(fromDate!=null&&!fromDate.isBlank()){sql.append(" AND created_at>=?");p.add(Timestamp.valueOf(fromDate+" 00:00:00"));}
        if(toDate!=null&&!toDate.isBlank()){sql.append(" AND created_at<=?");p.add(Timestamp.valueOf(toDate+" 23:59:59"));}
    }
    @Override public List<JobApplication> findAll(String search,String status,String position,String fromDate,String toDate,int page,int size){StringBuilder sql=new StringBuilder("SELECT * FROM job_applications WHERE 1=1");List<Object>p=new ArrayList<>();addFilters(sql,p,search,status,position,fromDate,toDate);sql.append(" ORDER BY created_at DESC LIMIT ? OFFSET ?");p.add(size);p.add((page-1)*size);return jdbc.query(sql.toString(),mapper,p.toArray());}
    @Override public long count(String search,String status,String position,String fromDate,String toDate){StringBuilder sql=new StringBuilder("SELECT COUNT(*) FROM job_applications WHERE 1=1");List<Object>p=new ArrayList<>();addFilters(sql,p,search,status,position,fromDate,toDate);Long n=jdbc.queryForObject(sql.toString(),Long.class,p.toArray());return n==null?0:n;}
    @Override public void updateStatus(Long id,String status,String replyMessage){jdbc.update("UPDATE job_applications SET status=?, reply_message=?, updated_at=? WHERE application_id=?",status,replyMessage,Timestamp.valueOf(LocalDateTime.now()),id);}
    @Override public void deleteById(Long id){jdbc.update("DELETE FROM job_applications WHERE application_id=?",id);}
    @Override public int updateStatusByIds(List<Long> ids,String status,String replyMessage){String placeholders=String.join(",",Collections.nCopies(ids.size(),"?"));List<Object>params=new ArrayList<>();params.add(status);params.add(replyMessage);params.add(Timestamp.valueOf(LocalDateTime.now()));params.addAll(ids);return jdbc.update("UPDATE job_applications SET status=?, reply_message=?, updated_at=? WHERE application_id IN ("+placeholders+")",params.toArray());}
    @Override public int deleteByIds(List<Long> ids){String placeholders=String.join(",",Collections.nCopies(ids.size(),"?"));return jdbc.update("DELETE FROM job_applications WHERE application_id IN ("+placeholders+")",ids.toArray());}
}
