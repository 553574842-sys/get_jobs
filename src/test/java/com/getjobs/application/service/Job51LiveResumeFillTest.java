package com.getjobs.application.service;

import com.fasterxml.jackson.databind.*;
import com.getjobs.application.service.OnlineExperienceService.*;
import com.getjobs.worker.manager.PlaywrightManager;
import com.getjobs.worker.online.OnlineResumePortal;
import com.microsoft.playwright.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Explicit opt-in pilot: uses an existing local browser and private input, never fixture data. */
@EnabledIfEnvironmentVariable(named="GETJOBS_LIVE_51_SOURCE",matches=".+")
class Job51LiveResumeFillTest {
    @Test void fillSelectedRealProjectsAndTheMatchedWorkDescription()throws Exception{
        Path root=Path.of("").toAbsolutePath(),source=Path.of(System.getenv("GETJOBS_LIVE_51_SOURCE")).toRealPath();
        assertTrue(source.startsWith(root.resolve("outputs")),"Live source must be a private local evidence file");
        Path out=root.resolve("outputs/one-click-implementation-20261211");Files.createDirectories(out);
        ObjectMapper json=new ObjectMapper();JsonNode data=json.readTree(source.toFile());
        List<Input> extracted=new ArrayList<>();
        for(JsonNode row:data)extracted.add(new Input(json.treeToValue(row.get("entry"),Entry.class),"",false,json.treeToValue(row.get("source"),SourceRef.class)));
        assertEquals(10,extracted.size());assertTrue(extracted.stream().allMatch(i->i.source()!=null&&Objects.equals(i.source().revision(),17)));
        System.setProperty("playwright.cli.dir",root.resolve("build/patchright-driver").toString());
        try(var playwright=Playwright.create()){
            var browser=playwright.chromium().connectOverCDP("http://127.0.0.1:7866");
            var context=browser.contexts().getFirst();
            String cancel=System.getenv("GETJOBS_LIVE_51_CANCEL_TAB");
            if(cancel!=null)for(Page old:new ArrayList<>(context.pages())){
                var session=context.newCDPSession(old);JsonNode info=json.readTree(session.send("Target.getTargetInfo").toString());session.detach();
                if(Arrays.asList(cancel.split(",")).contains(info.path("targetInfo").path("targetId").asText())){
                    assertTrue(old.url().startsWith(OnlineResumePortal.JOB51_URL.split("\\?")[0]));
                    var button=old.locator(".project_edit:visible").getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,new Locator.GetByRoleOptions().setName("取消").setExact(true));
                    if(button.count()==1)button.click();old.close();
                }
            }
            var page=context.newPage();page.setDefaultTimeout(6000);
            var manager=mock(PlaywrightManager.class);
            when(manager.newOnlineResumePage()).thenReturn(page);
            when(manager.callOnPlaywright(any())).thenAnswer(call->((Callable<?>)call.getArgument(0)).call());
            var online=new OnlineExperienceService(manager);
            var listing=online.preview("51job",List.of(extracted.getFirst()));assertEquals("ready",listing.status(),listing.message());
            if(!Files.exists(out.resolve("51job-live-original.json")))Files.writeString(out.resolve("51job-live-original.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(listing));
            List<Input> inputs=new ArrayList<>();
            for(Input input:extracted){Entry e=input.entry();if(e.kind()==Kind.PROJECT){inputs.add(input);continue;}
                if(e.kind()!=Kind.WORK)continue;
                var matches=listing.existing().stream().filter(r->r.entry().kind()==Kind.WORK&&r.entry().start().equals(e.start())
                        &&r.entry().end().equals(e.end())&&r.entry().role().replace(" ","").equals(e.role().replace(" ",""))).toList();
                assertEquals(1,matches.size(),"Do not guess the existing work target");var b=matches.getFirst();
                inputs.add(new Input(new Entry(e.kind(),b.entry().name(),b.entry().role(),e.start(),e.end(),e.description(),e.achievement(),"",e.simulated()),b.id(),false,input.source()));}
            assertEquals(4,inputs.size());var preview=online.preview("51job",inputs);assertEquals("ready",preview.status(),preview.message());
            Files.writeString(out.resolve("51job-live-preview.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(preview));
            assertTrue(preview.changes().stream().noneMatch(c->c.action()==Action.BLOCKED),"Inspect the private preview before continuing");
            if(!"1".equals(System.getenv("GETJOBS_LIVE_51_APPLY")))return;
            try(var database=new SingleConnectionDataSource("jdbc:sqlite:"+root.resolve("db/getjobs.db"),true)){
                var store=new OnlineExperienceTaskStore(database,json);store.initialize();
                var batch=new OnlineExperienceBatchService(store,online,manager,false);
                try{
                    var active=store.list().stream().filter(t->t.platform().equals("51job")&&!OnlineExperienceTaskStore.TERMINAL.contains(t.status())).toList();
                    assertTrue(active.size()<2);var created=active.isEmpty()?batch.create(preview.token()):batch.command(active.getFirst().id(),"resume");String id=created.id();
                    for(int n=0;n<100&&!OnlineExperienceTaskStore.TERMINAL.contains(batch.get(id).status());n++){
                        var task=batch.get(id);Files.writeString(out.resolve("51job-live-task.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(task));
                        assertTrue(Set.of("queued","running","checking_result").contains(task.status()),task.toString());batch.runStep(id);}
                    var result=batch.get(id);Files.writeString(out.resolve("51job-live-task.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(result));
                    assertEquals("completed",result.status(),result.toString());assertEquals(4,result.verified()+result.unchanged());
                    var after=online.preview("51job",inputs);Files.writeString(out.resolve("51job-live-after.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(after));
                    assertTrue(after.changes().stream().allMatch(c->c.action()==Action.UNCHANGED),after.toString());
                    page.screenshot(new Page.ScreenshotOptions().setPath(out.resolve("51job-live-after.png")).setFullPage(true));
                    page.close();
                }finally{batch.shutdown();}
            }
        }
    }
}
