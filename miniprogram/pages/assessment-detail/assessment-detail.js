const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    stage: 'intro',
    assessment: {},
    questions: [],
    answers: {},
    order: null,
    currentIndex: 0,
    currentQuestion: {},
    currentOptions: [],
    currentAnswer: '',
    percent: 0,
    saving: false,
    starting: false,
    isLast: false,
    nextLabel: '下一题',
    report: null
  },

  onLoad(query) {
    this.setData({ id: Number(query.id) });
    this.loadDetail();
  },

  async loadDetail() {
    this.setData({ loading: true, error: '' });
    try {
      const detail = await get(`/api/v1/app/assessments/${this.data.id}`, {});
      const assessment = {
        assessmentId: detail.assessmentId,
        title: detail.title,
        description: detail.description || '通过一组轻量题目，帮助你更好地了解当下的状态。',
        priceCent: detail.priceCent,
        priceText: fmt.price(detail.priceCent),
        isFree: Number(detail.priceCent || 0) === 0,
        questionCount: detail.questionCount || (detail.questions || []).length,
        estimatedMinutes: detail.estimatedMinutes || Math.max(1, Math.ceil((detail.questions || []).length / 3)),
        disclaimer: detail.disclaimer || '本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助'
      };
      const questions = (detail.questions || []).map((q) => ({
        seq: q.seq,
        title: q.title,
        options: q.options || []
      }));
      this.setData({ loading: false, assessment, questions }, () => {
        const myOrder = detail.myOrder;
        if (myOrder && myOrder.status === 'COMPLETED' && myOrder.report) {
          this.showReport(myOrder.report);
        } else if (myOrder && myOrder.status === 'IN_PROGRESS') {
          this.enterAnswering(myOrder);
        } else {
          this.setData({ stage: 'intro', order: myOrder || null, report: null });
        }
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  enterAnswering(order) {
    const rawAnswers = (order.progress && order.progress.answers) || {};
    const answers = {};
    Object.keys(rawAnswers).forEach((k) => { answers[Number(k)] = rawAnswers[k]; });
    let target = this.data.questions.findIndex((q) => !answers[q.seq]);
    if (target < 0) target = 0;
    wx.setNavigationBarTitle({ title: '心理健康测评' });
    this.setData({ stage: 'answering', order, answers }, () => this.renderQuestion(target));
  },

  renderQuestion(index) {
    const questions = this.data.questions;
    const question = questions[index];
    if (!question) return;
    const answers = this.data.answers;
    const currentAnswer = answers[question.seq] || '';
    const options = question.options.map((o) => ({
      key: o.key,
      label: o.label,
      selected: o.key === currentAnswer
    }));
    const answeredCount = Object.keys(answers).length;
    const percent = questions.length ? Math.round((answeredCount / questions.length) * 100) : 0;
    const isLast = index === questions.length - 1;
    this.setData({
      currentIndex: index,
      currentQuestion: question,
      currentOptions: options,
      currentAnswer,
      percent,
      isLast,
      nextLabel: isLast ? '提交测试' : '下一题'
    });
  },

  selectOption(e) {
    const key = e.currentTarget.dataset.key;
    const seq = this.data.currentQuestion.seq;
    const answers = Object.assign({}, this.data.answers, { [seq]: key });
    const options = this.data.currentOptions.map((o) => Object.assign({}, o, { selected: o.key === key }));
    const answeredCount = Object.keys(answers).length;
    const percent = this.data.questions.length ? Math.round((answeredCount / this.data.questions.length) * 100) : 0;
    this.setData({ answers, currentOptions: options, currentAnswer: key, percent });
  },

  prevQuestion() {
    if (this.data.currentIndex <= 0) return;
    this.renderQuestion(this.data.currentIndex - 1);
  },

  async nextQuestion() {
    if (this.data.saving) return;
    const { currentIndex, questions, answers, currentAnswer } = this.data;
    const seq = questions[currentIndex].seq;
    if (!currentAnswer) {
      wx.showToast({ title: '请选择一个选项', icon: 'none' });
      return;
    }
    const isLast = currentIndex === questions.length - 1;
    if (!isLast) {
      this.setData({ saving: true });
      try {
        await this.saveAnswers({ [seq]: answers[seq] });
        this.setData({ saving: false });
        this.renderQuestion(currentIndex + 1);
      } catch (e) {
        this.setData({ saving: false });
        showError(e);
      }
      return;
    }
    const missing = questions.find((q) => !answers[q.seq]);
    if (missing) {
      const idx = questions.findIndex((q) => q.seq === missing.seq);
      wx.showToast({ title: `还有第 ${idx + 1} 题未作答`, icon: 'none' });
      this.renderQuestion(idx);
      return;
    }
    this.setData({ saving: true });
    try {
      const result = await this.saveAnswers(answers);
      this.setData({ saving: false });
      if (result && result.completed && result.report) {
        this.showReport(result.report);
      }
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  async saveAnswers(answerMap) {
    if (!this.data.order || !this.data.order.assessmentOrderId) {
      throw new Error('测评订单不存在，请重新开始');
    }
    return post(`/api/v1/app/assessment-orders/${this.data.order.assessmentOrderId}/submit`, { answers: answerMap });
  },

  showReport(report) {
    const suggestions = Array.isArray(report.suggestions)
      ? report.suggestions
      : (report.suggestions ? [String(report.suggestions)] : []);
    const totalScore = Number(report.totalScore) || 0;
    const maxScore = Number(report.maxScore) || 0;
    const scorePercent = maxScore > 0 ? Math.max(0, Math.min(100, Math.round((totalScore / maxScore) * 100))) : 0;
    wx.setNavigationBarTitle({ title: '心理健康测评' });
    this.setData({
      stage: 'report',
      report: {
        title: report.title || this.data.assessment.title,
        totalScore: report.totalScore,
        maxScore: report.maxScore,
        scorePercent,
        scoreText: `${report.totalScore !== undefined && report.totalScore !== null ? report.totalScore : '--'} / ${report.maxScore !== undefined && report.maxScore !== null ? report.maxScore : '--'}`,
        level: report.level || '',
        interpretation: report.interpretation || '',
        suggestions,
        disclaimer: report.disclaimer || this.data.assessment.disclaimer,
        helpEntry: report.helpEntry || null
      }
    });
  },

  async startAssessment() {
    if (this.data.starting) return;
    this.setData({ starting: true });
    try {
      const order = await post('/api/v1/app/assessment-orders', {
        assessmentId: this.data.assessment.assessmentId,
        channel: 'WECHAT'
      });
      this.setData({ starting: false, order });
      if (order.status === 'COMPLETED' && order.report) {
        this.showReport(order.report);
      } else {
        this.enterAnswering(order);
      }
    } catch (e) {
      this.setData({ starting: false });
      showError(e);
    }
  },

  async restartAssessment() {
    this.setData({ stage: 'intro', order: null, report: null, answers: {} });
    await this.startAssessment();
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  }
});