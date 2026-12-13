package com.getjobs.application.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.getjobs.application.service.OnlineExperienceService.*;
import com.getjobs.worker.online.*;
import com.microsoft.playwright.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
@EnabledIfEnvironmentVariable(named="GETJOBS_LIVE_DICTIONARY",matches="1")
class Job51LiveDictionaryTest {
    @Test void fillsFreshFormsFromTheActualProfileIncludingTheCustomInternshipTitleWithoutSaving()throws Exception{
        System.setProperty("playwright.cli.dir",Path.of("build/patchright-driver").toAbsolutePath().toString());
        System.setProperty("getjobs.dictionary.capture","true");
        var json=new ObjectMapper();var source=json.readTree(Path.of("outputs/complete-flow-20261212/profile-fulltime.json").toFile());
        try(var pw=Playwright.create()){
            var browser=pw.chromium().connectOverCDP("http://127.0.0.1:7866");
            String selection=System.getenv().getOrDefault("GETJOBS_LIVE_DICTIONARY_INDEXES","1,3,4,8,9");
            for(int index:java.util.Arrays.stream(selection.split(",")).mapToInt(Integer::parseInt).toArray()){
                var entry=json.treeToValue(source.path("items").get(index).path("entry"),Entry.class);
                var page=browser.contexts().getFirst().newPage();page.setDefaultTimeout(6000);
                var adapter=new Job51FullOnlineExperience(new OnlineResumePortal("51job","51job",OnlineResumePortal.JOB51_URL,page));
                try{
                    var before=adapter.read(true);adapter.edit(new Change(0,Action.ADD,null,entry,null));
                    Files.writeString(Path.of("outputs/complete-flow-20261212/51job-staged-"+index+".json"),json.writeValueAsString(java.util.Map.of("missing",adapter.missing(entry),"fields",page.locator("#EducationalExperience .careerObjective_editTitle:visible,.editWorkExperience:visible").evaluate("el=>[...el.querySelectorAll('.el-form-item')].map(x=>({label:x.querySelector('label.el-form-item__label')?.innerText,values:[...x.querySelectorAll('input')].map(x=>({value:x.value,type:x.type,checked:x.checked}))}))"))));
                    assertTrue(adapter.missing(entry).isEmpty(),adapter.missing(entry).toString());
                    page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("outputs/complete-flow-20261212/51job-native-role-"+index+".png")));
                    adapter.close();assertTrue(OnlineExperienceService.sameSnapshot(before,adapter.read(true)));
                }finally{adapter.close();page.close();}
            }
        }
    }
}
