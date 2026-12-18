package com.ruoyi.zhishan.nfr;

import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.counselor.CounselorDirectory;
import com.ruoyi.zhishan.order.ConsultOrderService;
import java.util.*;
import org.junit.jupiter.api.Test;

class NfrPerfSmokeTest {
  static double p95Ms(java.util.function.Supplier<?> task) {
    for (int i=0;i<10;i++) task.get();
    int n=100; long[] a=new long[n]; for (int i=0;i<n;i++){ long t0=System.nanoTime(); task.get(); a[i]=System.nanoTime()-t0; }
    Arrays.sort(a); return a[(int)Math.ceil(n*0.95)-1]/1_000_000.0;
  }
  @Test void tc220_counselorList1000P95AndOrderDetailP95() {
    List<CounselorDirectory.Counselor> all=new ArrayList<>();
    for(long i=0;i<1000;i++) all.add(new CounselorDirectory.Counselor(i,Set.of(i%5==0?"情绪压力":"其他"),Set.of("视频"),i%2==0));
    double list=p95Ms(()->CounselorDirectory.filter(all,"情绪压力","视频"));
    var svc=new ConsultOrderService(); var c=svc.createOrder(41001L,50,20000L,2000); String id=c.order().id();
    double detail=p95Ms(()->svc.order(id));
    System.out.printf("NFR220 p95 counselor list(1000)=%.4fms order detail=%.4fms%n",list,detail);
    assertTrue(list<=500.0, "counselor list p95="+list); assertTrue(detail<=300.0, "order detail p95="+detail);
  }
}
