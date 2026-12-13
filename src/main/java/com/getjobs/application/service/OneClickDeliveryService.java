package com.getjobs.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.getjobs.application.service.OnlineExperienceService.*;
import com.getjobs.worker.service.*;
import jakarta.annotation.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

/** Durable parent flow. Website synchronization precedes conditions and material-bound delivery. */
@Service
public class OneClickDeliveryService {
    /** The unified one-click flow is currently verified for BOSS and 51job only. */
    static final Set<String> FLOW_PLATFORMS = Set.of("boss","51job");
    public record PlatformFlow(String platform,String phase,String message,String syncTask,Snapshot material,String deliveryTask,int confirmed) {}
    public record Flow(String id,String profileId,int profileRevision,String stage,int criteriaRevision,List<PlatformFlow> platforms,String createdAt,String updatedAt) {}
    private final JdbcTemplate db;private final ObjectMapper json;private final ResumeProfileService profiles;
    private final OnlineExperienceService online;private final OnlineExperienceBatchService batches;
    private final JobSearchPreferencesService preferences;private final ObjectProvider<JobPlatformService> workers;
    private final ScheduledExecutorService loop=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"one-click-flow");t.setDaemon(true);return t;});
    private final ExecutorService deliveries=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"one-click-delivery");t.setDaemon(true);return t;});
    private volatile boolean closing;
    @org.springframework.beans.factory.annotation.Autowired(required=false) private OneClickAttachmentService attachments;
    public OneClickDeliveryService(DataSource source,ObjectMapper json,ResumeProfileService profiles,OnlineExperienceService online,
            OnlineExperienceBatchService batches,JobSearchPreferencesService preferences,ObjectProvider<JobPlatformService> workers){
        db=new JdbcTemplate(source);this.json=json;this.profiles=profiles;this.online=online;this.batches=batches;this.preferences=preferences;this.workers=workers;
    }
    @PostConstruct public void initialize(){
        db.execute("CREATE TABLE IF NOT EXISTS one_click_flows(id TEXT PRIMARY KEY,profile_id TEXT NOT NULL,stage TEXT NOT NULL,value_json TEXT NOT NULL,updated_at TEXT NOT NULL)");
        // Recovery follows saved platform tasks; this loop never starts a new application on recovery.
        loop.scheduleWithFixedDelay(()->{if(!closing)try{for(Flow f:list())if(Set.of("syncing","running").contains(f.stage()))advance(f.id());}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("一键流程核对失败",e);}},1,2,TimeUnit.SECONDS);
    }
    public List<Flow> list(){return db.queryForList("SELECT value_json FROM one_click_flows ORDER BY updated_at DESC LIMIT 30",String.class).stream().map(this::decode).toList();}
    public Flow get(String id){return db.queryForList("SELECT value_json FROM one_click_flows WHERE id=?",String.class,id).stream().map(this::decode).findFirst().orElseThrow(()->new IllegalArgumentException("一键投递流程不存在。"));}
    public synchronized Flow create(String profileId,int revision,List<String> selected){
        var p=profiles.requireCurrent(profileId,revision);
        if(selected==null||selected.isEmpty()||new HashSet<>(selected).size()!=selected.size())throw new IllegalArgumentException("请选择投递平台。");
        if(!FLOW_PLATFORMS.containsAll(selected))throw new IllegalArgumentException("一键投递当前支持 Boss直聘 和 51job；猎聘、智联请使用平台工具单独投递。");
        if(p.items().size()>20)throw new IllegalArgumentException("整份同步当前支持最多 20 条经历。");
        var same=list().stream().filter(f->f.profileId().equals(profileId)&&f.profileRevision()==revision&&!f.stage().equals("stopped")
                &&new HashSet<>(f.platforms().stream().map(PlatformFlow::platform).toList()).equals(new HashSet<>(selected))).findFirst();
        if(same.isPresent())return same.get();
        if(workers.orderedStream().anyMatch(w->selected.contains(w.getPlatformName())&&w.isRunning()))throw new IllegalStateException("选定平台正在投递，请先停止后再更换简历。");
        String now=Instant.now().toString();Flow f=new Flow(UUID.randomUUID().toString(),profileId,revision,"syncing",0,
                selected.stream().map(s->new PlatformFlow(s,"pending","等待核对在线简历",null,null,null,0)).toList(),now,now);
        save(f);return f;
    }
    private void save(Flow f){db.update("INSERT INTO one_click_flows VALUES(?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET stage=excluded.stage,value_json=excluded.value_json,updated_at=excluded.updated_at",f.id(),f.profileId(),f.stage(),encode(f),f.updatedAt());}
    private Flow replace(Flow f,String stage,int criteria,List<PlatformFlow> parts){var next=new Flow(f.id(),f.profileId(),f.profileRevision(),stage,criteria,List.copyOf(parts),f.createdAt(),Instant.now().toString());save(next);return next;}
    private synchronized void advance(String id){
        Flow f=get(id);var parts=new ArrayList<>(f.platforms());
        try{profiles.requireCurrent(f.profileId(),f.profileRevision());}catch(RuntimeException e){replace(f,"needs_review",f.criteriaRevision(),parts.stream().map(p->new PlatformFlow(p.platform(),"needs_review","源简历已更新，请重新同步",p.syncTask(),p.material(),p.deliveryTask(),p.confirmed())).toList());stopWorkers(f);return;}
        if(f.stage().equals("syncing")){
            // One platform preview per turn; existing batches retain their own per-item checkpoints.
            for(int i=0;i<parts.size();i++){
                var p=parts.get(i);
                if(p.phase().equals("pending")){
                    try{
                        var profile=profiles.requireCurrent(f.profileId(),f.profileRevision());
                        var active=batches.matchingActive(p.platform(),profile.id(),profile.revision(),profile.items().size());
                        if(active!=null){parts.set(i,new PlatformFlow(p.platform(),"syncing",active.message(),active.id(),null,null,0));replace(f,"syncing",0,parts);return;}
                        batches.ensureAvailable(p.platform());
                        var preview=online.preview(p.platform(),profile.items().stream().map(r->new Input(r.entry(),null,false,r.source())).toList());
                        if(!preview.status().equals("ready"))parts.set(i,new PlatformFlow(p.platform(),preview.status(),preview.message(),null,null,null,0));
                        else if(preview.changes().stream().allMatch(c->c.action()==Action.BLOCKED))parts.set(i,new PlatformFlow(p.platform(),"needs_input",preview.changes().stream().map(Change::message).distinct().reduce((a,b)->a+"；"+b).orElse("待补充"),null,null,null,0));
                        else{var task=batches.create(preview.token());parts.set(i,new PlatformFlow(p.platform(),"syncing",task.message(),task.id(),null,null,0));}
                    }catch(RuntimeException e){parts.set(i,new PlatformFlow(p.platform(),"needs_input",message(e),null,null,null,0));}
                    replace(f,"syncing",0,parts);return;
                }
                if(p.phase().equals("syncing")){
                    var task=batches.get(p.syncTask());
                    if(task.status().equals("completed")){
                        var proof=batches.verifiedSelection(p.syncTask());
                        String notes=proof.changes().stream().map(Change::message).filter(Objects::nonNull).filter(s->s.contains("共用工作栏目")).distinct().reduce((a,b)->a+"；"+b).orElse("");
                        parts.set(i,new PlatformFlow(p.platform(),"synced","四类经历已核对："+(task.verified()+task.unchanged())+" / "+task.total()+(notes.isEmpty()?"":"；"+notes),p.syncTask(),proof.snapshot(),null,0));
                    }
                    else if(Set.of("completed_with_issues","needs_input","needs_review","waiting_verification","paused","cancelled").contains(task.status()))parts.set(i,new PlatformFlow(p.platform(),"needs_input",task.message()+"；"+task.items().stream().filter(x->!Set.of("verified","unchanged").contains(x.status())).map(x->x.name()+"："+x.message()).reduce((a,b)->a+"；"+b).orElse(""),p.syncTask(),null,null,0));
                }
            }
            replace(f,parts.stream().anyMatch(p->Set.of("pending","syncing").contains(p.phase()))?"syncing":"conditions",0,parts);
        }else if(f.stage().equals("running")){
            for(int i=0;i<parts.size();i++){
                var p=parts.get(i);if(p.deliveryTask()==null)continue;var state=worker(p.platform()).getStatus();
                if(!Objects.equals(p.deliveryTask(),state.get("taskId"))){parts.set(i,new PlatformFlow(p.platform(),"needs_review","平台任务已更换，请核对原批次",p.syncTask(),p.material(),p.deliveryTask(),p.confirmed()));continue;}
                parts.set(i,new PlatformFlow(p.platform(),String.valueOf(state.get("phase")),String.valueOf(state.get("message")),p.syncTask(),p.material(),p.deliveryTask(),((Number)state.getOrDefault("confirmedThisRun",0)).intValue()));
            }
            replace(f,"running",f.criteriaRevision(),parts);
        }
    }
    public synchronized Flow retry(String id){Flow f=get(id);profiles.requireCurrent(f.profileId(),f.profileRevision());
        if(f.platforms().stream().anyMatch(p->p.deliveryTask()!=null&&worker(p.platform()).isRunning()))throw new IllegalStateException("请先停止投递后再同步。");
        List<PlatformFlow> parts=f.platforms().stream().map(p->{
            if(p.syncTask()!=null){var task=batches.get(p.syncTask());if(!Set.of("completed","completed_with_issues","cancelled").contains(task.status())){batches.command(task.id(),"resume");return new PlatformFlow(p.platform(),"syncing","继续原填写批次",p.syncTask(),null,null,0);}}
            return new PlatformFlow(p.platform(),"pending","重新核对网站",null,null,null,0);
        }).toList();return replace(f,"syncing",0,parts);
    }
    public synchronized Flow conditions(String id,JobSearchCriteria criteria){Flow f=get(id);profiles.requireCurrent(f.profileId(),f.profileRevision());
        if(!Set.of("conditions","ready").contains(f.stage()))throw new IllegalStateException("请先完成在线简历核对，再填写求职条件。");
        if(criteria==null||!FLOW_PLATFORMS.containsAll(criteria.platforms()))throw new IllegalArgumentException("一键投递当前支持 Boss直聘 和 51job；猎聘、智联请使用平台工具单独投递。");
        if(criteria.keywords().size()!=1)throw new IllegalArgumentException("一键投递当前需要一个具体岗位关键词。");
        var ready=f.platforms().stream().filter(p->p.phase().equals("synced")).map(PlatformFlow::platform).toList();
        if(!ready.containsAll(criteria.platforms()))throw new IllegalStateException("选定平台尚未完成整份简历同步。");
        for(String platform:criteria.platforms()){
            var material=f.platforms().stream().filter(p->p.platform().equals(platform)).findFirst().orElseThrow().material();
            if(material==null||!OnlineExperienceService.sameSnapshot(material,online.snapshot(platform)))throw new IllegalStateException("网站账号或简历已变化，请重新同步。");
            online.syncIntention(platform,criteria);
        }
        var saved=preferences.save(preferences.current().revision(),criteria);var applied=preferences.apply(saved.revision(),criteria.platforms());
        return replace(f,"ready",applied.revision(),f.platforms());
    }
    public synchronized Flow start(String id){Flow f=get(id);if(f.stage().equals("running"))return f;
        profiles.requireCurrent(f.profileId(),f.profileRevision());var criteria=preferences.current();
        if(criteria==null||criteria.criteria()==null||!FLOW_PLATFORMS.containsAll(criteria.criteria().platforms()))throw new IllegalStateException("统一求职条件包含不支持一键投递的平台，请重新保存条件。");
        if(!f.stage().equals("ready")||criteria.revision()!=f.criteriaRevision()||!criteria.appliedPlatforms().containsAll(criteria.criteria().platforms()))throw new IllegalStateException("请核对并保存本批求职条件。");
        var parts=new ArrayList<>(f.platforms());
        for(String platform:criteria.criteria().platforms()){
            int index=java.util.stream.IntStream.range(0,parts.size()).filter(i->parts.get(i).platform().equals(platform)).findFirst().orElseThrow();var p=parts.get(index);
            if(!p.phase().equals("synced")||p.material()==null)throw new IllegalStateException("该平台未完成材料绑定。");
            if(!OnlineExperienceService.sameSnapshot(p.material(),online.snapshot(platform)))throw new IllegalStateException("网站简历或账号已变化，请重新同步："+platform);
            var service=worker(platform);if(service.isRunning())throw new IllegalStateException("该平台已有任务，请先核对已有任务。");
            var state=service.getStatus();if(!Boolean.TRUE.equals(state.get("isLoggedIn"))||Set.of("blocked","review","submitting").contains(state.get("phase")))throw new IllegalStateException("该平台等待登录或申请结果核对："+platform);
            if(platform.equals("51job")&&attachments!=null){
                attachments.ensure(f.id(),profiles.requireCurrent(f.profileId(),f.profileRevision()),p.material());
                if(!OnlineExperienceService.sameSnapshot(p.material(),online.snapshot(platform)))throw new IllegalStateException("附件上传后在线经历发生变化，已保留进度并停止启动。");
            }
        }
        // Save intent before starting. Interrupted intent is shown for review, never blindly resent.
        for(int i=0;i<parts.size();i++)if(criteria.criteria().platforms().contains(parts.get(i).platform())){var p=parts.get(i);parts.set(i,new PlatformFlow(p.platform(),"starting","准备启动已绑定的在线简历",p.syncTask(),p.material(),null,0));}
        Flow starting=replace(f,"running",f.criteriaRevision(),parts);
        for(var p:starting.platforms())if(p.phase().equals("starting"))deliveries.execute(()->worker(p.platform()).executeDelivery(progress->capture(starting.id(),p.platform())));
        return starting;
    }
    private synchronized void capture(String id,String platform){var f=get(id);if(!f.stage().equals("running")){worker(platform).stopDelivery();return;}var state=worker(platform).getStatus();String task=(String)state.get("taskId");if(task==null)return;
        replace(f,"running",f.criteriaRevision(),f.platforms().stream().map(p->p.platform().equals(platform)?new PlatformFlow(platform,String.valueOf(state.get("phase")),String.valueOf(state.get("message")),p.syncTask(),p.material(),task,((Number)state.getOrDefault("confirmedThisRun",0)).intValue()):p).toList());
    }
    public synchronized Flow stop(String id){Flow f=get(id);stopWorkers(f);return replace(f,"stopped",f.criteriaRevision(),f.platforms());}
    private void stopWorkers(Flow f){for(var p:f.platforms())if(p.deliveryTask()!=null||p.phase().equals("starting"))worker(p.platform()).stopDelivery();}
    private JobPlatformService worker(String platform){return workers.orderedStream().filter(w->w.getPlatformName().equals(platform)).findFirst().orElseThrow(()->new IllegalArgumentException("平台不可用。"));}
    private String encode(Object value){try{return json.writeValueAsString(value);}catch(Exception e){throw new IllegalStateException(e);}}
    private Flow decode(String value){try{return json.readValue(value,Flow.class);}catch(Exception e){throw new IllegalStateException("流程记录无法读取",e);}}
    private static String message(RuntimeException e){return e.getMessage()==null?"当前步骤未完成，请核对平台":e.getMessage().split("\n")[0];}
    @PreDestroy public void close(){closing=true;loop.shutdown();deliveries.shutdown();}
}
