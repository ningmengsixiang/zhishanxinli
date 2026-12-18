package com.ruoyi.zhishan.nfr;

import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.admin.AdminOps2Service;
import com.ruoyi.zhishan.counselor.CounselorDirectory;
import com.ruoyi.zhishan.im.MessageService;
import com.ruoyi.zhishan.order.ConsultOrderService;
import com.ruoyi.zhishan.supplement.SupplementalViews;
import java.util.*;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class NfrPerfSmoke2Test {
  static double p95Ms(Supplier<?> task) {
    for (int i=0;i<10;i++) task.get();
    int n=100; long[] a=new long[n]; for (int i=0;i<n;i++){long t0=System.nanoTime(); task.get(); a[i]=System.nanoTime()-t0;}
    Arrays.sort(a); return a[(int)Math.ceil(n*.95)-1]/1e6;
  }
  @Test void tc217_mobileListDetailCreateP95() {
    List<CounselorDirectory.Counselor> all=new ArrayList<>(); for(long i=0;i<200;i++) all.add(new CounselorDirectory.Counselor(i,Set.of("情绪压力"),Set.of("视频"),true));
    double list=p95Ms(()->CounselorDirectory.filter(all,"情绪压力","视频"));
    double detail=p95Ms(()->SupplementalViews.themeCard());
    double create=p95Ms(()->new ConsultOrderService().createOrder(1L,50,20000L,2000));
    System.out.printf("NFR217 p95 list=%.4fms detail=%.4fms create=%.4fms%n",list,detail,create);
    assertTrue(list<800); assertTrue(detail<1000); assertTrue(create<1500);
  }
  @Test void tc218_adminListDashboardExportP95() {
    var s=new AdminOps2Service(); s.grantDashboard("财务","财务指标");
    double list=p95Ms(()->SupplementalViews.adminWorkbench());
    double dash=p95Ms(()->s.viewDashboard("财务"));
    double exp=p95Ms(()->s.exportAsync("fin"));
    assertTrue(list<1500); assertTrue(dash<3000); assertTrue(exp<1500);
    System.out.printf("NFR218 p95 list=%.4fms dashboard=%.4fms exportAsync=%.4fms%n",list,dash,exp);
  }
  @Test void tc219_imSendAnd50MessageListP95() {
    var s=new MessageService(); for(int i=0;i<50;i++) s.send("m"+i);
    double send=p95Ms(()->s.send("hello"));
    double list=p95Ms(()->s.messages());
    System.out.printf("NFR219 p95 send=%.4fms list50=%.4fms%n",send,list);
    assertTrue(send<300); assertTrue(list<500);
  }
}
