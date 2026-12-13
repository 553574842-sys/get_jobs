package com.getjobs.worker;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.Path;
import java.util.*;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="GETJOBS_LIVE_FLOW_UI",matches="1")
class InstalledOneClickUiTest {
    @Test void opensTheInstalledFlowAndRestoresItAfterReloadWithoutSendingAnApplication(){
        System.setProperty("playwright.cli.dir",Path.of("build/patchright-driver").toAbsolutePath().toString());
        try(var pw=Playwright.create();var browser=pw.chromium().launch(new BrowserType.LaunchOptions().setChannel("chrome").setHeadless(true))){
            var page=browser.newPage();page.setDefaultTimeout(15000);var writes=new ArrayList<String>();var errors=new ArrayList<String>();page.onPageError(errors::add);
            page.route("**/api/**",r->{if(r.request().method().equals("GET"))r.resume();else{writes.add(r.request().url());r.abort();}});
            page.navigate("http://127.0.0.1:8787/applications");
            for(int i=0;i<2;i++){
                page.getByRole(AriaRole.BUTTON,new Page.GetByRoleOptions().setName("一键开投").setExact(true)).click();
                var panel=page.getByRole(AriaRole.DIALOG,new Page.GetByRoleOptions().setName("一键投递").setExact(true));
                assertThat(panel).isVisible();assertThat(panel).containsText("档案修订 3");assertThat(panel).containsText("10 条经历");assertThat(panel).containsText("Boss直聘");assertThat(panel).containsText("51job");
                assertThat(panel.locator("[aria-current=step]")).hasCount(1);
                page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("outputs/complete-flow-20261212/installed-flow-"+i+".png")));
                if(i==0)page.reload();
            }
            assertTrue(writes.isEmpty(),writes.toString());assertTrue(errors.isEmpty(),errors.toString());
        }
    }
}
