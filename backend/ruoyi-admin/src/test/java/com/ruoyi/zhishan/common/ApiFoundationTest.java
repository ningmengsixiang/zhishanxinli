package com.ruoyi.zhishan.common;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.servlet.FilterChain;
import java.util.List; import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test; import org.springframework.mock.web.MockHttpServletRequest; import org.springframework.mock.web.MockHttpServletResponse; import org.springframework.test.web.servlet.MockMvc; import org.springframework.test.web.servlet.setup.MockMvcBuilders; import org.springframework.web.bind.annotation.GetMapping; import org.springframework.web.bind.annotation.RestController;

class ApiFoundationTest {
    @Test void apiResponseUnifiedShape() { var r=ApiResponse.ok("x", "trace-12345678"); assertEquals(0,r.code()); assertEquals("ok",r.msg()); assertEquals("x",r.data()); assertEquals("trace-12345678",r.traceId()); }
    @Test void traceIdFilterKeepsValidIncomingAndReplacesInvalid() throws Exception {
        var f=new TraceIdFilter(); var req=new MockHttpServletRequest(); req.addHeader(TraceIdFilter.HEADER,"trace-12345678"); var res=new MockHttpServletResponse(); FilterChain chain=(a,b)->{}; f.doFilter(req,res,chain);
        assertEquals("trace-12345678",res.getHeader(TraceIdFilter.HEADER)); assertEquals("trace-12345678",req.getAttribute(TraceIdFilter.ATTRIBUTE));
        var req2=new MockHttpServletRequest(); req2.addHeader(TraceIdFilter.HEADER,"bad"); var res2=new MockHttpServletResponse(); f.doFilter(req2,res2,chain); assertNotEquals("bad",res2.getHeader(TraceIdFilter.HEADER)); assertTrue(res2.getHeader(TraceIdFilter.HEADER).length()>=8);
    }
    @RestController static class BoomController { @GetMapping("/boom") public void boom(){ throw new ApiException("ORDER_STATE_CONFLICT",409,"状态冲突"); } @GetMapping("/bad") public void bad(){ throw new IllegalArgumentException("page must be 1"); } }
    @Test void exceptionHandlerMapsCodeStatusAndTrace() throws Exception {
        MockMvc mvc=MockMvcBuilders.standaloneSetup(new BoomController()).setControllerAdvice(new ApiExceptionHandler()).addFilters(new TraceIdFilter()).build();
        mvc.perform(get("/boom")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT")).andExpect(jsonPath("$.msg").value("状态冲突")).andExpect(jsonPath("$.traceId").isString());
        mvc.perform(get("/bad")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }
    @Test void pageResultPagesAndRejectsBadParams() { var p=PageResult.of(List.of(1,2,3,4,5),2,2); assertEquals(List.of(3,4),p.items()); assertEquals(5,p.total()); assertTrue(p.hasNext()); assertTrue(PageResult.of(List.of(1),9,2).items().isEmpty()); assertThrows(IllegalArgumentException.class,()->PageResult.of(List.of(1),0,2)); assertThrows(IllegalArgumentException.class,()->PageResult.of(List.of(1),1,101)); }
    @Test void idempotencyRunsOncePerKey() { var s=new IdempotencyStore(); var calls=new AtomicInteger(); var a=s.executeOnce("pay:1",()->"receipt-"+calls.incrementAndGet()); var b=s.executeOnce("pay:1",()->"receipt-"+calls.incrementAndGet()); assertEquals(a,b); assertEquals(1,calls.get()); s.executeOnce("pay:2",()->"other"); assertEquals(2,s.size()); assertThrows(IllegalArgumentException.class,()->s.executeOnce("",()->"x")); }
}
