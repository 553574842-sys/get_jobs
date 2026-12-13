package com.getjobs.application.controller;
import com.getjobs.application.service.OneClickDeliveryService;
import com.getjobs.worker.service.JobSearchCriteria;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.net.URI;
import java.util.*;
@RestController @RequestMapping("/api/delivery/flows")
public class OneClickDeliveryController {
    private final OneClickDeliveryService service;
    @org.springframework.beans.factory.annotation.Autowired private com.getjobs.worker.service.DeliveryAttemptStore attempts;
    @org.springframework.beans.factory.annotation.Autowired private com.getjobs.application.service.OneClickAttachmentService attachments;
    public OneClickDeliveryController(OneClickDeliveryService service){this.service=service;}
    public record Create(String profileId,int revision,List<String> platforms){}
    @GetMapping public Object list(HttpServletRequest request){guard(request);return service.list();}
    @GetMapping("/receipts") public Object receipts(HttpServletRequest request){guard(request);return attempts.list();}
    @GetMapping("/{id}") public Object get(@PathVariable String id,HttpServletRequest request){guard(request);return service.get(id);}
    @GetMapping("/{id}/attachments") public Object attachments(@PathVariable String id,HttpServletRequest request){guard(request);service.get(id);return attachments.list(id);}
    @PostMapping public Object create(@RequestBody Create input,HttpServletRequest request){guard(request);return service.create(input.profileId(),input.revision(),input.platforms());}
    @PutMapping("/{id}/conditions") public Object conditions(@PathVariable String id,@RequestBody JobSearchCriteria input,HttpServletRequest request){guard(request);return service.conditions(id,input);}
    @PostMapping("/{id}/{action}") public Object action(@PathVariable String id,@PathVariable String action,HttpServletRequest request){guard(request);return switch(action){case "start"->service.start(id);case "stop"->service.stop(id);case "retry"->service.retry(id);default->throw new IllegalArgumentException("未知操作。");};}
    private static void guard(HttpServletRequest r){
        if(!"1".equals(r.getHeader("X-GetJobs-Delivery"))||"cross-site".equals(r.getHeader("Sec-Fetch-Site"))||!Set.of("127.0.0.1","::1","0:0:0:0:0:0:0:1").contains(r.getRemoteAddr()))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var origin=r.getHeader("Origin");if(origin!=null&&!Set.of("localhost","127.0.0.1","[::1]","::1").contains(URI.create(origin).getHost()))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    @ExceptionHandler({IllegalArgumentException.class,IllegalStateException.class,com.getjobs.application.service.OnlineExperienceService.Pause.class})public ResponseEntity<?> error(RuntimeException e){return ResponseEntity.status(e instanceof IllegalArgumentException?400:409).cacheControl(CacheControl.noStore()).body(Map.of("message",e.getMessage()));}
    @ExceptionHandler(com.microsoft.playwright.PlaywrightException.class)public ResponseEntity<?> pageError(RuntimeException e){return ResponseEntity.status(409).cacheControl(CacheControl.noStore()).body(Map.of("message","页面步骤尚未完成，原进度已保留，请重新核对当前平台后继续。"));}
}
