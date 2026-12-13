package com.getjobs.application.service;
import com.fasterxml.jackson.databind.*;
import com.getjobs.application.service.OnlineExperienceService.*;
import com.getjobs.worker.online.*;
import com.microsoft.playwright.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.*;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="GETJOBS_LIVE_READBACK",matches="1")
class Job51LiveReadbackTest {
    @Test void reopensTheSavedInternshipAndVerifiesItsHydratedFormWithoutAnotherSave()throws Exception{
        ObjectMapper json=new ObjectMapper();Change change;String state;
        try(var db=DriverManager.getConnection("jdbc:sqlite:db/getjobs.db");var q=db.createStatement();var rs=q.executeQuery("SELECT change_json,verification_state FROM online_experience_items WHERE id='6de82203-44ac-4d59-aac7-e24d5ae37136'")){assertTrue(rs.next());change=json.readValue(rs.getString(1),Change.class);state=rs.getString(2);}
        System.setProperty("playwright.cli.dir",Path.of("build/patchright-driver").toAbsolutePath().toString());
        try(var pw=Playwright.create()){
            var browser=pw.chromium().connectOverCDP("http://127.0.0.1:7866");var page=browser.contexts().getFirst().pages().stream().filter(p->p.url().contains("51job.com/resume/center")).findFirst().orElseThrow();
            var adapter=new Job51FullOnlineExperience(new OnlineResumePortal("51job","51job",OnlineResumePortal.JOB51_URL,page));var snapshot=adapter.read(true);
            var saved=snapshot.entries().stream().filter(e->e.entry().name().equals(change.after().name())).findFirst().orElseThrow();
            Files.writeString(Path.of("outputs/complete-flow-20261212/51job-first-saved-readback.json"),json.writeValueAsString(saved));
            assertTrue(OnlineExperienceService.sameFields(change.after(),saved.entry()),json.writeValueAsString(saved));
            adapter.restoreVerificationState(state);
            org.springframework.test.util.ReflectionTestUtils.setField(adapter,"scope",snapshot.account());
            org.springframework.test.util.ReflectionTestUtils.setField(adapter,"pending",new Change(0,Action.UPDATE,saved,change.after(),null));
            org.springframework.test.util.ReflectionTestUtils.invokeMethod(adapter,"open",saved,change.after().kind());
            try{
                var form=page.locator(".editWorkExperience:visible");
                Object other=org.springframework.test.util.ReflectionTestUtils.invokeMethod(adapter,"otherFields",form);
                String details=json.writeValueAsString(java.util.Map.of("missing",adapter.missing(change.after()),"expectedState",state,"currentOther",String.valueOf(other),"fields",form.evaluate("el=>[...el.querySelectorAll('input,textarea')].map(x=>({label:x.closest('.el-form-item')?.querySelector('label.el-form-item__label')?.innerText,value:x.value,type:x.type,checked:x.checked}))")));
                Files.writeString(Path.of("outputs/complete-flow-20261212/51job-hidden-readback.json"),details);
                assertTrue(adapter.missing(change.after()).stream().allMatch(s->s.equals("网站其他字段发生变化")),details);
            }finally{adapter.close();}
            adapter.restoreVerificationState(state);assertTrue(adapter.verifyHiddenFields(saved,change.after(),change.before()));
        }
    }
}
