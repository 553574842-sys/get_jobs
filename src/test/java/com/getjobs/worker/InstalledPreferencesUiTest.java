package com.getjobs.worker;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.Path;
import java.util.ArrayList;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/** Read-only check of the installed build; all mutation requests are blocked. */
@EnabledIfEnvironmentVariable(named="GETJOBS_LIVE_UI_TEST",matches="1")
class InstalledPreferencesUiTest {
    @Test void installedApplicationShowsTheNewSharedConditionsWithoutChangingUserSettings(){
        System.setProperty("playwright.cli.dir",Path.of("build/patchright-driver").toAbsolutePath().toString());
        try(var playwright=Playwright.create();var browser=playwright.chromium().launch(new BrowserType.LaunchOptions().setChannel("chrome").setHeadless(true))){
            var page=browser.newPage();page.setDefaultTimeout(15000);var errors=new ArrayList<String>();var writes=new ArrayList<String>();page.onPageError(errors::add);
            page.route("**/api/**",route->{if(route.request().method().equals("GET"))route.resume();else{writes.add(route.request().url());route.abort();}});
            page.navigate("http://127.0.0.1:8787/applications");
            page.getByRole(AriaRole.BUTTON,new Page.GetByRoleOptions().setName("求职条件").setExact(true)).click();
            assertThat(page.getByLabel("岗位关键词",new Page.GetByLabelOptions().setExact(true))).isVisible();
            assertThat(page.getByLabel("城市",new Page.GetByLabelOptions().setExact(true))).isVisible();
            assertThat(page.getByRole(AriaRole.BUTTON,new Page.GetByRoleOptions().setName("保存并应用").setExact(true))).isEnabled();
            assertEquals("",page.getByLabel("岗位关键词",new Page.GetByLabelOptions().setExact(true)).inputValue());
            assertEquals("false",String.valueOf(page.locator("details").filter(new Locator.FilterOptions().setHasText("投递平台")).evaluate("el=>el.open")));
            page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("outputs/one-click-implementation-20261211/installed-preferences-ui.png")));
            assertTrue(writes.isEmpty());assertTrue(errors.isEmpty(),errors.toString());
        }
    }
}
