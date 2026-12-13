package com.getjobs.worker;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.Path;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Opt-in, read-only check of the installed local application and its persisted real-site result. */
@EnabledIfEnvironmentVariable(named="GETJOBS_LIVE_UI_TEST",matches="1")
class OnlineExperienceLiveUiTest {
    @Test void installedWorkbenchShowsTheRealCompletedThreeEntryBatch() {
        System.setProperty("playwright.cli.dir",Path.of("build/patchright-driver").toAbsolutePath().toString());
        try(var playwright=Playwright.create();var browser=playwright.chromium().launch(new BrowserType.LaunchOptions().setChannel("chrome").setHeadless(true))){
            var page=browser.newPage();page.setDefaultTimeout(15000);
            page.route("**/api/**",route->{if(route.request().method().equals("GET"))route.resume();else route.abort();});
            page.navigate("http://127.0.0.1:8787/resume");
            page.getByRole(AriaRole.BUTTON,new Page.GetByRoleOptions().setName("在线经历").setExact(true)).click();
            var progress=page.locator("section[aria-label='连续填写进度']");
            assertThat(progress).containsText("整批已完成");assertThat(progress).containsText("已完成 3/3");
            progress.locator("summary").click();
            assertThat(progress).containsText("Metis");assertThat(progress).containsText("PureSpec");assertThat(progress).containsText("Relay Workbench");
            page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("outputs/online-experience-continuous-20261210/real-workbench-completed.png")).setFullPage(true));
        }
    }
}
