package com.ruoyi.zhishan.assessment;

import java.util.*;

/** TC-031..033 domain slice: assessment order, answer autosave, report + disclaimer. */
public final class AssessmentService {
    public static final String INCOMPLETE = "未完成";
    public static final String COMPLETED = "已完成";
    public static final String DISCLAIMER = "不替代专业医疗诊断";
    private String state = "待付款";
    private int questionCount = 0;
    private final Map<Integer,String> answers = new TreeMap<>();
    private boolean reportGenerated;
    private boolean helpEntryShown;

    public void pay(int totalQuestions) { state = INCOMPLETE; questionCount = totalQuestions; }
    public void saveAnswer(int index, String answer) { answers.put(index, answer); }
    public int currentQuestion() { return Math.min(answers.size() + 1, questionCount); }
    public int answeredCount() { return answers.size(); }
    public int questionCount() { return questionCount; }
    public String answersGet(int i) { return answers.get(i); }
    public String submit() {
        if (state.equals(COMPLETED)) return "ALREADY_COMPLETED";
        if (questionCount == 0 || answers.size() < questionCount) return "还有未作答题目";
        state = COMPLETED; reportGenerated = true; helpEntryShown = true; return "";
    }
    public String state() { return state; }
    public boolean hasReport() { return reportGenerated; }
    public boolean hasHelpEntry() { return helpEntryShown; }
}
