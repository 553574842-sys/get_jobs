package com.getjobs.worker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.time.Instant;
import java.util.*;

/** Write ahead of the website action. An uncertain submission never becomes an automatic retry. */
@Service
public class DeliveryAttemptStore {
    public record Attempt(String platform,String jobId,String taskId,String flowId,String material,String title,String company,String url,String phase,String receipt,String updatedAt){}
    private final JdbcTemplate db;private final ObjectMapper json;private final DeliveryTaskStore tasks;
    public DeliveryAttemptStore(DataSource source,ObjectMapper json,DeliveryTaskStore tasks){db=new JdbcTemplate(source);this.json=json;this.tasks=tasks;}
    @PostConstruct public void initialize(){db.execute("CREATE TABLE IF NOT EXISTS delivery_attempts(platform TEXT NOT NULL,job_id TEXT NOT NULL,task_id TEXT,flow_id TEXT,material_json TEXT,title TEXT NOT NULL,company TEXT NOT NULL,url TEXT NOT NULL,phase TEXT NOT NULL,receipt TEXT NOT NULL,updated_at TEXT NOT NULL,PRIMARY KEY(platform,job_id))");
        db.update("UPDATE delivery_attempts SET phase='needs_review',receipt='程序重启前操作结果未确认，保留检查点并跳过重发',updated_at=? WHERE phase='submitting'",Instant.now().toString());
    }
    public synchronized boolean begin(String platform,String jobId,String title,String company,String url){
        if(jobId==null||jobId.isBlank())throw new IllegalArgumentException("岗位编号不能为空。");
        if(graduationExclusion(platform,title)!=null)return false;
        if(!db.queryForList("SELECT phase FROM delivery_attempts WHERE platform=? AND job_id=?",String.class,platform,jobId).isEmpty())return false;
        var task=tasks.latest(platform);String taskId=task==null?null:task.id(),flowId=null,material=null;
        for(String record:db.queryForList("SELECT value_json FROM one_click_flows WHERE stage='running' ORDER BY updated_at DESC",String.class))try{
            var flow=json.readTree(record);for(var p:flow.path("platforms"))if(p.path("platform").asText().equals(platform)&&Objects.equals(p.path("deliveryTask").asText(null),taskId)){
                flowId=flow.path("id").asText();var bound=new LinkedHashMap<String,Object>();bound.put("profileId",flow.path("profileId").asText());bound.put("profileRevision",flow.path("profileRevision").asInt());bound.put("criteriaRevision",flow.path("criteriaRevision").asInt());bound.put("onlineResume",p.path("material"));
                if(!db.queryForList("SELECT name FROM sqlite_master WHERE type='table' AND name='one_click_attachments'",String.class).isEmpty()){
                    var files=db.queryForList("SELECT artifact_id,sha256,filename,status FROM one_click_attachments WHERE flow_id=? AND platform=?",flowId,platform);
                    if(files.size()==1)bound.put("attachment",files.getFirst());
                }
                material=json.writeValueAsString(bound);break;
            }
        }catch(java.io.IOException e){throw new IllegalStateException("投递材料绑定无法读取",e);}
        db.update("INSERT INTO delivery_attempts VALUES(?,?,?,?,?,?,?,?,?,?,?)",platform,jobId,taskId,flowId,material,title,company,url,"submitting","操作前检查点",Instant.now().toString());return true;
    }
    public boolean seen(String platform,String jobId){return jobId!=null&&!db.queryForList("SELECT phase FROM delivery_attempts WHERE platform=? AND job_id=?",String.class,platform,jobId).isEmpty();}
    public String graduationExclusion(String platform,String title){
        if(title==null||title.matches(".*(?:往届|不限届|届别不限).*"))return null;
        var matcher=java.util.regex.Pattern.compile("(?<!\\d)(20\\d{2})\\s*届").matcher(title);
        var requested=new HashSet<Integer>();while(matcher.find())requested.add(Integer.parseInt(matcher.group(1)));
        if(requested.isEmpty())return null;
        for(String record:db.queryForList("SELECT value_json FROM one_click_flows WHERE stage='running' ORDER BY updated_at DESC",String.class))try{
            var flow=json.readTree(record);for(var p:flow.path("platforms"))if(p.path("platform").asText().equals(platform)){
                var years=new ArrayList<Integer>();
                for(var item:p.path("material").path("entries"))if(item.path("entry").path("kind").asText().equals("EDUCATION")){
                    String end=item.path("entry").path("end").asText();if(!end.matches("20\\d{2}(?:-\\d{2})?"))return null;years.add(Integer.parseInt(end.substring(0,4)));
                }
                if(!years.isEmpty()&&!requested.contains(Collections.max(years)))return "岗位限定"+requested+"届，已绑定简历的最高学历毕业年份为"+Collections.max(years);
                return null;
            }
        }catch(java.io.IOException e){throw new IllegalStateException("毕业届别核对失败",e);}
        return null;
    }
    public void confirmed(String platform,String jobId,String receipt){db.update("UPDATE delivery_attempts SET phase='confirmed',receipt=?,updated_at=? WHERE platform=? AND job_id=?",receipt,Instant.now().toString(),platform,jobId);}
    public synchronized boolean reconcileExisting(String platform,String jobId,String receipt){
        var records=db.queryForList("SELECT task_id,phase FROM delivery_attempts WHERE platform=? AND job_id=?",platform,jobId);
        if(records.isEmpty()||records.getFirst().get("phase").equals("confirmed"))return false;
        var current=tasks.latest(platform);boolean sameTask=current!=null&&Objects.equals(current.id(),records.getFirst().get("task_id"));
        confirmed(platform,jobId,receipt);return sameTask;
    }
    public void uncertain(String platform,String jobId,String detail){db.update("UPDATE delivery_attempts SET phase='needs_review',receipt=?,updated_at=? WHERE platform=? AND job_id=? AND phase='submitting'",detail,Instant.now().toString(),platform,jobId);}
    public List<Attempt> list(){return db.query("SELECT * FROM delivery_attempts ORDER BY updated_at DESC LIMIT 200",(r,n)->new Attempt(r.getString("platform"),r.getString("job_id"),r.getString("task_id"),r.getString("flow_id"),r.getString("material_json"),r.getString("title"),r.getString("company"),r.getString("url"),r.getString("phase"),r.getString("receipt"),r.getString("updated_at")));}
}
