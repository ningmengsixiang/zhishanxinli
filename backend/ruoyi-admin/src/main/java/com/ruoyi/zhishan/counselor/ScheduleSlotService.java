package com.ruoyi.zhishan.counselor;
import java.util.*;
public final class ScheduleSlotService {
    public record Slot(int day, int startMin, int endMin, String status) {}
    private final List<Slot> slots = new ArrayList<>();
    public String addBatch(int day, int[][] ranges) {
        for (int[] r:ranges) for (Slot s:slots) if (s.day()==day && r[0] < s.endMin() && s.startMin() < r[1]) return "时间重叠";
        for (int[] r:ranges) slots.add(new Slot(day,r[0],r[1],"AVAILABLE")); return "";
    }
    public List<Slot> visibleSlots() { return slots.stream().filter(s->"AVAILABLE".equals(s.status())).toList(); }
    public void book(int day, int start) { for(int i=0;i<slots.size();i++){var s=slots.get(i); if(s.day()==day&&s.startMin()==start) slots.set(i,new Slot(day,start,s.endMin(),"BOOKED"));} }
    public String validateSpecialRule(int minimumSessions, int chosen) { if (chosen < minimumSessions) return "该服务需预约至少 " + minimumSessions + " 节"; return ""; }
}
